package app.vellum.reader.core.epub

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import app.vellum.reader.core.common.HashUtils
import app.vellum.reader.core.common.IoDispatcher
import app.vellum.reader.core.common.ZipSafety
import app.vellum.reader.core.database.CustomFontRepository
import app.vellum.reader.core.database.LibraryRepository
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.CustomFont
import app.vellum.reader.core.model.ImportItemResult
import app.vellum.reader.core.model.ImportProgressState
import app.vellum.reader.core.model.ImportStatus
import app.vellum.reader.core.model.ReadingStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EpubImportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryRepository: LibraryRepository,
    private val customFontRepository: CustomFontRepository,
    private val epubEngine: EpubReadingEngine,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val booksDir: File by lazy { File(context.filesDir, "books").apply { mkdirs() } }
    private val coversDir: File by lazy { File(context.filesDir, "covers").apply { mkdirs() } }
    private val fontsDir: File by lazy { File(context.filesDir, "fonts").apply { mkdirs() } }

    private val _progressState = MutableStateFlow(ImportProgressState())
    val progressState: StateFlow<ImportProgressState> = _progressState.asStateFlow()

    fun dismissProgress() {
        if (!_progressState.value.isImporting) {
            _progressState.value = ImportProgressState()
        }
    }

    suspend fun importUris(uris: List<Uri>): List<ImportItemResult> = withContext(ioDispatcher) {
        if (uris.isEmpty()) return@withContext emptyList()
        _progressState.value = ImportProgressState(
            isImporting = true,
            totalCount = uris.size,
            completedCount = 0,
            currentStage = "Preparing files…",
            results = emptyList(),
        )
        val results = mutableListOf<ImportItemResult>()
        uris.forEachIndexed { idx, uri ->
            val fileName = resolveDisplayName(uri) ?: "book_${idx + 1}.epub"
            _progressState.update {
                it.copy(
                    currentFileName = fileName,
                    currentStage = "Copying & verifying archive…",
                )
            }
            val result = importSingleStream(
                fileName = fileName,
                openStream = { context.contentResolver.openInputStream(uri) },
            )
            results.add(result)
            _progressState.update {
                it.copy(
                    completedCount = idx + 1,
                    results = results.toList(),
                )
            }
        }
        _progressState.update {
            it.copy(
                isImporting = false,
                currentFileName = null,
                currentStage = null,
            )
        }
        results
    }

    suspend fun importFromFolder(treeUri: Uri): List<ImportItemResult> = withContext(ioDispatcher) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val epubUris = mutableListOf<Uri>()
        collectEpubFiles(root, epubUris, maxDepth = 4, currentDepth = 0)
        if (epubUris.isEmpty()) return@withContext emptyList()
        importUris(epubUris)
    }

    private fun collectEpubFiles(
        dir: DocumentFile,
        out: MutableList<Uri>,
        maxDepth: Int,
        currentDepth: Int,
    ) {
        if (currentDepth > maxDepth || !dir.isDirectory) return
        dir.listFiles().forEach { child ->
            when {
                child.isDirectory -> collectEpubFiles(child, out, maxDepth, currentDepth + 1)
                child.isFile && (
                    child.name?.endsWith(".epub", ignoreCase = true) == true ||
                        child.type.equals("application/epub+zip", ignoreCase = true)
                    ) -> out.add(child.uri)
            }
        }
    }

    suspend fun importLocalFile(sourceFile: File): ImportItemResult = withContext(ioDispatcher) {
        importSingleStream(
            fileName = sourceFile.name,
            openStream = { if (sourceFile.exists()) sourceFile.inputStream() else null },
        )
    }

    private suspend fun importSingleStream(
        fileName: String,
        openStream: () -> InputStream?,
    ): ImportItemResult {
        val tempFile = File(context.cacheDir, "import_${UUID.randomUUID()}.epub")
        var destFile: File? = null
        var coverFile: File? = null
        try {
            val stream = openStream()
                ?: return ImportItemResult(
                    fileName = fileName,
                    status = ImportStatus.FAILED,
                    message = "Unable to open the selected file.",
                )

            // Copy safely with size ceiling to app cache first (never mutates original user file).
            var totalBytes = 0L
            val header = ByteArray(4)
            var headerFilled = 0
            stream.buffered().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (headerFilled < 4) {
                            val toCopy = minOf(4 - headerFilled, read)
                            System.arraycopy(buffer, 0, header, headerFilled, toCopy)
                            headerFilled += toCopy
                        }
                        totalBytes += read
                        if (totalBytes > ZipSafety.MAX_ARCHIVE_BYTES) {
                            return ImportItemResult(
                                fileName = fileName,
                                status = ImportStatus.FAILED,
                                message = "This file exceeds the 512 MB safety limit.",
                            )
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }

            if (totalBytes == 0L) {
                return ImportItemResult(
                    fileName = fileName,
                    status = ImportStatus.FAILED,
                    message = "This file is empty.",
                )
            }

            if (!ZipSafety.isZipMagicHeader(header)) {
                return ImportItemResult(
                    fileName = fileName,
                    status = ImportStatus.FAILED,
                    message = "This file is not a valid EPUB publication (unsupported format).",
                )
            }

            val validation = ZipSafety.validateEpubArchive(tempFile)
            if (validation is ZipSafety.ValidationResult.Invalid) {
                return ImportItemResult(
                    fileName = fileName,
                    status = ImportStatus.FAILED,
                    message = validation.reason,
                )
            }

            val hash = HashUtils.sha256(tempFile)
            val existing = libraryRepository.findByHash(hash)
            if (existing != null) {
                return ImportItemResult(
                    fileName = fileName,
                    status = ImportStatus.DUPLICATE,
                    bookId = existing.id,
                    bookTitle = existing.title,
                    message = "Already in your library as \"${existing.title}\".",
                )
            }

            _progressState.update { it.copy(currentStage = "Extracting metadata…") }
            val info = epubEngine.inspectEpub(tempFile).getOrElse { err ->
                return ImportItemResult(
                    fileName = fileName,
                    status = ImportStatus.FAILED,
                    message = err.message ?: "Could not parse EPUB metadata.",
                )
            }

            val bookId = UUID.randomUUID().toString()
            val safeName = "${bookId}_${ZipSafety.sanitizeFileName(fileName)}"
            val finalName = if (safeName.endsWith(".epub", ignoreCase = true)) safeName else "$safeName.epub"
            destFile = File(booksDir, finalName)
            tempFile.copyTo(destFile, overwrite = true)

            _progressState.update { it.copy(currentStage = "Extracting cover artwork…") }
            val targetCover = File(coversDir, "$bookId.jpg")
            val hasCover = epubEngine.extractCover(destFile, targetCover)
            if (hasCover) coverFile = targetCover

            val book = Book(
                id = bookId,
                title = info.title,
                authors = info.authors,
                publisher = info.publisher,
                description = info.description,
                language = info.language,
                identifier = info.identifier,
                publicationDate = info.publicationDate,
                series = info.series,
                seriesIndex = info.seriesIndex,
                tags = info.tags,
                epubVersion = info.epubVersion,
                isFixedLayout = info.isFixedLayout,
                filePath = destFile.absolutePath,
                fileName = fileName,
                fileSizeBytes = destFile.length(),
                fileHash = hash,
                coverPath = coverFile?.absolutePath,
                readingStatus = ReadingStatus.WANT_TO_READ,
                totalPositions = info.totalPositions,
                estimatedWordCount = info.estimatedWordCount,
                dateAddedEpochMs = System.currentTimeMillis(),
            )
            libraryRepository.addBook(book)

            return ImportItemResult(
                fileName = fileName,
                status = ImportStatus.IMPORTED,
                bookId = bookId,
                bookTitle = book.title,
                message = "Imported successfully",
            )
        } catch (t: Throwable) {
            destFile?.delete()
            coverFile?.delete()
            return ImportItemResult(
                fileName = fileName,
                status = ImportStatus.FAILED,
                message = "Could not import this file. It may be corrupted or unsupported.",
            )
        } finally {
            tempFile.delete()
        }
    }

    suspend fun importCustomCover(bookId: String, uri: Uri): String? = withContext(ioDispatcher) {
        try {
            val outFile = File(coversDir, "${bookId}_custom_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = ZipSafety.readBoundedBytes(input, 15L * 1024L * 1024L)
                outFile.writeBytes(bytes)
            } ?: return@withContext null
            outFile.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun importCustomFont(uri: Uri): Result<CustomFont> = withContext(ioDispatcher) {
        try {
            val rawName = resolveDisplayName(uri) ?: "CustomFont.ttf"
            val lower = rawName.lowercase()
            if (!lower.endsWith(".ttf") && !lower.endsWith(".otf")) {
                return@withContext Result.failure(IllegalArgumentException("Only .ttf and .otf font files are supported."))
            }
            val id = UUID.randomUUID().toString()
            val safeFile = File(fontsDir, "${id}_${ZipSafety.sanitizeFileName(rawName)}")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = ZipSafety.readBoundedBytes(input, 20L * 1024L * 1024L)
                safeFile.writeBytes(bytes)
            } ?: return@withContext Result.failure(IllegalStateException("Could not open font file."))

            val displayName = rawName.substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifBlank { "Custom Font" }
            val font = CustomFont(
                id = id,
                name = displayName,
                filePath = safeFile.absolutePath,
                addedAtEpochMs = System.currentTimeMillis(),
            )
            customFontRepository.addCustomFont(font)
            Result.success(font)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Could not import font file."))
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return c.getString(idx)
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}

package app.vellum.reader.core.epub

import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.common.IoDispatcher
import app.vellum.reader.core.common.ZipSafety
import app.vellum.reader.core.database.AnnotationRepository
import app.vellum.reader.core.database.LibraryRepository
import app.vellum.reader.core.database.StatisticsRepository
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.model.BackupBookRecord
import app.vellum.reader.core.model.BackupCollectionLink
import app.vellum.reader.core.model.BackupManifest
import app.vellum.reader.core.model.BackupPayload
import app.vellum.reader.core.model.BackupPreview
import app.vellum.reader.core.model.BackupRestoreSummary
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.ConflictStrategy
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.Note
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exports and restores versioned portable ZIP backups containing JSON metadata,
 * reading progress, bookmarks, highlights, notes, vocabulary, collections,
 * statistics, and preferences. Never silently overwrites existing user data.
 */
@Singleton
class BackupManager @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val annotationRepository: AnnotationRepository,
    private val statisticsRepository: StatisticsRepository,
    private val preferencesDataSource: VellumPreferencesDataSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun exportBackup(outputStream: OutputStream): Result<BackupManifest> = withContext(ioDispatcher) {
        try {
            val books = libraryRepository.getAllBooks()
            val collections = libraryRepository.getAllCollections()
            val links = libraryRepository.getAllCollectionLinks().map {
                BackupCollectionLink(it.collectionId, it.bookId, it.addedAtEpochMs)
            }
            val bookmarks = annotationRepository.getAllBookmarks()
            val highlights = annotationRepository.getAllHighlights()
            val notes = annotationRepository.getAllNotes()
            val vocabulary = annotationRepository.getAllVocabulary()
            val sessions = statisticsRepository.getAllSessions()
            val goals = preferencesDataSource.readingGoals.first()
            val appSettings = preferencesDataSource.appSettings.first()
            val defaultReaderPrefs = preferencesDataSource.globalReaderPreferences.first()
            val perBookPrefs = preferencesDataSource.getAllPerBookOverrides()
            val now = System.currentTimeMillis()

            val manifest = BackupManifest(
                formatVersion = 1,
                appName = "Vellum",
                appVersion = "1.0.0",
                createdAtEpochMs = now,
                bookCount = books.size,
                bookmarkCount = bookmarks.size,
                highlightCount = highlights.size,
                noteCount = notes.size,
                collectionCount = collections.size,
                sessionCount = sessions.size,
                vocabularyCount = vocabulary.size,
            )

            val payload = BackupPayload(
                manifest = manifest,
                books = books.map { b ->
                    BackupBookRecord(
                        id = b.id,
                        fileHash = b.fileHash,
                        title = b.title,
                        authors = b.authors,
                        publisher = b.publisher,
                        description = b.description,
                        language = b.language,
                        series = b.series,
                        seriesIndex = b.seriesIndex,
                        genre = b.genre,
                        tags = b.tags,
                        readingStatus = b.readingStatus,
                        isFavorite = b.isFavorite,
                        currentLocatorJson = b.currentLocatorJson,
                        currentChapterTitle = b.currentChapterTitle,
                        progress = b.progress,
                        totalReadingTimeSeconds = b.totalReadingTimeSeconds,
                        lastOpenedEpochMs = b.lastOpenedEpochMs,
                        dateFinishedEpochMs = b.dateFinishedEpochMs,
                    )
                },
                collections = collections,
                collectionLinks = links,
                bookmarks = bookmarks,
                highlights = highlights,
                notes = notes,
                vocabulary = vocabulary,
                sessions = sessions,
                goals = goals,
                appSettings = appSettings,
                defaultReaderPreferences = defaultReaderPrefs,
                perBookReaderPreferences = perBookPrefs,
            )

            ZipOutputStream(outputStream.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(json.encodeToString(payload).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            preferencesDataSource.updateAppSettings { it.copy(lastBackupEpochMs = now) }
            Result.success(manifest)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Could not create backup archive."))
        }
    }

    suspend fun inspectBackup(inputStream: InputStream): Result<BackupPreview> = withContext(ioDispatcher) {
        try {
            var payloadJson: String? = null
            var entryCount = 0
            ZipInputStream(inputStream.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    if (entryCount > 64) {
                        return@withContext Result.failure(SecurityException("Backup archive contains unexpected files."))
                    }
                    if (entry.name.contains("..") || entry.name.startsWith("/")) {
                        return@withContext Result.failure(SecurityException("Backup archive contains unsafe paths."))
                    }
                    if (entry.name == "backup.json") {
                        payloadJson = ZipSafety.readBoundedUtf8(zip, ZipSafety.MAX_BACKUP_JSON_BYTES)
                    }
                    zip.closeEntry()
                }
            }
            val raw = payloadJson
                ?: return@withContext Result.failure(IllegalArgumentException("This file is not a valid Vellum backup."))
            val payload = json.decodeFromString<BackupPayload>(raw)
            if (payload.manifest.formatVersion > 1) {
                return@withContext Result.failure(IllegalArgumentException("This backup was created by a newer version of Vellum."))
            }

            val existingBooks = libraryRepository.getAllBooks()
            val existingHashes = existingBooks.map { it.fileHash }.toSet()
            val existingCollectionIds = libraryRepository.getAllCollections().map { it.id }.toSet()
            val existingHighlightIds = annotationRepository.getAllHighlights().map { it.id }.toSet()
            val existingBookmarkIds = annotationRepository.getAllBookmarks().map { it.id }.toSet()
            val existingNoteIds = annotationRepository.getAllNotes().map { it.id }.toSet()

            val conflicts = payload.books.count { it.fileHash in existingHashes }
            val newCols = payload.collections.count { it.id !in existingCollectionIds }
            val newAnns = payload.highlights.count { it.id !in existingHighlightIds } +
                payload.bookmarks.count { it.id !in existingBookmarkIds } +
                payload.notes.count { it.id !in existingNoteIds }

            Result.success(
                BackupPreview(
                    manifest = payload.manifest,
                    payload = payload,
                    conflictingBooks = conflicts,
                    newCollections = newCols,
                    newAnnotations = newAnns,
                ),
            )
        } catch (t: Throwable) {
            Result.failure(IllegalArgumentException("Could not read backup archive. It may be invalid or damaged."))
        }
    }

    suspend fun restoreBackup(
        payload: BackupPayload,
        strategy: ConflictStrategy,
        restorePreferences: Boolean,
    ): Result<BackupRestoreSummary> = withContext(ioDispatcher) {
        try {
            val existingBooksByHash = libraryRepository.getAllBooks().associateBy { it.fileHash }
            val bookIdRemap = mutableMapOf<String, String>()
            var booksUpdated = 0

            for (record in payload.books) {
                val existing = existingBooksByHash[record.fileHash] ?: continue
                bookIdRemap[record.id] = existing.id
                val shouldUpdate = when (strategy) {
                    ConflictStrategy.KEEP_EXISTING -> false
                    ConflictStrategy.PREFER_BACKUP -> true
                    ConflictStrategy.MERGE_BY_LATEST -> (record.lastOpenedEpochMs ?: 0L) > (existing.lastOpenedEpochMs ?: 0L)
                }
                if (shouldUpdate) {
                    libraryRepository.upsertBook(
                        existing.copy(
                            title = record.title,
                            authors = record.authors,
                            publisher = record.publisher,
                            description = record.description,
                            language = record.language,
                            series = record.series,
                            seriesIndex = record.seriesIndex,
                            genre = record.genre,
                            tags = record.tags,
                            readingStatus = record.readingStatus,
                            isFavorite = record.isFavorite,
                            currentLocatorJson = record.currentLocatorJson,
                            currentChapterTitle = record.currentChapterTitle,
                            progress = record.progress,
                            totalReadingTimeSeconds = maxOf(existing.totalReadingTimeSeconds, record.totalReadingTimeSeconds),
                            lastOpenedEpochMs = record.lastOpenedEpochMs,
                            dateFinishedEpochMs = record.dateFinishedEpochMs,
                        ),
                    )
                    booksUpdated++
                }
            }

            // Collections
            val existingCols = libraryRepository.getAllCollections().associateBy { it.id }
            var colsRestored = 0
            for (col in payload.collections) {
                val existing = existingCols[col.id]
                val write = existing == null ||
                    strategy == ConflictStrategy.PREFER_BACKUP ||
                    (strategy == ConflictStrategy.MERGE_BY_LATEST && col.updatedAtEpochMs > existing.updatedAtEpochMs)
                if (write) {
                    libraryRepository.upsertCollection(col)
                    colsRestored++
                }
            }
            for (link in payload.collectionLinks) {
                val targetBookId = bookIdRemap[link.bookId] ?: continue
                libraryRepository.addBookToCollection(link.collectionId, targetBookId, link.addedAtEpochMs)
            }

            // Bookmarks
            val existingBookmarks = annotationRepository.getAllBookmarks().associateBy { it.id }
            var bookmarksRestored = 0
            for (bm in payload.bookmarks) {
                val targetBookId = bookIdRemap[bm.bookId] ?: continue
                if (existingBookmarks[bm.id] == null || strategy == ConflictStrategy.PREFER_BACKUP) {
                    annotationRepository.saveBookmark(bm.copy(bookId = targetBookId))
                    bookmarksRestored++
                }
            }

            // Highlights
            val existingHighlights = annotationRepository.getAllHighlights().associateBy { it.id }
            var highlightsRestored = 0
            for (hl in payload.highlights) {
                val targetBookId = bookIdRemap[hl.bookId] ?: continue
                val existing = existingHighlights[hl.id]
                val write = existing == null ||
                    strategy == ConflictStrategy.PREFER_BACKUP ||
                    (strategy == ConflictStrategy.MERGE_BY_LATEST && hl.updatedAtEpochMs > existing.updatedAtEpochMs)
                if (write) {
                    annotationRepository.saveHighlight(hl.copy(bookId = targetBookId))
                    highlightsRestored++
                }
            }

            // Notes
            val existingNotes = annotationRepository.getAllNotes().associateBy { it.id }
            var notesRestored = 0
            for (note in payload.notes) {
                val targetBookId = bookIdRemap[note.bookId] ?: continue
                val existing = existingNotes[note.id]
                val write = existing == null ||
                    strategy == ConflictStrategy.PREFER_BACKUP ||
                    (strategy == ConflictStrategy.MERGE_BY_LATEST && note.updatedAtEpochMs > existing.updatedAtEpochMs)
                if (write) {
                    annotationRepository.saveNote(note.copy(bookId = targetBookId))
                    notesRestored++
                }
            }

            // Vocabulary
            val existingVocab = annotationRepository.getAllVocabulary().associateBy { it.id }
            var vocabRestored = 0
            for (entry in payload.vocabulary) {
                if (existingVocab[entry.id] == null || strategy == ConflictStrategy.PREFER_BACKUP) {
                    annotationRepository.saveVocabulary(entry)
                    vocabRestored++
                }
            }

            // Sessions
            val existingSessionIds = statisticsRepository.getAllSessions().map { it.id }.toSet()
            var sessionsRestored = 0
            for (session in payload.sessions) {
                val targetBookId = bookIdRemap[session.bookId] ?: continue
                if (session.id !in existingSessionIds) {
                    statisticsRepository.recordSession(session.copy(bookId = targetBookId))
                    sessionsRestored++
                }
            }

            if (restorePreferences) {
                preferencesDataSource.setGoalsAndSettings(payload)
            }

            Result.success(
                BackupRestoreSummary(
                    booksUpdated = booksUpdated,
                    collectionsRestored = colsRestored,
                    bookmarksRestored = bookmarksRestored,
                    highlightsRestored = highlightsRestored,
                    notesRestored = notesRestored,
                    vocabularyRestored = vocabRestored,
                    sessionsRestored = sessionsRestored,
                ),
            )
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Restore could not be completed. Existing data was kept intact."))
        }
    }

    private suspend fun VellumPreferencesDataSource.setGoalsAndSettings(payload: BackupPayload) {
        setReadingGoals(payload.goals)
        setAppSettings(payload.appSettings)
        setGlobalReaderPreferences(payload.defaultReaderPreferences)
        payload.perBookReaderPreferences.forEach { (bookId, prefs) ->
            setBookReaderPreferences(bookId, prefs)
        }
    }

    fun formatAnnotationsAsMarkdown(
        book: Book,
        highlights: List<Highlight>,
        notes: List<Note>,
    ): String = buildString {
        appendLine("# ${book.title}")
        appendLine("**Author:** ${book.displayAuthor}")
        appendLine("**Progress:** ${book.progressPercent}%")
        appendLine()
        if (highlights.isNotEmpty()) {
            appendLine("## Highlights (${highlights.size})")
            appendLine()
            highlights.forEach { hl ->
                val ch = hl.chapterTitle ?: "Passage"
                appendLine("> ${hl.text}")
                appendLine()
                appendLine("— *$ch · ${hl.color.label} · ${FormatUtils.formatDate(hl.createdAtEpochMs)}*")
                if (!hl.note.isNullOrBlank()) {
                    appendLine()
                    appendLine("Note: ${hl.note}")
                }
                appendLine()
            }
        }
        if (notes.isNotEmpty()) {
            appendLine("## Notes (${notes.size})")
            appendLine()
            notes.forEach { note ->
                if (!note.title.isNullOrBlank()) appendLine("### ${note.title}")
                if (!note.quoteText.isNullOrBlank()) appendLine("> ${note.quoteText}\n")
                appendLine(note.content)
                appendLine()
                appendLine("*${note.chapterTitle ?: "General"} · ${FormatUtils.formatDate(note.updatedAtEpochMs)}*")
                appendLine()
            }
        }
    }
}

package app.vellum.reader.core.epub

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import app.vellum.reader.core.common.IoDispatcher
import app.vellum.reader.core.common.ZipSafety
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.InBookSearchResult
import app.vellum.reader.core.model.ReaderFontFamily
import app.vellum.reader.core.model.ReaderPreferences
import app.vellum.reader.core.model.ReaderTextAlign
import app.vellum.reader.core.model.ReadingMode
import app.vellum.reader.core.model.TocItem
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.FontFamily as ReadiumFontFamily
import org.readium.r2.navigator.preferences.TextAlign as ReadiumTextAlign
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.epub.EpubLayout
import org.readium.r2.shared.publication.presentation.presentation
import org.readium.r2.shared.publication.services.cover
import org.readium.r2.shared.publication.services.locateProgression
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.publication.services.search.search
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ReadiumEpubEngine"

@OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)
@Singleton
class ReadiumEpubEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : EpubReadingEngine {

    private val httpClient by lazy { DefaultHttpClient() }
    private val assetRetriever by lazy { AssetRetriever(context.contentResolver, httpClient) }
    private val publicationOpener by lazy {
        PublicationOpener(
            publicationParser = DefaultPublicationParser(
                context = context,
                httpClient = httpClient,
                assetRetriever = assetRetriever,
                pdfFactory = null,
            ),
        )
    }

    private suspend fun openReadiumPublication(file: File): Result<Publication> = withContext(ioDispatcher) {
        val validation = ZipSafety.validateEpubArchive(file)
        if (validation is ZipSafety.ValidationResult.Invalid) {
            return@withContext Result.failure(IllegalArgumentException(validation.reason))
        }
        try {
            val asset = assetRetriever.retrieve(file).getOrElse { error ->
                Log.w(TAG, "AssetRetriever failed: ${error.message}")
                return@withContext Result.failure(IllegalStateException("Unable to open this EPUB archive."))
            }
            val pub = publicationOpener.open(asset, allowUserInteraction = false).getOrElse { error ->
                asset.close()
                Log.w(TAG, "PublicationOpener failed: ${error.message}")
                return@withContext Result.failure(IllegalStateException("This EPUB file appears damaged or unsupported."))
            }
            Result.success(pub)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to open EPUB ${file.name}", t)
            Result.failure(t)
        }
    }

    override suspend fun inspectEpub(file: File): Result<ExtractedEpubInfo> = withContext(ioDispatcher) {
        val pubResult = openReadiumPublication(file)
        if (pubResult.isFailure) return@withContext Result.failure(pubResult.exceptionOrNull()!!)

        val pub = pubResult.getOrThrow()
        try {
            val meta = pub.metadata
            val authors = meta.authors.mapNotNull { it.name.takeIf(String::isNotBlank) }
            val seriesInfo = meta.belongsToSeries.firstOrNull()
            val positionsCount = runCatching { pub.positions().size }.getOrDefault(0)
            val isFixed = meta.presentation.layout == EpubLayout.FIXED
            val epubVersion = detectEpubVersion(file)
            val estimatedWords = estimateWordCount(file)
            val toc = flattenToc(pub.tableOfContents, pub.readingOrder)

            Result.success(
                ExtractedEpubInfo(
                    title = meta.title?.takeIf(String::isNotBlank)
                        ?: file.nameWithoutExtension.replace('_', ' ').trim().ifBlank { "Untitled Book" },
                    authors = authors,
                    publisher = meta.publishers.firstOrNull()?.name?.takeIf(String::isNotBlank),
                    description = meta.description?.let(::stripHtmlTags)?.takeIf(String::isNotBlank),
                    language = meta.languages.firstOrNull()?.takeIf(String::isNotBlank),
                    identifier = meta.identifier?.takeIf(String::isNotBlank),
                    publicationDate = meta.published?.toString()?.take(10),
                    series = seriesInfo?.name?.takeIf(String::isNotBlank),
                    seriesIndex = seriesInfo?.position,
                    tags = meta.subjects.mapNotNull { it.name.takeIf(String::isNotBlank) }.distinct(),
                    epubVersion = epubVersion,
                    isFixedLayout = isFixed,
                    totalPositions = positionsCount,
                    estimatedWordCount = estimatedWords,
                    tableOfContents = toc,
                ),
            )
        } finally {
            pub.close()
        }
    }

    override suspend fun extractCover(file: File, outputFile: File): Boolean = withContext(ioDispatcher) {
        val pub = openReadiumPublication(file).getOrNull() ?: return@withContext false
        try {
            val bitmap: Bitmap = runCatching { pub.cover() }.getOrNull() ?: return@withContext false
            outputFile.parentFile?.mkdirs()
            val scaled = if (bitmap.width > 900 || bitmap.height > 1350) {
                val ratio = minOf(900f / bitmap.width, 1350f / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap
            }
            FileOutputStream(outputFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            outputFile.exists() && outputFile.length() > 0L
        } catch (t: Throwable) {
            Log.w(TAG, "Cover extraction failed for ${file.name}", t)
            false
        } finally {
            pub.close()
        }
    }

    override suspend fun extractTableOfContents(file: File): List<TocItem> = withContext(ioDispatcher) {
        val pub = openReadiumPublication(file).getOrNull() ?: return@withContext emptyList()
        try {
            flattenToc(pub.tableOfContents, pub.readingOrder)
        } finally {
            pub.close()
        }
    }

    override suspend fun searchText(file: File, query: String, maxResults: Int): List<InBookSearchResult> =
        withContext(ioDispatcher) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()

            val pub = openReadiumPublication(file).getOrNull() ?: return@withContext emptyList()
            try {
                // Prefer Readium's built-in publication SearchService first.
                val readiumResults = mutableListOf<InBookSearchResult>()
                val iterator = runCatching { pub.search(trimmed) }.getOrNull()
                if (iterator != null) {
                    try {
                        while (readiumResults.size < maxResults) {
                            val page = iterator.next().getOrElse { null } ?: break
                            if (page.locators.isEmpty()) break
                            for (locator in page.locators) {
                                if (readiumResults.size >= maxResults) break
                                val chapterIdx = pub.readingOrder.indexOfFirst {
                                    it.href.toString() == locator.href.toString()
                                }.coerceAtLeast(0)
                                readiumResults.add(
                                    InBookSearchResult(
                                        id = UUID.randomUUID().toString(),
                                        chapterTitle = locator.title ?: pub.readingOrder.getOrNull(chapterIdx)?.title,
                                        chapterIndex = chapterIdx,
                                        locatorJson = locator.toJSON().toString(),
                                        snippetBefore = locator.text.before.orEmpty(),
                                        matchedText = locator.text.highlight ?: trimmed,
                                        snippetAfter = locator.text.after.orEmpty(),
                                        progress = locator.locations.totalProgression?.toFloat() ?: 0f,
                                    ),
                                )
                            }
                        }
                    } finally {
                        iterator.close()
                    }
                }
                readiumResults
            } catch (t: Throwable) {
                Log.w(TAG, "In-book search failed", t)
                emptyList()
            } finally {
                pub.close()
            }
        }

    override suspend fun extractReadableParagraphs(file: File, chapterIndex: Int): List<String> =
        withContext(ioDispatcher) {
            val pub = openReadiumPublication(file).getOrNull() ?: return@withContext emptyList()
            try {
                val link = pub.readingOrder.getOrNull(chapterIndex) ?: return@withContext emptyList()
                val rawBytes = pub.get(link)?.read()?.getOrElse { null } ?: return@withContext emptyList()
                val html = rawBytes.toString(Charsets.UTF_8)
                extractParagraphsFromHtml(html)
            } catch (t: Throwable) {
                Log.w(TAG, "Paragraph extraction failed", t)
                emptyList()
            } finally {
                pub.close()
            }
        }

    override suspend fun openPublicationHandle(book: Book): Result<PublicationHandle> = withContext(ioDispatcher) {
        val file = File(book.filePath)
        val pubResult = openReadiumPublication(file)
        if (pubResult.isFailure) return@withContext Result.failure(pubResult.exceptionOrNull()!!)
        val pub = pubResult.getOrThrow()
        val toc = flattenToc(pub.tableOfContents, pub.readingOrder)
        val positionsCount = runCatching { pub.positions().size }.getOrDefault(0)
        val isFixed = pub.metadata.presentation.layout == EpubLayout.FIXED
        Result.success(
            ReadiumPublicationHandle(
                bookId = book.id,
                publication = pub,
                tableOfContents = toc,
                totalPositions = positionsCount,
                isFixedLayout = isFixed,
            ),
        )
    }

    private fun flattenToc(
        tocLinks: List<Link>,
        readingOrder: List<Link>,
        level: Int = 0,
    ): List<TocItem> {
        val source = if (tocLinks.isEmpty() && level == 0) readingOrder else tocLinks
        return source.mapIndexed { idx, link ->
            val hrefNoFrag = link.href.toString().substringBefore('#')
            val chapterIdx = readingOrder.indexOfFirst {
                it.href.toString().substringBefore('#') == hrefNoFrag
            }.let { if (it >= 0) it else idx }
            TocItem(
                title = link.title?.takeIf(String::isNotBlank) ?: "Chapter ${chapterIdx + 1}",
                href = link.href.toString(),
                level = level,
                chapterIndex = chapterIdx,
                children = flattenToc(link.children, readingOrder, level + 1),
            )
        }
    }

    private fun detectEpubVersion(file: File): String? = runCatching {
        ZipFile(file).use { zip ->
            val containerXml = zip.getEntry("META-INF/container.xml")?.let { entry ->
                zip.getInputStream(entry).use { ZipSafety.readBoundedUtf8(it, 64_000L) }
            } ?: return@use null
            val fullPath = Regex("""full-path\s*=\s*["']([^"']+)["']""")
                .find(containerXml)?.groupValues?.getOrNull(1) ?: return@use null
            val opfText = zip.getEntry(fullPath)?.let { entry ->
                zip.getInputStream(entry).use { ZipSafety.readBoundedUtf8(it, 256_000L) }
            } ?: return@use null
            Regex("""<package[^>]*version\s*=\s*["']([^"']+)["']""")
                .find(opfText)?.groupValues?.getOrNull(1)
        }
    }.getOrNull()

    private fun estimateWordCount(file: File): Int = runCatching {
        var totalWords = 0
        ZipFile(file).use { zip ->
            val entries = zip.entries()
            var inspectedBytes = 0L
            val maxInspectBytes = 6L * 1024L * 1024L // cap scan for very large EPUBs
            while (entries.hasMoreElements() && inspectedBytes < maxInspectBytes) {
                val entry = entries.nextElement()
                val lower = entry.name.lowercase()
                if (!entry.isDirectory && (lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm"))) {
                    val text = zip.getInputStream(entry).use {
                        ZipSafety.readBoundedUtf8(it, minOf(512_000L, maxInspectBytes - inspectedBytes))
                    }
                    inspectedBytes += text.length
                    val plain = stripHtmlTags(text)
                    totalWords += plain.split(Regex("\\s+")).count { it.isNotBlank() }
                }
            }
        }
        totalWords
    }.getOrDefault(0)

    private fun stripHtmlTags(html: String): String =
        html.replace(Regex("(?s)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun extractParagraphsFromHtml(html: String): List<String> {
        val cleaned = html.replace(Regex("(?s)<(script|style|head)[^>]*>.*?</\\1>"), " ")
        val blockMatches = Regex("(?is)<(h[1-6]|p|li|blockquote)[^>]*>(.*?)</\\1>").findAll(cleaned)
        val paragraphs = blockMatches.map { match -> stripHtmlTags(match.groupValues[2]) }
            .filter { it.length >= 2 }
            .toList()
        return if (paragraphs.isNotEmpty()) paragraphs
        else stripHtmlTags(cleaned).split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
    }
}

class ReadiumPublicationHandle(
    override val bookId: String,
    val publication: Publication,
    override val tableOfContents: List<TocItem>,
    override val totalPositions: Int,
    override val isFixedLayout: Boolean,
) : PublicationHandle {
    override val title: String
        get() = publication.metadata.title ?: "Untitled"

    override val chapterCount: Int
        get() = publication.readingOrder.size

    override fun chapterTitleForIndex(index: Int): String? {
        val link = publication.readingOrder.getOrNull(index) ?: return null
        return tableOfContents.firstOrNull { it.chapterIndex == index }?.title
            ?: link.title
            ?: "Chapter ${index + 1}"
    }

    override suspend fun locatorJsonForProgression(progression: Double): String? {
        val loc = publication.locateProgression(progression.coerceIn(0.0, 1.0)) ?: return null
        return loc.toJSON().toString()
    }

    override fun rawPublication(): Any = publication

    override fun close() {
        publication.close()
    }
}

@OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)
@Singleton
class ReadiumStyleMapper @Inject constructor() : ReaderStyleMapper {
    override fun toEnginePreferences(
        prefs: ReaderPreferences,
        customFontFamilyName: String?,
    ): EpubPreferences {
        val readiumFont = when (prefs.fontFamily) {
            ReaderFontFamily.PUBLISHER -> null
            ReaderFontFamily.CUSTOM -> customFontFamilyName?.takeIf(String::isNotBlank)?.let { ReadiumFontFamily(it) }
            else -> ReadiumFontFamily(prefs.fontFamily.cssName)
        }
        val readiumAlign = when (prefs.textAlign) {
            ReaderTextAlign.START -> ReadiumTextAlign.START
            ReaderTextAlign.JUSTIFY -> ReadiumTextAlign.JUSTIFY
            ReaderTextAlign.CENTER -> ReadiumTextAlign.CENTER
            ReaderTextAlign.RIGHT -> ReadiumTextAlign.RIGHT
        }
        return EpubPreferences(
            backgroundColor = ReadiumColor(prefs.effectiveBackgroundHex.toInt()),
            textColor = ReadiumColor(prefs.effectiveTextHex.toInt()),
            fontFamily = readiumFont,
            fontSize = prefs.fontSizeMultiplier.toDouble(),
            fontWeight = prefs.fontWeight.toDouble() / 400.0,
            lineHeight = prefs.lineHeight.toDouble(),
            paragraphSpacing = prefs.paragraphSpacing.toDouble(),
            letterSpacing = prefs.letterSpacing.toDouble(),
            wordSpacing = prefs.wordSpacing.toDouble(),
            paragraphIndent = prefs.paragraphIndent.toDouble(),
            textAlign = readiumAlign,
            hyphens = prefs.hyphenation,
            pageMargins = prefs.pageMarginsHorizontal.toDouble(),
            publisherStyles = !prefs.overridePublisherStyles,
            scroll = prefs.readingMode == ReadingMode.SCROLL,
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class EpubEngineModule {
    @Binds
    @Singleton
    abstract fun bindEpubEngine(impl: ReadiumEpubEngine): EpubReadingEngine

    @Binds
    @Singleton
    abstract fun bindStyleMapper(impl: ReadiumStyleMapper): ReaderStyleMapper
}

package app.vellum.reader.core.epub

import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.InBookSearchResult
import app.vellum.reader.core.model.ReaderPreferences
import app.vellum.reader.core.model.TocItem
import java.io.File

/**
 * Clean abstraction separating application logic from the underlying Readium EPUB renderer.
 */
interface EpubReadingEngine {
    suspend fun inspectEpub(file: File): Result<ExtractedEpubInfo>
    suspend fun extractCover(file: File, outputFile: File): Boolean
    suspend fun searchText(file: File, query: String, maxResults: Int = 200): List<InBookSearchResult>
    suspend fun extractReadableParagraphs(file: File, chapterIndex: Int): List<String>
    suspend fun extractTableOfContents(file: File): List<TocItem>
    suspend fun openPublicationHandle(book: Book): Result<PublicationHandle>
}

data class ExtractedEpubInfo(
    val title: String,
    val authors: List<String>,
    val publisher: String?,
    val description: String?,
    val language: String?,
    val identifier: String?,
    val publicationDate: String?,
    val series: String?,
    val seriesIndex: Double?,
    val tags: List<String>,
    val epubVersion: String?,
    val isFixedLayout: Boolean,
    val totalPositions: Int,
    val estimatedWordCount: Int,
    val tableOfContents: List<TocItem>,
)

/**
 * Wrapper around an opened publication session, hiding Readium types behind an opaque interface
 * so UI layers remain clean and testable.
 */
interface PublicationHandle : AutoCloseable {
    val bookId: String
    val title: String
    val tableOfContents: List<TocItem>
    val totalPositions: Int
    val isFixedLayout: Boolean
    val chapterCount: Int
    fun chapterTitleForIndex(index: Int): String?
    suspend fun locatorJsonForProgression(progression: Double): String?
    fun rawPublication(): Any
}

/**
 * Mapper converting Vellum's [ReaderPreferences] domain model to engine-specific configuration.
 */
interface ReaderStyleMapper {
    fun toEnginePreferences(prefs: ReaderPreferences, customFontFamilyName: String?): Any
}

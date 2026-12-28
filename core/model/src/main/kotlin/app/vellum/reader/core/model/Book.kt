package app.vellum.reader.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ReadingStatus {
    WANT_TO_READ,
    CURRENTLY_READING,
    FINISHED,
}

@Serializable
enum class BookSortOption {
    RECENTLY_OPENED,
    RECENTLY_ADDED,
    TITLE,
    AUTHOR,
    PROGRESS,
    PUBLICATION_DATE,
}

@Serializable
enum class LibraryViewMode {
    COMFORTABLE_GRID,
    COMPACT_GRID,
    LIST,
}

@Serializable
enum class SmartShelf {
    ALL,
    CURRENTLY_READING,
    FINISHED,
    WANT_TO_READ,
    FAVORITES,
    RECENTLY_ADDED,
    RECENTLY_OPENED,
}

@Serializable
data class Book(
    val id: String,
    val title: String,
    val authors: List<String> = emptyList(),
    val publisher: String? = null,
    val description: String? = null,
    val language: String? = null,
    val identifier: String? = null,
    val publicationDate: String? = null,
    val series: String? = null,
    val seriesIndex: Double? = null,
    val genre: String? = null,
    val tags: List<String> = emptyList(),
    val epubVersion: String? = null,
    val isFixedLayout: Boolean = false,
    val filePath: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val fileHash: String,
    val coverPath: String? = null,
    val readingStatus: ReadingStatus = ReadingStatus.WANT_TO_READ,
    val isFavorite: Boolean = false,
    val currentLocatorJson: String? = null,
    val currentChapterTitle: String? = null,
    val currentChapterIndex: Int = 0,
    val progress: Float = 0f,
    val totalPositions: Int = 0,
    val currentPosition: Int = 0,
    val totalReadingTimeSeconds: Long = 0L,
    val estimatedWordCount: Int = 0,
    val dateAddedEpochMs: Long,
    val lastOpenedEpochMs: Long? = null,
    val dateFinishedEpochMs: Long? = null,
) {
    val displayAuthor: String
        get() = if (authors.isEmpty()) "Unknown Author" else authors.joinToString(", ")

    val progressPercent: Int
        get() = (progress.coerceIn(0f, 1f) * 100f).toInt()

    val isStarted: Boolean
        get() = progress > 0f || lastOpenedEpochMs != null
}

@Serializable
data class BookMetadataUpdate(
    val title: String,
    val authors: List<String>,
    val publisher: String?,
    val description: String?,
    val language: String?,
    val series: String?,
    val seriesIndex: Double?,
    val genre: String?,
    val tags: List<String>,
    val coverPath: String?,
)

@Serializable
data class TocItem(
    val title: String,
    val href: String,
    val level: Int = 0,
    val chapterIndex: Int = 0,
    val children: List<TocItem> = emptyList(),
)

data class ImportItemResult(
    val fileName: String,
    val status: ImportStatus,
    val bookId: String? = null,
    val bookTitle: String? = null,
    val message: String? = null,
)

enum class ImportStatus {
    PENDING,
    EXTRACTING_METADATA,
    EXTRACTING_COVER,
    IMPORTED,
    DUPLICATE,
    FAILED,
}

data class ImportProgressState(
    val isImporting: Boolean = false,
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val currentFileName: String? = null,
    val currentStage: String? = null,
    val results: List<ImportItemResult> = emptyList(),
)

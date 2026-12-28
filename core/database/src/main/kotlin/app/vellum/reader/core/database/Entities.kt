package app.vellum.reader.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.ReadingStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class VellumTypeConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromStringList(value: List<String>): String = json.encodeToString(value)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else runCatching { json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromReadingStatus(value: ReadingStatus): String = value.name

    @TypeConverter
    fun toReadingStatus(value: String): ReadingStatus =
        runCatching { ReadingStatus.valueOf(value) }.getOrDefault(ReadingStatus.WANT_TO_READ)

    @TypeConverter
    fun fromHighlightColor(value: HighlightColor): String = value.name

    @TypeConverter
    fun toHighlightColor(value: String): HighlightColor =
        runCatching { HighlightColor.valueOf(value) }.getOrDefault(HighlightColor.AMBER)
}

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["file_hash"], unique = true),
        Index(value = ["reading_status"]),
        Index(value = ["last_opened_ms"]),
        Index(value = ["date_added_ms"]),
        Index(value = ["title"]),
    ],
)
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val authors: List<String>,
    val publisher: String?,
    val description: String?,
    val language: String?,
    val identifier: String?,
    @ColumnInfo(name = "publication_date") val publicationDate: String?,
    val series: String?,
    @ColumnInfo(name = "series_index") val seriesIndex: Double?,
    val genre: String?,
    val tags: List<String>,
    @ColumnInfo(name = "epub_version") val epubVersion: String?,
    @ColumnInfo(name = "is_fixed_layout") val isFixedLayout: Boolean,
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "file_size_bytes") val fileSizeBytes: Long,
    @ColumnInfo(name = "file_hash") val fileHash: String,
    @ColumnInfo(name = "cover_path") val coverPath: String?,
    @ColumnInfo(name = "reading_status") val readingStatus: ReadingStatus,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
    @ColumnInfo(name = "current_locator_json") val currentLocatorJson: String?,
    @ColumnInfo(name = "current_chapter_title") val currentChapterTitle: String?,
    @ColumnInfo(name = "current_chapter_index") val currentChapterIndex: Int,
    val progress: Float,
    @ColumnInfo(name = "total_positions") val totalPositions: Int,
    @ColumnInfo(name = "current_position") val currentPosition: Int,
    @ColumnInfo(name = "total_reading_time_sec") val totalReadingTimeSeconds: Long,
    @ColumnInfo(name = "estimated_word_count") val estimatedWordCount: Int,
    @ColumnInfo(name = "date_added_ms") val dateAddedEpochMs: Long,
    @ColumnInfo(name = "last_opened_ms") val lastOpenedEpochMs: Long?,
    @ColumnInfo(name = "date_finished_ms") val dateFinishedEpochMs: Long?,
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    @ColumnInfo(name = "created_at_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "book_collection_cross_ref",
    primaryKeys = ["collection_id", "book_id"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collection_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("book_id"), Index("collection_id")],
)
data class BookCollectionCrossRef(
    @ColumnInfo(name = "collection_id") val collectionId: String,
    @ColumnInfo(name = "book_id") val bookId: String,
    @ColumnInfo(name = "added_at_ms") val addedAtEpochMs: Long,
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("book_id")],
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "book_id") val bookId: String,
    val title: String,
    @ColumnInfo(name = "locator_json") val locatorJson: String,
    @ColumnInfo(name = "chapter_title") val chapterTitle: String?,
    @ColumnInfo(name = "chapter_index") val chapterIndex: Int,
    val progress: Float,
    val excerpt: String?,
    @ColumnInfo(name = "created_at_ms") val createdAtEpochMs: Long,
)

@Entity(
    tableName = "highlights",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("book_id")],
)
data class HighlightEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "book_id") val bookId: String,
    val text: String,
    val color: HighlightColor,
    @ColumnInfo(name = "locator_json") val locatorJson: String,
    @ColumnInfo(name = "chapter_title") val chapterTitle: String?,
    @ColumnInfo(name = "chapter_index") val chapterIndex: Int,
    val progress: Float,
    val note: String?,
    @ColumnInfo(name = "created_at_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("book_id"), Index("highlight_id")],
)
data class NoteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "book_id") val bookId: String,
    @ColumnInfo(name = "highlight_id") val highlightId: String?,
    val title: String?,
    val content: String,
    @ColumnInfo(name = "quote_text") val quoteText: String?,
    @ColumnInfo(name = "locator_json") val locatorJson: String?,
    @ColumnInfo(name = "chapter_title") val chapterTitle: String?,
    @ColumnInfo(name = "chapter_index") val chapterIndex: Int,
    @ColumnInfo(name = "created_at_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "vocabulary",
    indices = [Index("word")],
)
data class VocabularyEntity(
    @PrimaryKey val id: String,
    val word: String,
    val definition: String,
    val pronunciation: String?,
    @ColumnInfo(name = "context_sentence") val contextSentence: String?,
    @ColumnInfo(name = "book_id") val bookId: String?,
    @ColumnInfo(name = "book_title") val bookTitle: String?,
    @ColumnInfo(name = "created_at_ms") val createdAtEpochMs: Long,
)

@Entity(
    tableName = "reading_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("book_id"), Index("day_epoch_day")],
)
data class ReadingSessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "book_id") val bookId: String,
    @ColumnInfo(name = "started_at_ms") val startedAtEpochMs: Long,
    @ColumnInfo(name = "ended_at_ms") val endedAtEpochMs: Long,
    @ColumnInfo(name = "duration_sec") val durationSeconds: Long,
    @ColumnInfo(name = "start_progress") val startProgress: Float,
    @ColumnInfo(name = "end_progress") val endProgress: Float,
    @ColumnInfo(name = "day_epoch_day") val dayEpochDay: Long,
)

@Entity(tableName = "custom_fonts")
data class CustomFontEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "added_at_ms") val addedAtEpochMs: Long,
)

package app.vellum.reader.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ReadingSession(
    val id: String,
    val bookId: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val durationSeconds: Long,
    val startProgress: Float,
    val endProgress: Float,
    val dayEpochDay: Long,
)

@Serializable
data class ReadingGoals(
    val dailyMinutesGoal: Int = 30,
    val dailyProgressPercentGoal: Int = 5,
    val weeklyMinutesGoal: Int = 210,
    val yearlyBooksGoal: Int = 24,
)

data class DailyReadingSummary(
    val dayEpochDay: Long,
    val label: String,
    val minutes: Int,
)

data class MonthlyBooksSummary(
    val monthLabel: String,
    val booksCompleted: Int,
    val totalMinutes: Int,
)

data class ReadingStatistics(
    val totalBooks: Int = 0,
    val booksCompleted: Int = 0,
    val booksCurrentlyReading: Int = 0,
    val booksWantToRead: Int = 0,
    val totalReadingSeconds: Long = 0L,
    val todayReadingSeconds: Long = 0L,
    val thisWeekReadingSeconds: Long = 0L,
    val booksCompletedThisYear: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val averageSessionMinutes: Int = 0,
    val estimatedCompletionMinutesRemaining: Int? = null,
    val last7Days: List<DailyReadingSummary> = emptyList(),
    val last4Weeks: List<DailyReadingSummary> = emptyList(),
    val last6Months: List<MonthlyBooksSummary> = emptyList(),
    val recentSessions: List<ReadingSession> = emptyList(),
    val bookTimeDistribution: List<Pair<String, Int>> = emptyList(),
    val goals: ReadingGoals = ReadingGoals(),
)

data class InBookSearchResult(
    val id: String,
    val chapterTitle: String?,
    val chapterIndex: Int,
    val locatorJson: String,
    val snippetBefore: String,
    val matchedText: String,
    val snippetAfter: String,
    val progress: Float,
)

data class DictionaryEntry(
    val word: String,
    val phonetic: String? = null,
    val partOfSpeech: String? = null,
    val definitions: List<String> = emptyList(),
    val example: String? = null,
    val source: DictionarySource = DictionarySource.OFFLINE_BUILT_IN,
)

enum class DictionarySource {
    OFFLINE_BUILT_IN,
    ONLINE_LOOKUP,
    NOT_FOUND,
}

@Serializable
data class BackupManifest(
    val formatVersion: Int = 1,
    val appName: String = "Vellum",
    val appVersion: String = "1.0.0",
    val createdAtEpochMs: Long,
    val bookCount: Int,
    val bookmarkCount: Int,
    val highlightCount: Int,
    val noteCount: Int,
    val collectionCount: Int,
    val sessionCount: Int,
    val vocabularyCount: Int,
)

@Serializable
data class BackupBookRecord(
    val id: String,
    val fileHash: String,
    val title: String,
    val authors: List<String> = emptyList(),
    val publisher: String? = null,
    val description: String? = null,
    val language: String? = null,
    val series: String? = null,
    val seriesIndex: Double? = null,
    val genre: String? = null,
    val tags: List<String> = emptyList(),
    val readingStatus: ReadingStatus = ReadingStatus.WANT_TO_READ,
    val isFavorite: Boolean = false,
    val currentLocatorJson: String? = null,
    val currentChapterTitle: String? = null,
    val progress: Float = 0f,
    val totalReadingTimeSeconds: Long = 0L,
    val lastOpenedEpochMs: Long? = null,
    val dateFinishedEpochMs: Long? = null,
)

@Serializable
data class BackupCollectionLink(
    val collectionId: String,
    val bookId: String,
    val addedAtEpochMs: Long,
)

@Serializable
data class BackupPayload(
    val manifest: BackupManifest,
    val books: List<BackupBookRecord> = emptyList(),
    val collections: List<BookCollection> = emptyList(),
    val collectionLinks: List<BackupCollectionLink> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val notes: List<Note> = emptyList(),
    val vocabulary: List<VocabularyEntry> = emptyList(),
    val sessions: List<ReadingSession> = emptyList(),
    val goals: ReadingGoals = ReadingGoals(),
    val appSettings: AppSettings = AppSettings(),
    val defaultReaderPreferences: ReaderPreferences = ReaderPreferences(),
    val perBookReaderPreferences: Map<String, ReaderPreferences> = emptyMap(),
)

enum class ConflictStrategy(val displayName: String, val description: String) {
    KEEP_EXISTING("Keep Existing", "Only add items not already in your library"),
    MERGE_BY_LATEST("Smart Merge", "Keep whichever record was updated most recently"),
    PREFER_BACKUP("Prefer Backup", "Overwrite conflicting records with backup data"),
}

data class BackupPreview(
    val manifest: BackupManifest,
    val payload: BackupPayload,
    val conflictingBooks: Int = 0,
    val newCollections: Int = 0,
    val newAnnotations: Int = 0,
)

data class BackupRestoreSummary(
    val booksUpdated: Int,
    val collectionsRestored: Int,
    val bookmarksRestored: Int,
    val highlightsRestored: Int,
    val notesRestored: Int,
    val vocabularyRestored: Int,
    val sessionsRestored: Int,
)

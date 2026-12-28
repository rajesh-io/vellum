package app.vellum.reader.feature.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.database.AnnotationRepository
import app.vellum.reader.core.database.LibraryRepository
import app.vellum.reader.core.database.StatisticsRepository
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.DailyReadingSummary
import app.vellum.reader.core.model.MonthlyBooksSummary
import app.vellum.reader.core.model.ReadingGoals
import app.vellum.reader.core.model.ReadingSession
import app.vellum.reader.core.model.ReadingStatistics
import app.vellum.reader.core.model.ReadingStatus
import app.vellum.reader.core.model.VocabularyEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class StatisticsUiState(
    val stats: ReadingStatistics = ReadingStatistics(),
    val vocabulary: List<VocabularyEntry> = emptyList(),
    val booksById: Map<String, Book> = emptyMap(),
)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    libraryRepository: LibraryRepository,
    statisticsRepository: StatisticsRepository,
    private val annotationRepository: AnnotationRepository,
    private val preferencesDataSource: VellumPreferencesDataSource,
) : ViewModel() {

    val uiState: StateFlow<StatisticsUiState> = combine(
        libraryRepository.observeAllBooks(),
        statisticsRepository.observeSessions(),
        preferencesDataSource.readingGoals,
        annotationRepository.observeVocabulary(),
    ) { books, sessions, goals, vocab ->
        val stats = computeStatistics(books, sessions, goals)
        StatisticsUiState(
            stats = stats,
            vocabulary = vocab,
            booksById = books.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatisticsUiState())

    fun saveGoals(goals: ReadingGoals) {
        viewModelScope.launch {
            preferencesDataSource.setReadingGoals(goals)
        }
    }

    fun deleteVocabulary(id: String) {
        viewModelScope.launch {
            annotationRepository.deleteVocabulary(id)
        }
    }

    companion object {
        fun computeStatistics(
            books: List<Book>,
            sessions: List<ReadingSession>,
            goals: ReadingGoals,
            today: LocalDate = LocalDate.now(),
            zone: ZoneId = ZoneId.systemDefault(),
        ): ReadingStatistics {
            val todayEpoch = today.toEpochDay()
            val secondsByDay = sessions.groupBy { it.dayEpochDay }
                .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

            val totalSeconds = maxOf(
                sessions.sumOf { it.durationSeconds },
                books.sumOf { it.totalReadingTimeSeconds },
            )
            val todaySeconds = secondsByDay[todayEpoch] ?: 0L
            val weekSeconds = (0L..6L).sumOf { offset -> secondsByDay[todayEpoch - offset] ?: 0L }

            val currentYear = today.year
            val completedThisYear = books.count { book ->
                book.readingStatus == ReadingStatus.FINISHED &&
                    book.dateFinishedEpochMs?.let { ms ->
                        Instant.ofEpochMilli(ms).atZone(zone).year == currentYear
                    } == true
            }

            // Reading streak calculation
            val activeDays = secondsByDay.filterValues { it >= 60L }.keys.sorted()
            var currentStreak = 0
            var checkDay = if (activeDays.contains(todayEpoch)) todayEpoch else todayEpoch - 1
            while (activeDays.contains(checkDay)) {
                currentStreak++
                checkDay--
            }
            var longestStreak = 0
            var run = 0
            var prevDay: Long? = null
            for (d in activeDays) {
                run = if (prevDay != null && d == prevDay + 1L) run + 1 else 1
                if (run > longestStreak) longestStreak = run
                prevDay = d
            }

            val avgSessionMin = if (sessions.isNotEmpty()) {
                (sessions.map { it.durationSeconds }.average() / 60.0).toInt().coerceAtLeast(1)
            } else 0

            val dayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
            val last7 = (6L downTo 0L).map { offset ->
                val d = today.minusDays(offset)
                val sec = secondsByDay[d.toEpochDay()] ?: 0L
                DailyReadingSummary(
                    dayEpochDay = d.toEpochDay(),
                    label = d.format(dayFormatter).take(1),
                    minutes = (sec / 60L).toInt(),
                )
            }

            val last4Weeks = (3L downTo 0L).map { weekOffset ->
                val endDay = todayEpoch - (weekOffset * 7L)
                val startDay = endDay - 6L
                val totalMin = (startDay..endDay).sumOf { secondsByDay[it] ?: 0L } / 60L
                DailyReadingSummary(
                    dayEpochDay = endDay,
                    label = "W${4 - weekOffset}",
                    minutes = totalMin.toInt(),
                )
            }

            val monthFmt = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
            val last6Months = (5L downTo 0L).map { mOffset ->
                val ym = YearMonth.from(today).minusMonths(mOffset)
                val mSec = sessions.filter {
                    YearMonth.from(LocalDate.ofEpochDay(it.dayEpochDay)) == ym
                }.sumOf { it.durationSeconds }
                val mBooks = books.count { b ->
                    b.readingStatus == ReadingStatus.FINISHED &&
                        b.dateFinishedEpochMs?.let { ms ->
                            YearMonth.from(Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()) == ym
                        } == true
                }
                MonthlyBooksSummary(
                    monthLabel = ym.format(monthFmt),
                    booksCompleted = mBooks,
                    totalMinutes = (mSec / 60L).toInt(),
                )
            }

            val distribution = books
                .filter { it.totalReadingTimeSeconds > 0L }
                .sortedByDescending { it.totalReadingTimeSeconds }
                .take(5)
                .map { it.title to (it.totalReadingTimeSeconds / 60L).toInt().coerceAtLeast(1) }

            val activeReadingRem = books
                .filter { it.readingStatus == ReadingStatus.CURRENTLY_READING }
                .mapNotNull { FormatUtils.estimateMinutesRemaining(it.progress, it.totalReadingTimeSeconds, it.estimatedWordCount) }
                .takeIf { it.isNotEmpty() }
                ?.sum()

            return ReadingStatistics(
                totalBooks = books.size,
                booksCompleted = books.count { it.readingStatus == ReadingStatus.FINISHED },
                booksCurrentlyReading = books.count { it.readingStatus == ReadingStatus.CURRENTLY_READING },
                booksWantToRead = books.count { it.readingStatus == ReadingStatus.WANT_TO_READ },
                totalReadingSeconds = totalSeconds,
                todayReadingSeconds = todaySeconds,
                thisWeekReadingSeconds = weekSeconds,
                booksCompletedThisYear = completedThisYear,
                currentStreakDays = currentStreak,
                longestStreakDays = longestStreak,
                averageSessionMinutes = avgSessionMin,
                estimatedCompletionMinutesRemaining = activeReadingRem,
                last7Days = last7,
                last4Weeks = last4Weeks,
                last6Months = last6Months,
                recentSessions = sessions.take(10),
                bookTimeDistribution = distribution,
                goals = goals,
            )
        }
    }
}

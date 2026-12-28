package app.vellum.reader.feature.statistics

import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.ReadingGoals
import app.vellum.reader.core.model.ReadingSession
import app.vellum.reader.core.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatisticsCalculationTest {
    @Test
    fun `computes consecutive streak longest streak and totals accurately`() {
        val today = LocalDate.of(2026, 12, 28)
        val zone = ZoneId.of("UTC")
        val day = today.toEpochDay()
        val books = listOf(
            Book(
                id = "b1",
                title = "Book One",
                filePath = "/a",
                fileName = "a.epub",
                fileSizeBytes = 1000,
                fileHash = "h1",
                readingStatus = ReadingStatus.FINISHED,
                totalReadingTimeSeconds = 7200,
                dateAddedEpochMs = 1L,
                dateFinishedEpochMs = today.atStartOfDay(zone).toInstant().toEpochMilli(),
            ),
            Book(
                id = "b2",
                title = "Book Two",
                filePath = "/b",
                fileName = "b.epub",
                fileSizeBytes = 1000,
                fileHash = "h2",
                readingStatus = ReadingStatus.CURRENTLY_READING,
                progress = 0.5f,
                totalReadingTimeSeconds = 3600,
                estimatedWordCount = 24000,
                dateAddedEpochMs = 2L,
            ),
        )
        val sessions = listOf(
            ReadingSession("s1", "b1", 1, 2, 1800, 0f, 0.2f, day - 10),
            ReadingSession("s2", "b1", 1, 2, 1800, 0.2f, 0.4f, day - 2),
            ReadingSession("s3", "b2", 1, 2, 1200, 0f, 0.3f, day - 1),
            ReadingSession("s4", "b2", 1, 2, 2400, 0.3f, 0.5f, day),
        )
        val stats = StatisticsViewModel.computeStatistics(
            books = books,
            sessions = sessions,
            goals = ReadingGoals(dailyMinutesGoal = 30, weeklyMinutesGoal = 210, yearlyBooksGoal = 12),
            today = today,
            zone = zone,
        )
        assertEquals(2, stats.totalBooks)
        assertEquals(1, stats.booksCompleted)
        assertEquals(1, stats.booksCurrentlyReading)
        assertEquals(1, stats.booksCompletedThisYear)
        assertEquals(3, stats.currentStreakDays)
        assertEquals(3, stats.longestStreakDays)
        assertEquals(2400L, stats.todayReadingSeconds)
        assertEquals(5400L, stats.thisWeekReadingSeconds)
        assertEquals(7, stats.last7Days.size)
        assertEquals(6, stats.last6Months.size)
    }
}

package app.vellum.reader.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.Bookmark
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.Note
import app.vellum.reader.core.model.ReadingSession
import app.vellum.reader.core.model.ReadingStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VellumDatabaseTest {

    private lateinit var db: VellumDatabase
    private lateinit var libraryRepo: LibraryRepository
    private lateinit var annotationRepo: AnnotationRepository
    private lateinit var statsRepo: StatisticsRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, VellumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        libraryRepo = LibraryRepository(db.bookDao(), db.collectionDao())
        annotationRepo = AnnotationRepository(db.annotationDao())
        statsRepo = StatisticsRepository(db.statisticsDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleBook(id: String, hash: String, title: String = "Invisible Cities", series: String? = null) = Book(
        id = id,
        title = title,
        authors = listOf("Italo Calvino"),
        publisher = "Harcourt",
        series = series,
        tags = listOf("fiction", "modernism"),
        filePath = "/tmp/$id.epub",
        fileName = "$id.epub",
        fileSizeBytes = 123_456L,
        fileHash = hash,
        dateAddedEpochMs = 1_000_000L,
    )

    @Test
    fun `book progress updates status automatically and persists locator`() = runTest {
        libraryRepo.addBook(sampleBook("b1", "hash1"))
        libraryRepo.updateProgress("b1", """{"href":"ch1.xhtml"}""", "Chapter I", 0, 0.35f, 12, 40, 2_000_000L)
        val mid = libraryRepo.getBook("b1")!!
        assertEquals(ReadingStatus.CURRENTLY_READING, mid.readingStatus)
        assertEquals(0.35f, mid.progress, 0.001f)
        assertEquals("""{"href":"ch1.xhtml"}""", mid.currentLocatorJson)

        libraryRepo.updateProgress("b1", """{"href":"ch9.xhtml"}""", "Epilogue", 9, 1.0f, 40, 40, 3_000_000L)
        val done = libraryRepo.getBook("b1")!!
        assertEquals(ReadingStatus.FINISHED, done.readingStatus)
        assertNotNull(done.dateFinishedEpochMs)
    }

    @Test
    fun `library search matches title author series publisher and tags`() = runTest {
        libraryRepo.addBook(sampleBook("b1", "h1", "The Left Hand of Darkness", series = "Hainish Cycle"))
        libraryRepo.addBook(sampleBook("b2", "h2", "Meditations"))
        assertEquals(1, libraryRepo.searchBooks("Hainish").first().size)
        assertEquals(2, libraryRepo.searchBooks("Harcourt").first().size)
        assertEquals(2, libraryRepo.searchBooks("modernism").first().size)
        assertEquals(0, libraryRepo.searchBooks("nonexistent").first().size)
    }

    @Test
    fun `collections support multiple books and deleting collection preserves books`() = runTest {
        libraryRepo.addBook(sampleBook("b1", "h1"))
        libraryRepo.addBook(sampleBook("b2", "h2", "Ficciones"))
        val col = libraryRepo.createCollection("Nightstand", "Short essays and fiction")
        libraryRepo.addBookToCollection(col.id, "b1")
        libraryRepo.addBookToCollection(col.id, "b2")
        assertEquals(2, libraryRepo.observeBooksInCollection(col.id).first().size)

        libraryRepo.deleteCollection(col.id)
        assertEquals(0, libraryRepo.observeCollections().first().size)
        assertEquals(2, libraryRepo.getAllBooks().size)
    }

    @Test
    fun `annotations bookmarks highlights notes persist and cascade delete with book`() = runTest {
        libraryRepo.addBook(sampleBook("b1", "h1"))
        annotationRepo.saveBookmark(Bookmark("bm1", "b1", "Opening", "{}", "Ch 1", 0, 0.1f, null, 100L))
        annotationRepo.renameBookmark("bm1", "Favorite opening")
        assertEquals("Favorite opening", annotationRepo.observeBookmarksForBook("b1").first().single().title)

        annotationRepo.saveHighlight(
            Highlight("hl1", "b1", "Cities, like dreams", HighlightColor.AMBER, "{}", "Ch 1", 0, 0.12f, null, 100L, 100L),
        )
        annotationRepo.updateHighlightColor("hl1", HighlightColor.SAGE)
        assertEquals(HighlightColor.SAGE, annotationRepo.observeHighlightsForBook("b1").first().single().color)

        annotationRepo.saveNote(Note("n1", "b1", "hl1", "Theme", "Memory and desire", "Cities, like dreams", "{}", "Ch 1", 0, 100L, 100L))
        assertEquals(1, annotationRepo.searchNotes("Memory").first().size)

        statsRepo.recordSession(ReadingSession("s1", "b1", 1000L, 1600L, 600L, 0f, 0.12f, 20000L))
        assertEquals(1, statsRepo.getAllSessions().size)

        libraryRepo.removeFromLibrary("b1", deleteImportedFiles = false)
        assertNull(libraryRepo.getBook("b1"))
        assertTrue(annotationRepo.getAllBookmarks().isEmpty())
        assertTrue(annotationRepo.getAllHighlights().isEmpty())
        assertTrue(annotationRepo.getAllNotes().isEmpty())
        assertTrue(statsRepo.getAllSessions().isEmpty())
    }
}

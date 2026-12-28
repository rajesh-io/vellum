package app.vellum.reader.core.epub

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.vellum.reader.core.database.AnnotationRepository
import app.vellum.reader.core.database.LibraryRepository
import app.vellum.reader.core.database.StatisticsRepository
import app.vellum.reader.core.database.VellumDatabase
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.Bookmark
import app.vellum.reader.core.model.ConflictStrategy
import app.vellum.reader.core.model.DictionarySource
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.Note
import app.vellum.reader.core.model.ReadingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EpubCompatibilityAndBackupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var engine: ReadiumEpubEngine
    private lateinit var dictionary: DictionaryService
    private lateinit var db: VellumDatabase
    private lateinit var libraryRepo: LibraryRepository
    private lateinit var annotationRepo: AnnotationRepository
    private lateinit var statsRepo: StatisticsRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        engine = ReadiumEpubEngine(context, Dispatchers.IO)
        dictionary = DictionaryService(Dispatchers.IO)
        db = Room.inMemoryDatabaseBuilder(context, VellumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        libraryRepo = LibraryRepository(db.bookDao(), db.collectionDao())
        annotationRepo = AnnotationRepository(db.annotationDao())
        statsRepo = StatisticsRepository(db.statisticsDao())
        backupManager = BackupManager(
            libraryRepository = libraryRepo,
            annotationRepository = annotationRepo,
            statisticsRepository = statsRepo,
            preferencesDataSource = VellumPreferencesDataSource(context),
            ioDispatcher = Dispatchers.IO,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun writeStoredEntry(zip: ZipOutputStream, name: String, data: ByteArray) {
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = data.size.toLong()
            compressedSize = data.size.toLong()
            crc = CRC32().apply { update(data) }.value
        }
        zip.putNextEntry(entry)
        zip.write(data)
        zip.closeEntry()
    }

    private fun createEpub3(
        name: String,
        title: String = "The Art of Quiet Reading",
        author: String = "Elena Vance",
        language: String = "en",
        fixedLayout: Boolean = false,
        rtl: Boolean = false,
        chapterCount: Int = 2,
        chapterBody: (Int) -> String = { idx ->
            "<p>In chapter ${idx + 1}, the library stood luminous and quiet, full of serendipity and ancient parchment.</p>"
        },
        includeCover: Boolean = false,
    ): File {
        val file = tempFolder.newFile(name)
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            writeStoredEntry(zip, "mimetype", "application/epub+zip".toByteArray(Charsets.UTF_8))

            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles>
                        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                    </rootfiles>
                </container>""".trimIndent().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()

            val manifestChapters = (0 until chapterCount).joinToString("\n") {
                """<item id="ch$it" href="ch$it.xhtml" media-type="application/xhtml+xml"/>"""
            }
            val spineChapters = (0 until chapterCount).joinToString("\n") {
                """<itemref idref="ch$it"/>"""
            }
            val layoutMeta = if (fixedLayout) """<meta property="rendition:layout">pre-paginated</meta>""" else ""
            val pageDir = if (rtl) """ page-progression-direction="rtl"""" else ""
            val coverManifest = if (includeCover) """<item id="cover" href="cover.png" media-type="image/png" properties="cover-image"/>""" else ""

            zip.putNextEntry(ZipEntry("OEBPS/content.opf"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:identifier id="uid">urn:uuid:12345678-1234-1234-1234-1234567890ab</dc:identifier>
                        <dc:title>$title</dc:title>
                        <dc:creator>$author</dc:creator>
                        <dc:publisher>Vellum Press</dc:publisher>
                        <dc:description>A &lt;em&gt;timeless&lt;/em&gt; meditation on books.</dc:description>
                        <dc:language>$language</dc:language>
                        <dc:subject>Essays</dc:subject>
                        <meta property="dcterms:modified">2026-01-01T00:00:00Z</meta>
                        $layoutMeta
                    </metadata>
                    <manifest>
                        <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                        $coverManifest
                        $manifestChapters
                    </manifest>
                    <spine$pageDir>
                        $spineChapters
                    </spine>
                </package>""".trimIndent().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()

            val navItems = (0 until chapterCount).joinToString("\n") {
                """<li><a href="ch$it.xhtml">Chapter ${it + 1}</a></li>"""
            }
            zip.putNextEntry(ZipEntry("OEBPS/nav.xhtml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
                <head><title>Contents</title></head>
                <body><nav epub:type="toc"><ol>$navItems</ol></nav></body>
                </html>""".trimIndent().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()

            val dirAttr = if (rtl) """ dir="rtl"""" else ""
            for (i in 0 until chapterCount) {
                zip.putNextEntry(ZipEntry("OEBPS/ch$i.xhtml"))
                zip.write(
                    """<?xml version="1.0" encoding="UTF-8"?>
                    <html xmlns="http://www.w3.org/1999/xhtml"$dirAttr>
                    <head><title>Chapter ${i + 1}</title></head>
                    <body><h1>Chapter ${i + 1}</h1>${chapterBody(i)}</body>
                    </html>""".trimIndent().toByteArray(Charsets.UTF_8),
                )
                zip.closeEntry()
            }

            if (includeCover) {
                // Minimal valid 1x1 PNG
                val png = byteArrayOf(
                    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                    0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                    0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
                    0x08, 0x02, 0x00, 0x00, 0x00, 0x90.toByte(), 0x77, 0x53, 0xDE.toByte(),
                    0x00, 0x00, 0x00, 0x0C, 0x49, 0x44, 0x41, 0x54,
                    0x08, 0xD7.toByte(), 0x63, 0xF8.toByte(), 0xCF.toByte(), 0xC0.toByte(), 0x00, 0x00, 0x03, 0x01, 0x01, 0x00,
                    0x18, 0xDD.toByte(), 0x8D.toByte(), 0xB0.toByte(),
                    0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
                    0xAE.toByte(), 0x42, 0x60, 0x82.toByte(),
                )
                zip.putNextEntry(ZipEntry("OEBPS/cover.png"))
                zip.write(png)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun createEpub2(name: String): File {
        val file = tempFolder.newFile(name)
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            writeStoredEntry(zip, "mimetype", "application/epub+zip".toByteArray(Charsets.UTF_8))
            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles><rootfile full-path="content.opf" media-type="application/oebps-package+xml"/></rootfiles>
                </container>""".trimIndent().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("content.opf"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="bookid">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>Classic EPUB 2 Edition</dc:title>
                        <dc:creator>Arthur Pendelton</dc:creator>
                        <dc:identifier id="bookid">id-epub2-001</dc:identifier>
                        <dc:language>en</dc:language>
                    </metadata>
                    <manifest>
                        <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                        <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
                    </manifest>
                    <spine toc="ncx"><itemref idref="ch1"/></spine>
                </package>""".trimIndent().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("toc.ncx"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8"?>
                <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
                    <head><meta name="dtb:uid" content="id-epub2-001"/></head>
                    <docTitle><text>Classic EPUB 2 Edition</text></docTitle>
                    <navMap><navPoint id="np1" playOrder="1"><navLabel><text>Opening</text></navLabel><content src="ch1.xhtml"/></navPoint></navMap>
                </ncx>""".trimIndent().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("ch1.xhtml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml"><head><title>Opening</title></head>
                <body><p>A crisp evening settled over the valley and every lantern glowed softly.</p></body></html>""".trimIndent().toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()
        }
        return file
    }

    @Test
    fun `Readium parses EPUB 3 metadata TOC paragraphs and search`() = runTest {
        val file = createEpub3("sample3.epub", includeCover = true, chapterCount = 3)
        val info = engine.inspectEpub(file).getOrThrow()
        assertEquals("The Art of Quiet Reading", info.title)
        assertEquals(listOf("Elena Vance"), info.authors)
        assertEquals("Vellum Press", info.publisher)
        assertEquals("3.0", info.epubVersion)
        assertFalse(info.isFixedLayout)
        assertEquals(3, info.tableOfContents.size)
        assertTrue(info.estimatedWordCount > 20)

        val paragraphs = engine.extractReadableParagraphs(file, 0)
        assertTrue(paragraphs.any { it.contains("serendipity", ignoreCase = true) })

        val matches = engine.searchText(file, "serendipity")
        assertTrue(matches.isNotEmpty())
    }

    @Test
    fun `Readium parses EPUB 2 classic NCX publication`() = runTest {
        val file = createEpub2("sample2.epub")
        val info = engine.inspectEpub(file).getOrThrow()
        assertEquals("Classic EPUB 2 Edition", info.title)
        assertEquals(listOf("Arthur Pendelton"), info.authors)
        assertEquals("2.0", info.epubVersion)
        assertEquals("Opening", info.tableOfContents.first().title)
    }

    @Test
    fun `Readium parses RTL Arabic, CJK multilingual, fixed-layout, and large EPUB 3 files`() = runTest {
        val rtl = createEpub3("rtl.epub", title = "كتاب القراءة", author = "مؤلف", language = "ar", rtl = true, chapterBody = { "<p>مرحبا بكم في عالم الكتب الهادئ</p>" })
        val rtlInfo = engine.inspectEpub(rtl).getOrThrow()
        assertEquals("ar", rtlInfo.language)
        assertEquals("كتاب القراءة", rtlInfo.title)

        val cjk = createEpub3("cjk.epub", title = "静かな読書", author = "山田太郎", language = "ja", chapterBody = { "<p>静かな図書館で本を読む時間。Café &amp; Bücher.</p>" })
        val cjkInfo = engine.inspectEpub(cjk).getOrThrow()
        assertEquals("静かな読書", cjkInfo.title)

        val fxl = createEpub3("fxl.epub", title = "Monograph Plates", fixedLayout = true)
        assertTrue(engine.inspectEpub(fxl).getOrThrow().isFixedLayout)

        val large = createEpub3("large.epub", title = "Complete Essays", chapterCount = 30)
        assertEquals(30, engine.inspectEpub(large).getOrThrow().tableOfContents.size)
    }

    @Test
    fun `Readium rejects malformed and malicious zip-slip EPUBs safely`() = runTest {
        val corrupt = tempFolder.newFile("corrupt.epub").apply { writeBytes("not a zip at all".toByteArray()) }
        assertTrue(engine.inspectEpub(corrupt).isFailure)

        val evil = tempFolder.newFile("evil.epub")
        ZipOutputStream(FileOutputStream(evil)).use { zip ->
            zip.putNextEntry(ZipEntry("../../etc/passwd"))
            zip.write("x".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write("<container/>".toByteArray())
            zip.closeEntry()
        }
        assertTrue(engine.inspectEpub(evil).isFailure)
    }

    @Test
    fun `Offline dictionary resolves exact and stemmed literary words without network`() = runTest {
        val exact = dictionary.lookup("serendipity", allowOnline = false)
        assertEquals(DictionarySource.OFFLINE_BUILT_IN, exact.source)
        assertTrue(exact.definitions.isNotEmpty())

        val stemmed = dictionary.lookup("luminousness", allowOnline = false)
        assertEquals(DictionarySource.OFFLINE_BUILT_IN, stemmed.source)

        val missing = dictionary.lookup("zzqwxunknown", allowOnline = false)
        assertEquals(DictionarySource.NOT_FOUND, missing.source)
    }

    @Test
    fun `BackupManager round-trips ZIP backup preview restore and Markdown export`() = runTest {
        val book = Book(
            id = "b1", title = "Invisible Cities", authors = listOf("Italo Calvino"),
            filePath = "/tmp/b1.epub", fileName = "b1.epub", fileSizeBytes = 50_000, fileHash = "hash-calvino",
            readingStatus = ReadingStatus.CURRENTLY_READING, progress = 0.42f, dateAddedEpochMs = 100L, lastOpenedEpochMs = 500L,
        )
        libraryRepo.addBook(book)
        val col = libraryRepo.createCollection("Nightstand")
        libraryRepo.addBookToCollection(col.id, book.id)
        annotationRepo.saveBookmark(Bookmark("bm1", "b1", "Chapter 3", "{}", "Ch 3", 2, 0.4f, null, 200L))
        annotationRepo.saveHighlight(Highlight("hl1", "b1", "Cities are a set of things.", HighlightColor.AMBER, "{}", "Ch 3", 2, 0.41f, "Core motif", 200L, 200L))
        annotationRepo.saveNote(Note("n1", "b1", "hl1", "Theme", "Memory shapes geography", "Cities are a set of things.", "{}", "Ch 3", 2, 200L, 200L))

        val outBytes = ByteArrayOutputStream()
        val manifest = backupManager.exportBackup(outBytes).getOrThrow()
        assertEquals(1, manifest.bookCount)
        assertEquals(1, manifest.highlightCount)
        assertEquals(1, manifest.bookmarkCount)
        assertEquals(1, manifest.noteCount)

        // Delete annotations & verify restore brings them back
        annotationRepo.deleteBookmark("bm1")
        annotationRepo.deleteHighlight("hl1")
        annotationRepo.deleteNote("n1")
        assertTrue(annotationRepo.getAllHighlights().isEmpty())

        val preview = backupManager.inspectBackup(ByteArrayInputStream(outBytes.toByteArray())).getOrThrow()
        assertEquals(1, preview.conflictingBooks)
        assertEquals(3, preview.newAnnotations)

        val summary = backupManager.restoreBackup(preview.payload, ConflictStrategy.MERGE_BY_LATEST, restorePreferences = false).getOrThrow()
        assertEquals(1, summary.bookmarksRestored)
        assertEquals(1, summary.highlightsRestored)
        assertEquals(1, summary.notesRestored)
        assertNotNull(annotationRepo.getAllHighlights().firstOrNull())

        val md = backupManager.formatAnnotationsAsMarkdown(book, annotationRepo.getAllHighlights(), annotationRepo.getAllNotes())
        assertTrue(md.contains("# Invisible Cities"))
        assertTrue(md.contains("Cities are a set of things."))
        assertTrue(md.contains("Memory shapes geography"))
    }
}

package app.vellum.reader.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipSafetyTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `isSafeEntryPath blocks traversal and null bytes`() {
        val dest = tempFolder.newFolder("safe_dest")
        assertTrue(ZipSafety.isSafeEntryPath(dest, "OEBPS/chapter1.xhtml"))
        assertTrue(ZipSafety.isSafeEntryPath(dest, "META-INF/container.xml"))
        assertFalse(ZipSafety.isSafeEntryPath(dest, "../secret.txt"))
        assertFalse(ZipSafety.isSafeEntryPath(dest, "OEBPS/../../etc/passwd"))
        assertFalse(ZipSafety.isSafeEntryPath(dest, "/etc/passwd"))
        assertFalse(ZipSafety.isSafeEntryPath(dest, "\\Windows\\system32"))
        assertFalse(ZipSafety.isSafeEntryPath(dest, "chapter\u0000.xhtml"))
    }

    @Test
    fun `validateEpubArchive accepts valid minimal epub`() {
        val file = tempFolder.newFile("valid.epub")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry("mimetype"))
            zip.write("application/epub+zip".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write("<container/>".toByteArray())
            zip.closeEntry()
        }
        val result = ZipSafety.validateEpubArchive(file)
        assertTrue(result is ZipSafety.ValidationResult.Valid)
        val valid = result as ZipSafety.ValidationResult.Valid
        assertTrue(valid.hasContainerXml)
        assertTrue(valid.hasMimetype)
        assertEquals(2, valid.entryCount)
    }

    @Test
    fun `validateEpubArchive rejects zip slip entry`() {
        val file = tempFolder.newFile("evil.epub")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry("../../evil.sh"))
            zip.write("echo pwned".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write("<container/>".toByteArray())
            zip.closeEntry()
        }
        val result = ZipSafety.validateEpubArchive(file)
        assertTrue(result is ZipSafety.ValidationResult.Invalid)
    }

    @Test
    fun `validateEpubArchive rejects missing container xml`() {
        val file = tempFolder.newFile("nocontainer.epub")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry("mimetype"))
            zip.write("application/epub+zip".toByteArray())
            zip.closeEntry()
        }
        assertTrue(ZipSafety.validateEpubArchive(file) is ZipSafety.ValidationResult.Invalid)
    }

    @Test
    fun `validateEpubArchive rejects wrong mimetype`() {
        val file = tempFolder.newFile("wrongmime.epub")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry("mimetype"))
            zip.write("application/pdf".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write("<container/>".toByteArray())
            zip.closeEntry()
        }
        assertTrue(ZipSafety.validateEpubArchive(file) is ZipSafety.ValidationResult.Invalid)
    }

    @Test
    fun `validateEpubArchive rejects empty file`() {
        val file = tempFolder.newFile("empty.epub")
        assertTrue(ZipSafety.validateEpubArchive(file) is ZipSafety.ValidationResult.Invalid)
    }

    @Test
    fun `isSafeExternalUrl permits only http and https`() {
        assertTrue(ZipSafety.isSafeExternalUrl("https://en.wikipedia.org/wiki/Vellum"))
        assertTrue(ZipSafety.isSafeExternalUrl("http://example.com"))
        assertFalse(ZipSafety.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(ZipSafety.isSafeExternalUrl("file:///etc/passwd"))
        assertFalse(ZipSafety.isSafeExternalUrl("content://app.vellum/secret"))
    }

    @Test
    fun `HashUtils sha256 produces consistent hash for duplicate detection`() {
        val f1 = tempFolder.newFile("a.epub").apply { writeBytes("hello epub".toByteArray()) }
        val f2 = tempFolder.newFile("b.epub").apply { writeBytes("hello epub".toByteArray()) }
        val f3 = tempFolder.newFile("c.epub").apply { writeBytes("different epub".toByteArray()) }
        assertEquals(HashUtils.sha256(f1), HashUtils.sha256(f2))
        assertFalse(HashUtils.sha256(f1) == HashUtils.sha256(f3))
    }

    @Test
    fun `FormatUtils formats times sizes and estimates correctly`() {
        assertEquals("0m", FormatUtils.formatReadingTime(0))
        assertEquals("1m", FormatUtils.formatReadingTime(30))
        assertEquals("2h 15m", FormatUtils.formatReadingTime(2 * 3600 + 15 * 60))
        assertEquals("500 B", FormatUtils.formatFileSize(500))
        assertEquals("2 MB", FormatUtils.formatFileSize(2L * 1024 * 1024))
        assertEquals(0, FormatUtils.estimateMinutesRemaining(1.0f, 1000L, 50000))
        val est = FormatUtils.estimateMinutesRemaining(0.0f, 0L, 24000, wordsPerMinute = 240)
        assertEquals(100, est)
    }
}

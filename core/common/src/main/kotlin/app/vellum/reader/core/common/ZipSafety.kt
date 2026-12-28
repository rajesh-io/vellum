package app.vellum.reader.core.common

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Security validator for EPUB and backup ZIP archives.
 * Protects against Zip Slip (path traversal), zip bombs (compression ratio & total size limits),
 * and excessive entry counts.
 */
object ZipSafety {
    const val MAX_ARCHIVE_BYTES: Long = 512L * 1024L * 1024L // 512 MB compressed
    const val MAX_UNCOMPRESSED_BYTES: Long = 1024L * 1024L * 1024L // 1 GB uncompressed
    const val MAX_SINGLE_ENTRY_BYTES: Long = 128L * 1024L * 1024L // 128 MB per entry
    const val MAX_ENTRY_COUNT: Int = 20_000
    const val MAX_COMPRESSION_RATIO: Double = 100.0
    const val MAX_BACKUP_JSON_BYTES: Long = 64L * 1024L * 1024L // 64 MB JSON payload

    sealed class ValidationResult {
        data class Valid(val entryCount: Int, val hasContainerXml: Boolean, val hasMimetype: Boolean) : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()
    }

    /**
     * Returns true if the resolved path for [entryName] stays strictly inside [destDir].
     */
    fun isSafeEntryPath(destDir: File, entryName: String): Boolean {
        if (entryName.isBlank()) return false
        if (entryName.startsWith("/") || entryName.startsWith("\\")) return false
        if (entryName.contains('\u0000')) return false
        val normalized = entryName.replace('\\', '/')
        if (normalized.split('/').any { it == ".." }) return false
        return try {
            val destCanonical = destDir.canonicalPath + File.separator
            val targetCanonical = File(destDir, entryName).canonicalPath
            targetCanonical.startsWith(destCanonical) || targetCanonical == destDir.canonicalPath
        } catch (_: IOException) {
            false
        }
    }

    /**
     * Validates an EPUB archive before passing it to the reading engine or extracting entries.
     */
    fun validateEpubArchive(file: File): ValidationResult {
        if (!file.exists() || !file.isFile) {
            return ValidationResult.Invalid("The selected file could not be found.")
        }
        if (file.length() == 0L) {
            return ValidationResult.Invalid("This file is empty and cannot be imported.")
        }
        if (file.length() > MAX_ARCHIVE_BYTES) {
            return ValidationResult.Invalid("This EPUB file exceeds the maximum supported size (512 MB).")
        }

        val scratchRoot = File("/safe_epub_root")
        return try {
            ZipFile(file).use { zip ->
                var entryCount = 0
                var totalUncompressed = 0L
                var hasContainerXml = false
                var hasMimetype = false

                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    entryCount++
                    if (entryCount > MAX_ENTRY_COUNT) {
                        return ValidationResult.Invalid("This archive contains too many files to be processed safely.")
                    }
                    if (!isSafeEntryPath(scratchRoot, entry.name)) {
                        return ValidationResult.Invalid("This archive contains unsafe file paths and was rejected.")
                    }

                    val declaredSize = entry.size
                    if (declaredSize > MAX_SINGLE_ENTRY_BYTES) {
                        return ValidationResult.Invalid("An internal file inside this EPUB is too large.")
                    }
                    if (declaredSize > 0L) {
                        totalUncompressed += declaredSize
                        if (totalUncompressed > MAX_UNCOMPRESSED_BYTES) {
                            return ValidationResult.Invalid("The expanded content of this EPUB exceeds safe limits.")
                        }
                        val compressed = entry.compressedSize
                        if (compressed > 0L && (declaredSize.toDouble() / compressed.toDouble()) > MAX_COMPRESSION_RATIO && declaredSize > 1_048_576L) {
                            return ValidationResult.Invalid("This archive has an unsafe compression ratio and was rejected.")
                        }
                    }

                    val lowerName = entry.name.lowercase()
                    if (lowerName == "meta-inf/container.xml") hasContainerXml = true
                    if (lowerName == "mimetype") hasMimetype = true
                }

                if (!hasContainerXml) {
                    return ValidationResult.Invalid("This file is missing EPUB structure metadata (container.xml).")
                }

                // Verify mimetype content if present (warn-tolerant for slightly malformed EPUBs: accept epub string).
                if (hasMimetype) {
                    val mimeEntry = zip.getEntry("mimetype")
                    if (mimeEntry != null) {
                        val mimeText = zip.getInputStream(mimeEntry).use { readBoundedUtf8(it, 256) }.trim()
                        if (!mimeText.equals("application/epub+zip", ignoreCase = true)) {
                            return ValidationResult.Invalid("This file does not identify as a valid EPUB publication.")
                        }
                    }
                }

                ValidationResult.Valid(entryCount, hasContainerXml, hasMimetype)
            }
        } catch (_: Exception) {
            ValidationResult.Invalid("This file is not a valid or readable EPUB archive.")
        }
    }

    /**
     * Reads at most [maxBytes] bytes from [input] to defend against spoofed zip entry headers.
     */
    fun readBoundedBytes(input: InputStream, maxBytes: Long): ByteArray {
        val buffer = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw SecurityException("Entry exceeded maximum allowed uncompressed size.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun readBoundedUtf8(input: InputStream, maxBytes: Long): String =
        readBoundedBytes(input, maxBytes).toString(Charsets.UTF_8)

    fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim()
        return cleaned.ifBlank { "book" }.take(100)
    }

    fun isSafeExternalUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    fun isZipMagicHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())
    }
}

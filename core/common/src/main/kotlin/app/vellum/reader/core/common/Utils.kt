package app.vellum.reader.core.common

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.text.DecimalFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object HashUtils {
    fun sha256(file: File): String {
        file.inputStream().buffered().use { return sha256(it) }
    }

    fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

object FormatUtils {
    fun formatReadingTime(totalSeconds: Long): String {
        if (totalSeconds <= 0L) return "0m"
        val minutes = totalSeconds / 60L
        val hours = minutes / 60L
        val remMinutes = minutes % 60L
        return when {
            hours == 0L -> "${minutes.coerceAtLeast(1)}m"
            remMinutes == 0L -> "${hours}h"
            else -> "${hours}h ${remMinutes}m"
        }
    }

    fun formatMinutes(minutes: Int): String = formatReadingTime(minutes.toLong() * 60L)

    fun formatRelativeTime(epochMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (epochMs == null || epochMs <= 0L) return "Never opened"
        val diffSeconds = ((nowMs - epochMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60L -> "Just now"
            diffSeconds < 3600L -> "${diffSeconds / 60L}m ago"
            diffSeconds < 86_400L -> "${diffSeconds / 3600L}h ago"
            diffSeconds < 172_800L -> "Yesterday"
            diffSeconds < 604_800L -> "${diffSeconds / 86_400L}d ago"
            else -> {
                val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
                date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
            }
        }
    }

    fun formatDate(epochMs: Long): String {
        val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        return date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${DecimalFormat("#.#").format(kb)} KB"
        val mb = kb / 1024.0
        if (mb < 1024.0) return "${DecimalFormat("#.#").format(mb)} MB"
        val gb = mb / 1024.0
        return "${DecimalFormat("#.##").format(gb)} GB"
    }

    fun currentEpochDay(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zoneId).toEpochDay()

    fun estimateMinutesRemaining(
        progress: Float,
        totalReadingSeconds: Long,
        estimatedWordCount: Int,
        wordsPerMinute: Int = 240,
    ): Int? {
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped >= 0.999f) return 0
        val remainingFraction = 1f - clamped
        if (clamped >= 0.08f && totalReadingSeconds >= 180L) {
            val projectedTotalSec = totalReadingSeconds / clamped
            return ((projectedTotalSec * remainingFraction) / 60f).toInt().coerceAtLeast(1)
        }
        if (estimatedWordCount > 0) {
            val totalMinutes = estimatedWordCount.toFloat() / wordsPerMinute.coerceAtLeast(80)
            return (totalMinutes * remainingFraction).toInt().coerceAtLeast(1)
        }
        return null
    }

    fun formatClock(epochMs: Long = System.currentTimeMillis()): String {
        val time = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime()
        return time.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    }

    fun userFriendlyError(throwable: Throwable?, fallback: String = "Something went wrong. Please try again."): String {
        val msg = throwable?.message.orEmpty()
        return when {
            throwable is SecurityException -> msg.ifBlank { "This file could not be safely processed." }
            msg.contains("ENOSPC", ignoreCase = true) || msg.contains("No space", ignoreCase = true) ->
                "Your device does not have enough storage space to complete this action."
            msg.contains("Permission", ignoreCase = true) ->
                "Storage access was revoked. Please select the file again."
            msg.contains("FileNotFound", ignoreCase = true) || msg.contains("ENOENT", ignoreCase = true) ->
                "The file could not be found on your device."
            else -> fallback
        }
    }

    fun stableColorIndex(seed: String, bucketCount: Int): Int {
        if (bucketCount <= 0) return 0
        return abs(seed.hashCode()) % bucketCount
    }
}

package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object Formatters {
    fun formatDuration(durationMs: Long): String {
        val totalSeconds = max(0L, durationMs) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatTotalHours(totalDurationMs: Long, isArabic: Boolean): String {
        val hours = max(0L, totalDurationMs) / 3_600_000.0
        return if (isArabic) {
            String.format(Locale.US, "%.1f ساعة", hours)
        } else {
            String.format(Locale.US, "%.1f hrs", hours)
        }
    }

    fun formatFileSize(bytes: Long): String {
        val b = max(0L, bytes)
        return when {
            b >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", b / 1_073_741_824.0)
            b >= 1_048_576L -> String.format(Locale.US, "%.1f MB", b / 1_048_576.0)
            b >= 1_024L -> String.format(Locale.US, "%.1f KB", b / 1_024.0)
            else -> "$b B"
        }
    }

    fun formatDate(epochMs: Long, isArabic: Boolean): String {
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val fmt = SimpleDateFormat("yyyy/MM/dd  HH:mm", locale)
        return fmt.format(Date(epochMs))
    }

    fun sanitizeFileName(raw: String, fallback: String = "lecture"): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .take(60)
        return cleaned.ifBlank { fallback }
    }
}

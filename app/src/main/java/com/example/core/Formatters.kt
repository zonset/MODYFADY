package com.example.core

import java.util.Locale

object Formatters {
    fun formatCount(count: Long): String = when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun stripMarkdown(input: String): String =
        input
            .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "") // remove images
            .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1") // unwrap links
            .replace(Regex("<[^>]+>"), " ") // strip simple HTML tags
            .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "") // headings
            .replace(Regex("[*_`~]{1,3}"), "") // emphasis/code markers
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

    fun relativeTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Never"
        val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
        val mins = diff / 60_000L
        val hours = mins / 60L
        val days = hours / 24L
        return when {
            mins < 1 -> "Just now"
            mins < 60 -> "${mins}m ago"
            hours < 24 -> "${hours}h ago"
            days < 30 -> "${days}d ago"
            else -> "${days / 30}mo ago"
        }
    }
}

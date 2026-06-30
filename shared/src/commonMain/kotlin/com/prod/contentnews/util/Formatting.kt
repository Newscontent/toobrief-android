package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article
import kotlinx.datetime.Clock

fun Article.relativePublishedTime(): String =
    formatRelativeTime(publishedAtEpochMillis, Clock.System.now().toEpochMilliseconds())

fun formatRelativeTime(epochMillis: Long, nowMillis: Long = Clock.System.now().toEpochMilliseconds()): String {
    val diffMillis = (nowMillis - epochMillis).coerceAtLeast(0)
    val minutes = diffMillis / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 1_440 -> "${minutes / 60} hr ago"
        minutes < 43_200 -> "${minutes / 1_440} days ago"
        else -> "${minutes / 43_200} mo ago"
    }
}

fun String.toSixtyWordSummary(): String {
    val words = trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size <= 60) return words.joinToString(" ")
    return words.take(60).joinToString(" ") + "…"
}

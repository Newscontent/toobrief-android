package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

private val hnMetadataPattern = Regex(
    pattern = "(Article URL:|Comments URL:|Points:\\s*\\d+|#\\s*Comments:)",
    option = RegexOption.IGNORE_CASE,
)

fun Article.isWeakSummary(): Boolean {
    if (isMetadataOnly()) return true
    val cleaned = summary.trim()
    if (cleaned.isEmpty()) return true
    if (cleaned.startsWith("Headline and link only", ignoreCase = true)) return true
    if (hnMetadataPattern.containsMatchIn(cleaned)) return true
    val words = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size < 12) return true
    val urlLike = words.count { word -> word.startsWith("http") || "://" in word }
    return urlLike >= 2 || (words.isNotEmpty() && urlLike.toFloat() / words.size > 0.2f)
}

/**
 * 60-word brief for feed/detail UI, or null when the story is link-only metadata.
 */
fun Article.feedSummaryText(): String? {
    if (isMetadataOnly() || isWeakSummary()) return null
    return summary.toSixtyWordSummary()
}

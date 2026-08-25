package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

fun publisherCopyrightLine(publisherName: String): String =
    "© ${publisherName.trim()}. All rights remain with the publisher."

fun Article.publisherCopyrightLine(): String = publisherCopyrightLine(publisher.name)

/**
 * Card footer: `few hours ago | Technology | Livemint`
 * Shown as the card's meta line (time | desk | publisher).
 */
fun Article.feedAttributionLine(): String {
    val time = relativePublishedTime()
    val desk = when {
        !recommendationLabel.isNullOrBlank() -> recommendationLabel!!.trim()
        else -> category.displayName
    }
    val source = feedSourceLabel()
    return "$time | $desk | $source"
}

/** Short publisher label for the feed source row and attribution footer. */
fun Article.feedSourceLabel(): String = compactPublisherLabel()

/** Prefer a short source name; reject headline-like publisher strings. */
private fun Article.compactPublisherLabel(): String {
    val raw = publisher.name.trim()
    val cleaned = raw
        .removePrefix("SECTIONS")
        .removePrefix("Sections")
        .trim(' ', '|', '-', ':')
    val looksLikeHeadline = cleaned.length > 32 ||
        cleaned.split(Regex("\\s+")).size > 4 ||
        cleaned.contains(" joins ", ignoreCase = true)
    if (cleaned.isBlank() || looksLikeHeadline) {
        val host = publisher.homeUrl
            .substringAfter("://", missingDelimiterValue = "")
            .substringBefore('/')
            .removePrefix("www.")
        if (host.isNotBlank()) return host.take(28)
        return "Source"
    }
    return cleaned
}

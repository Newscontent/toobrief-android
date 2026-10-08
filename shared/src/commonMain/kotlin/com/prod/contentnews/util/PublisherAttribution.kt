package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

fun publisherCopyrightLine(publisherName: String): String =
    "© ${publisherName.trim()}. All rights remain with the publisher."

fun Article.publisherCopyrightLine(): String = publisherCopyrightLine(publisher.name)

/**
 * Card footer: `few hours ago | Technology | Livemint`
 * Multi-source clusters append `· 5 sources`.
 */
fun Article.feedAttributionLine(): String {
    val time = relativePublishedTime()
    val desk = when {
        "story_update_verified" in tags -> "Updated · ${category.displayName}"
        !recommendationLabel.isNullOrBlank() -> recommendationLabel!!.trim()
        else -> category.displayName
    }
    val source = feedSourceLabel()
    val base = "$time | $desk | $source"
    return if (clusterSourceCount > 1) {
        "$base · $clusterSourceCount sources"
    } else {
        base
    }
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

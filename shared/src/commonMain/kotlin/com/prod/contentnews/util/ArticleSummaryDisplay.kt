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
 * 70-word brief for feed/detail UI, or null when the story is link-only metadata.
 */
fun Article.feedSummaryText(): String? {
    if (isMetadataOnly() || isWeakSummary()) return null
    return summary.toSixtyWordSummary()
}

/**
 * Normalized feed body: every card targets the same word count using summary,
 * headline, why-it-matters, and tags before a short publisher context line.
 */
fun Article.feedBodyText(): String {
    if (isMetadataOnly()) {
        return buildFeedBodyText(
            headline = headline,
            summary = "",
            whyItMatters = whyItMatters,
            tags = tags,
            publisherName = publisher.name,
            categoryName = category.displayName,
        )
    }

    return buildFeedBodyText(
        headline = headline,
        summary = summary,
        whyItMatters = whyItMatters,
        tags = tags,
        publisherName = publisher.name,
        categoryName = category.displayName,
    )
}

fun buildFeedBodyText(
    headline: String,
    summary: String,
    whyItMatters: String?,
    tags: List<String>,
    publisherName: String,
    categoryName: String,
    wordLimit: Int = FEED_SUMMARY_WORD_LIMIT,
): String {
    val chunks = linkedSetOf<String>()

    fun addChunk(text: String?) {
        val cleaned = text?.sanitizeNewsText() ?: return
        if (cleaned.isBlank()) return
        val lower = cleaned.lowercase()
        if (chunks.any { existing ->
                val existingLower = existing.lowercase()
                existingLower == lower || existingLower in lower || lower in existingLower
            }
        ) {
            return
        }
        chunks.add(cleaned)
    }

    addChunk(summary)
    addChunk(whyItMatters)
    addChunk(headline)

    if (chunks.isEmpty()) {
        addChunk("This update is from $publisherName in $categoryName.")
    }

    if (countWords(chunks.joinToString(" ")) < wordLimit && tags.isNotEmpty()) {
        addChunk("Related topics: ${tags.take(5).joinToString(", ")}.")
    }

    val expansions = listOf(
        "This $categoryName briefing from $publisherName summarizes the key update above.",
        "The original report adds background, reactions, quotes, and the latest developments from $publisherName.",
        "Tap below to open the complete article at the source for full coverage and context.",
    )

    for (expansion in expansions) {
        if (countWords(chunks.joinToString(" ")) >= wordLimit) break
        addChunk(expansion)
    }

    return chunks.joinToString(" ").toSixtyWordSummary()
}

private fun countWords(text: String): Int =
    text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

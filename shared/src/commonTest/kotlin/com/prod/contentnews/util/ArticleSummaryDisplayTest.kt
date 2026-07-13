package com.prod.contentnews.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArticleSummaryDisplayTest {

    @Test
    fun buildFeedBodyTextPadsShortSummariesToSeventyWords() {
        val text = buildFeedBodyText(
            headline = "Here's how to block Meta from using your Instagram pictures for its AI",
            summary = "Meta has automatically opted all public accounts into its Muse Image AI.",
            whyItMatters = null,
            tags = listOf("Meta", "Instagram", "Privacy"),
            publisherName = "Engadget",
            categoryName = "Technology",
        )

        val wordCount = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        assertEquals(FEED_SUMMARY_WORD_LIMIT, wordCount)
    }

    @Test
    fun buildFeedBodyTextCapsLongSummariesAtSeventyWords() {
        val longSummary = List(90) { "word$it" }.joinToString(" ")
        val text = buildFeedBodyText(
            headline = "Headline",
            summary = longSummary,
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Publisher",
            categoryName = "Technology",
        )

        val wordCount = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        assertEquals(FEED_SUMMARY_WORD_LIMIT, wordCount)
        assertTrue(text.endsWith("…"))
    }
}

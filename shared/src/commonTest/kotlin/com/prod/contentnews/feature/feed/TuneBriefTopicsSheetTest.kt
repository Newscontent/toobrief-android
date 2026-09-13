package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TuneBriefTopicsSheetTest {
    @Test
    fun mapsKnownCategoryToInterestCards() {
        val article = sampleArticle(NewsCategory.ArtificialIntelligence)
        val options = tuneTopicOptionsFor(article)
        assertTrue(options.any { it.label == "AI & Technology" })
    }

    @Test
    fun fallsBackToCategoryDisplayName() {
        val article = sampleArticle(NewsCategory.Jobs)
        val options = tuneTopicOptionsFor(article)
        assertEquals(listOf("Jobs"), options.map { it.label })
    }

    private fun sampleArticle(category: NewsCategory) = Article(
        id = "a1",
        headline = "Sample",
        summary = "Summary",
        originalUrl = "https://example.com",
        publisher = Publisher(id = "p1", name = "Pub", homeUrl = "https://example.com"),
        publishedAtEpochMillis = 1L,
        category = category,
        readingTimeMinutes = 1,
    )
}

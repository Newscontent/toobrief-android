package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.feature.feed.filterArticlesByTopic
import com.prod.contentnews.feature.feed.feedQueryForTopic
import com.prod.contentnews.core.model.FeedHub
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExamCurrentAffairsPolicyTest {
    @Test
    fun educationAlwaysBelongs() {
        assertTrue(ExamCurrentAffairsPolicy.belongsInExamHub(sample(NewsCategory.Education, "Board results out")))
    }

    @Test
    fun sportsDistrictNewsDoesNotBelong() {
        assertFalse(
            ExamCurrentAffairsPolicy.belongsInExamHub(
                sample(NewsCategory.DistrictNews, "Inter Milan host Udinese at the San Siro"),
            ),
        )
    }

    @Test
    fun upscWorldNewsBelongsAsFill() {
        assertTrue(
            ExamCurrentAffairsPolicy.belongsInExamHub(
                sample(NewsCategory.WorldNews, "UPSC current affairs: G20 summit outcomes"),
            ),
        )
    }

    @Test
    fun examTopicQueryIsNarrow() {
        val query = feedQueryForTopic(FeedHub.ExamAndCurrentAffairs.displayName)
        assertEquals(
            setOf("Education", "GovernmentSchemes", "GovernmentPolicies"),
            query.categories.split(",").map { it.trim() }.toSet(),
        )
        assertEquals("image", query.contentType)
    }

    @Test
    fun examFilterDropsTrendingSports() {
        val articles = listOf(
            sample(NewsCategory.Education, "NEET PG counselling dates"),
            sample(NewsCategory.DistrictNews, "Inter Milan host Udinese"),
            sample(NewsCategory.WorldNews, "Houthi rebels gain ground"),
            sample(NewsCategory.GovernmentPolicies, "Cabinet clears new education policy"),
        )
        val filtered = filterArticlesByTopic(articles, FeedHub.ExamAndCurrentAffairs.displayName)
        assertEquals(
            setOf("NEET PG counselling dates", "Cabinet clears new education policy"),
            filtered.map { it.headline }.toSet(),
        )
    }

    private fun sample(category: NewsCategory, headline: String): Article = Article(
        id = headline.hashCode().toString(),
        headline = headline,
        summary = "Brief for testing exam hub filters with enough words to pass visual checks if needed.",
        originalUrl = "https://example.com/$headline",
        publisher = Publisher("toi", "TOI", "https://example.com"),
        publishedAtEpochMillis = 1_700_000_000_000,
        category = category,
        readingTimeMinutes = 1,
        imageUrl = "https://example.com/hero.jpg",
        region = NewsRegion.India,
        geoScope = GeoScope.National,
    )
}

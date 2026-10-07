package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.feed.MindFuelPolicy
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MindFuelAndVideoInventoryTest {
    private fun article(category: NewsCategory, headline: String, video: Boolean = false) = Article(
        id = headline, headline = headline, summary = "A complete factual news brief.",
        originalUrl = "https://example.com/news", publisher = Publisher("source", "Source", "https://example.com"),
        publishedAtEpochMillis = 1, category = category, readingTimeMinutes = 1,
        imageUrl = "https://example.com/photo.jpg", mediaType = if (video) "video" else "image",
    )

    @Test fun mindFuelRequiresKnowledgeSignalsForGeneralNews() {
        assertTrue(MindFuelPolicy.belongs(article(NewsCategory.Finance, "RBI announces monetary policy decision")))
        assertTrue(MindFuelPolicy.belongs(article(NewsCategory.Education, "New scholarship announced")))
        assertFalse(MindFuelPolicy.belongs(article(NewsCategory.DistrictNews, "Celebrity attends wedding")))
        assertFalse(MindFuelPolicy.belongs(article(NewsCategory.Entertainment, "Actor funds university")))
        assertFalse(MindFuelPolicy.belongs(article(NewsCategory.Education, "New scholarship announced", video = true)))
    }

    @Test fun hostedVideoWithoutSourceUrlIsStillAvailableInVideos() {
        val clip = article(NewsCategory.WorldNews, "A news clip", video = true)
            .copy(hostedVideoUrl = "https://api.toobrief.com/media/clip.mp4", videoDurationMs = 15_000)
        assertEquals(listOf(clip), filterArticlesByTopic(listOf(clip), FeedHub.VIDEOS_LABEL))
    }
}

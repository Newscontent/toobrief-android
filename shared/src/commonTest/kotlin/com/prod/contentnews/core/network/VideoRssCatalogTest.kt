package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoRssCatalogTest {
    @Test
    fun loadMixesMoreViralFeedsThanTech() {
        val feeds = VideoRssCatalog.feedsForLoad(nowEpochMillis = 0L)
        val viralCount = feeds.count { it.category !in TECH_VIDEO_CATEGORIES }
        val techCount = feeds.count { it.category in TECH_VIDEO_CATEGORIES }
        assertEquals(8, feeds.size)
        assertEquals(6, viralCount)
        assertEquals(2, techCount)
        assertTrue(feeds.all { it.isVideoFeed })
        assertTrue(feeds.all { "youtube.com/feeds/videos.xml" in it.rssUrl })
    }

    @Test
    fun interleavePutsTwoViralThenOneTech() {
        val clips = listOf(
            video("t1", NewsCategory.Technology),
            video("t2", NewsCategory.Technology),
            video("s1", NewsCategory.Sports),
            video("e1", NewsCategory.Entertainment),
            video("w1", NewsCategory.WorldNews),
        )
        assertEquals(
            listOf("s1", "e1", "t1", "w1", "t2"),
            interleaveViralAndTechVideos(clips).map { it.id },
        )
    }

    private fun video(id: String, category: NewsCategory) = Article(
        id = id,
        headline = id,
        summary = "Summary",
        originalUrl = "https://example.com/$id",
        publisher = Publisher(id = "p", name = "Pub", homeUrl = "https://example.com"),
        publishedAtEpochMillis = 1L,
        category = category,
        readingTimeMinutes = 1,
        imageUrl = "https://example.com/$id.jpg",
        mediaType = "video",
        videoUrl = "https://www.youtube.com/watch?v=$id",
    )
}

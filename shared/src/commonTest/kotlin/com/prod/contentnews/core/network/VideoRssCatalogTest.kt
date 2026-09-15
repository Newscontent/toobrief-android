package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoRssCatalogTest {
    @Test
    fun loadMixesNewsShortsFeeds() {
        val feeds = VideoRssCatalog.feedsForLoad(nowEpochMillis = 0L)
        assertEquals(10, feeds.size)
        assertTrue(feeds.all { it.isVideoFeed })
        assertTrue(feeds.any { "playlist_id=UUSH" in it.rssUrl })
        assertTrue(
            feeds.any {
                it.publisherName.contains("NDTV") ||
                    it.publisherName.contains("India Today") ||
                    it.publisherName.contains("WION")
            },
        )
        assertTrue(feeds.none { it.category == NewsCategory.Entertainment })
        assertTrue(feeds.none { it.publisherName.contains("MKBHD", ignoreCase = true) })
        val hindi = VideoRssCatalog.hindiFeedsForLoad(nowEpochMillis = 0L)
        assertEquals(10, hindi.size)
        assertTrue(hindi.any { it.publisherName.contains("Aaj Tak") || it.publisherName.contains("Zee") })
    }

    @Test
    fun interleaveKeepsEligiblePoolAndOrdersTech() {
        val clips = listOf(
            video("t1", NewsCategory.Technology, "Chip launch"),
            video("e1", NewsCategory.Entertainment, "Movie night"),
            video("n1", NewsCategory.DistrictNews, "Cabinet clears bill"),
            video("m1", NewsCategory.Sports, "Match highlights"),
        )
        // API path trusts server pool; RSS callers pre-filter with isNewsShortsEligible.
        val fromApi = interleaveViralAndTechVideos(clips).map { it.id }
        assertTrue(fromApi.containsAll(listOf("n1", "t1", "e1", "m1")))
        assertTrue(fromApi.indexOf("t1") > fromApi.indexOf("n1"))

        val rssPool = clips.filter { isNewsShortsEligible(it) }
        val fromRss = interleaveViralAndTechVideos(rssPool).map { it.id }
        assertTrue("e1" !in fromRss)
        assertTrue(fromRss.containsAll(listOf("n1", "t1")))
    }

    @Test
    fun newsShortsEligibilityRejectsMusicPublishers() {
        val clip = video("x", NewsCategory.Sports, "Stage performance").copy(
            publisher = Publisher(id = "ed", name = "Ed Sheeran", homeUrl = "https://youtube.com"),
        )
        assertFalse(isNewsShortsEligible(clip))
        assertTrue(
            isNewsShortsEligible(
                video("ok", NewsCategory.DistrictNews, "Top headlines at 5 PM"),
            ),
        )
    }

    private fun video(id: String, category: NewsCategory, headline: String = id) = Article(
        id = id,
        headline = headline,
        summary = "Summary",
        originalUrl = "https://example.com/$id",
        publisher = Publisher(id = "p", name = "Pub", homeUrl = "https://example.com"),
        publishedAtEpochMillis = 1L,
        category = category,
        readingTimeMinutes = 1,
        imageUrl = "https://example.com/$id.jpg",
        mediaType = "video",
        videoUrl = "https://www.youtube.com/shorts/$id",
    )
}

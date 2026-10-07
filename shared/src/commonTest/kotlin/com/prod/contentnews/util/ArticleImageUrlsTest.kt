package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArticleImageUrlsTest {
    private fun story() = Article(
        id = "story", headline = "Story", summary = "Summary",
        originalUrl = "https://publisher.example/story",
        publisher = Publisher("pub", "Publisher", "https://publisher.example"),
        publishedAtEpochMillis = 1, category = NewsCategory.Technology,
        readingTimeMinutes = 1,
        imageUrl = "https://cdn.toobrief.com/heroes/story.webp",
        posterUrl = "https://publisher.example/story.jpg",
    )

    @Test
    fun cdnFailureRetainsProxyAndOriginalPhoto() {
        val candidates = story().heroImageCandidates("https://api.toobrief.com")
        assertEquals("https://cdn.toobrief.com/heroes/story.webp", candidates.first())
        assertTrue(candidates.any { "/v1/articles/story/image" in it })
        assertTrue("https://publisher.example/story.jpg" in candidates)
        assertEquals(candidates.distinct(), candidates)
    }

    @Test
    fun recoveryNeverBorrowsAnotherStoryPhoto() {
        val article = story()
        assertEquals(article.heroImageCandidates("https://api.toobrief.com"),
            article.heroImageCandidatesWithRelated("https://api.toobrief.com",
                mapOf(NewsCategory.Technology to listOf("https://publisher.example/unrelated.jpg"))))
    }
}

package com.prod.contentnews.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SharePostcardFeedPagesTest {
    private fun article(id: String) = Article(
        id = id,
        headline = "Headline $id",
        summary = "Summary",
        originalUrl = "https://example.com/$id",
        publisher = Publisher(
            id = "p",
            name = "Pub",
            homeUrl = "https://example.com",
        ),
        publishedAtEpochMillis = 1L,
        category = NewsCategory.Technology,
        readingTimeMinutes = 1,
    )

    @Test
    fun insertsPostcardEveryNStories() {
        val postcard = SharePostcard(
            id = "pc1",
            title = "Share",
            imageUrl = "https://example.com/pc.webp",
            shareText = "Try TooBrief",
            insertEveryN = 3,
            shareUrl = "https://toobrief.com/?utm_content=pc1",
        )
        val pages = buildFeedPages((1..7).map { article("a$it") }, postcard)
        val kinds = pages.map {
            when (it) {
                is FeedPage.Story -> "S"
                is FeedPage.Postcard -> "P"
            }
        }
        assertEquals(listOf("S", "S", "S", "P", "S", "S", "S", "P", "S"), kinds)
    }

    @Test
    fun noPostcardWhenNull() {
        val pages = buildFeedPages(listOf(article("a1"), article("a2")), null)
        assertEquals(2, pages.size)
        assertTrue(pages.all { it is FeedPage.Story })
    }
}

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
                is FeedPage.CaughtUp -> "C"
            }
        }
        assertEquals(listOf("S", "S", "S", "P", "S", "S", "S", "P", "S"), kinds)
    }

    @Test
    fun caughtUpInsertsBetweenUnreadAndContinue() {
        val pages = buildFeedPages(
            listOf(article("a1"), article("a2"), article("a3")),
            postcard = null,
            caughtUpBeforeIndex = 2,
        )
        val kinds = pages.map {
            when (it) {
                is FeedPage.Story -> "S"
                is FeedPage.Postcard -> "P"
                is FeedPage.CaughtUp -> "C"
            }
        }
        assertEquals(listOf("S", "S", "C", "S"), kinds)
    }

    @Test
    fun unfoldSkipsFirstTwoSlotsAndCapsDensity() {
        val postcard = SharePostcard(
            id = "pc-u",
            title = "Unfold",
            imageUrl = "https://example.com/u.webp",
            shareText = "",
            insertEveryN = 2,
            shareUrl = "https://toobrief.com/",
            postcardType = "unfold",
            slides = listOf(
                UnfoldSlide("One", "Body one"),
                UnfoldSlide("Two", "Body two"),
            ),
        )
        val pages = buildFeedPages((1..10).map { article("a$it") }, postcard)
        val postcardCount = pages.count { it is FeedPage.Postcard }
        assertTrue(postcardCount <= 1) // max 1 per 20 pages for unfold
        val firstPostcardAt = pages.indexOfFirst { it is FeedPage.Postcard }
        assertTrue(firstPostcardAt >= 3)
    }

    @Test
    fun noPostcardWhenNull() {
        val pages = buildFeedPages(listOf(article("a1"), article("a2")), null)
        assertEquals(2, pages.size)
        assertTrue(pages.all { it is FeedPage.Story })
    }
    @Test fun repeatedPostcardsHaveUniquePagerKeysStableWhenMoreStoriesArrive() {
        val postcard = SharePostcard(id = "share", title = "Share", imageUrl = "https://example.com/image",
            shareText = "Share", insertEveryN = 3, shareUrl = "https://toobrief.com")
        val first = buildFeedPages((1..80).map { article("a$it") }, postcard)
        assertEquals(first.size, first.map { it.stableKey() }.toSet().size)
        val extended = buildFeedPages((1..90).map { article("a$it") }, postcard)
        assertEquals(first.map { it.stableKey() }, extended.take(first.size).map { it.stableKey() })
    }
}

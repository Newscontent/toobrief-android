package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormattingTest {

    @Test
    fun whatsAppShareCaptionIsHeadlineAndShortAppLink() {
        val article = Article(
            id = "story-1",
            headline = "Unique Headline XYZ",
            summary = "This unique summary body must not appear in the WhatsApp caption text.",
            originalUrl = "https://example.com/story-1",
            publisher = Publisher(id = "p", name = "Pub", homeUrl = "https://example.com"),
            publishedAtEpochMillis = 1L,
            category = NewsCategory.Technology,
            readingTimeMinutes = 1,
        )
        val caption = buildWhatsAppShareText(article, referrerUserId = "user-42")
        assertTrue(caption.contains("TooBrief"))
        assertTrue(caption.contains("Unique Headline XYZ"))
        assertTrue(caption.contains("https://toobrief.com/get"))
        assertTrue(caption.contains("ref=user-42"))
        assertFalse(caption.contains(article.originalUrl))
        assertFalse(caption.contains(article.summary))
        assertFalse(caption.contains("/a/story-1"))
    }

    @Test
    fun articleShareUrlIncludesUtmWithoutReferrer() {
        val url = buildArticleShareUrl("abc")
        assertTrue(url.startsWith("https://toobrief.com/a/abc?"))
        assertTrue(url.contains("utm_campaign=story"))
        assertFalse(url.contains("ref="))
    }

    @Test
    fun appShareUrlIsShortGetLink() {
        val url = buildAppShareUrl("user-7")
        assertTrue(url.startsWith("https://toobrief.com/get?"))
        assertTrue(url.contains("utm_campaign=get_app"))
        assertTrue(url.contains("ref=user-7"))
    }

    @Test
    fun publisherCopyrightLineNamesTheSource() {
        assertEquals(
            "© ABP Live. All rights remain with the publisher.",
            publisherCopyrightLine("ABP Live"),
        )
    }

    @Test
    fun undatedRssShowsRecentlyNotFewMinutesAgo() {
        val article = Article(
            id = "lwai",
            headline = "LWiAI",
            summary = "Note",
            originalUrl = "https://lastweekin.ai/x",
            publisher = Publisher(id = "lwai", name = "Last Week in AI", homeUrl = "https://lastweekin.ai"),
            publishedAtEpochMillis = 1L,
            category = NewsCategory.Technology,
            readingTimeMinutes = 1,
            tags = listOf(com.prod.contentnews.core.network.RSS_UNDATED_TAG),
        )
        assertEquals("Recently", article.relativePublishedTime())
    }

    @Test
    fun decodeHtmlEntitiesConvertsNumericQuotesAndApostrophes() {
        val raw =
            "It&#8217;s a &#8220;Task&#8221; and &#8220;Mare of Easttown&#8221; crossover."
        assertEquals(
            "It's a \"Task\" and \"Mare of Easttown\" crossover.",
            raw.sanitizeNewsText(),
        )
    }

    @Test
    fun relativeTimeUsesInshortsStylePhrases() {
        val now = 1_700_000_000_000L
        assertEquals("few hours ago", formatRelativeTime(now - 3 * 60 * 60 * 1000L, now))
        assertEquals("an hour ago", formatRelativeTime(now - 70 * 60 * 1000L, now))
        assertEquals("a day ago", formatRelativeTime(now - 30 * 60 * 60 * 1000L, now))
    }
}

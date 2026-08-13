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
    fun whatsAppShareCaptionIsCtaAndLinkOnly() {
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
        assertTrue(caption.contains("EyeNewz"))
        assertTrue(caption.contains("https://eyenewz.com/a/story-1"))
        assertTrue(caption.contains("ref=user-42"))
        assertFalse(caption.contains(article.summary))
        assertFalse(caption.contains(article.headline))
        assertFalse(caption.contains(article.originalUrl))
    }

    @Test
    fun articleShareUrlIncludesUtmWithoutReferrer() {
        val url = buildArticleShareUrl("abc")
        assertTrue(url.startsWith("https://eyenewz.com/a/abc?"))
        assertTrue(url.contains("utm_campaign=story"))
        assertFalse(url.contains("ref="))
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
    fun sanitizeNewsTextStripsTagsAndCollapsesWhitespace() {
        assertEquals(
            "Hello world",
            "<p>Hello&nbsp;world</p>".sanitizeNewsText(),
        )
    }
}

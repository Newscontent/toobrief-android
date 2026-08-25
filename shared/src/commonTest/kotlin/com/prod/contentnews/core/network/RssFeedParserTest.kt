package com.prod.contentnews.core.network

import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RssFeedParserTest {
    @Test
    fun parsesCdataTitleLinkAndImage() {
        val xml = """
            <rss><channel>
              <item>
                <title><![CDATA[केंद्र सरकार ने योजना जारी की]]></title>
                <link>https://pib.gov.in/PressReleasePage.aspx?PRID=1</link>
                <description><![CDATA[<p>मंत्रालय ने लाभार्थियों की सूची जारी की।</p><img src="https://static.pib.gov.in/photo.jpg" />]]></description>
                <enclosure url="https://static.pib.gov.in/cover.jpg" type="image/jpeg" />
              </item>
            </channel></rss>
        """.trimIndent()

        val items = parseRssItems(xml)
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals("केंद्र सरकार ने योजना जारी की", item.title)
        assertEquals("https://pib.gov.in/PressReleasePage.aspx?PRID=1", item.link)
        assertTrue(item.description.contains("लाभार्थियों"))
        assertEquals("https://static.pib.gov.in/cover.jpg", item.imageUrl)
    }

    @Test
    fun parsesYoutubeAtomThumbnailAndWatchLink() {
        val xml = """
            <feed>
              <entry>
                <title>Viral clip</title>
                <yt:videoId>abcdef12345</yt:videoId>
                <link rel="alternate" href="https://www.youtube.com/watch?v=abcdef12345"/>
                <media:thumbnail url="https://i.ytimg.com/vi/abcdef12345/hqdefault.jpg"/>
              </entry>
            </feed>
        """.trimIndent()
        val item = parseRssItems(xml).first()
        assertEquals("Viral clip", item.title)
        assertEquals("https://www.youtube.com/watch?v=abcdef12345", item.link)
        assertEquals("https://i.ytimg.com/vi/abcdef12345/hqdefault.jpg", item.imageUrl)
    }

    @Test
    fun parsesMediaThumbnailWhenEnclosureIsMissing() {
        val xml = """
            <rss><channel>
              <item>
                <title><![CDATA[दिल्ली में बारिश]]></title>
                <link>https://www.abplive.com/news/1</link>
                <media:thumbnail url="https://feeds.abplive.com/onecms/images/story.jpg" width="220"/>
              </item>
            </channel></rss>
        """.trimIndent()
        val item = parseRssItems(xml).first()
        assertEquals("https://feeds.abplive.com/onecms/images/story.jpg", item.imageUrl)
    }

    @Test
    fun parsesTeluguAndMalayalamTitles() {
        val xml = """
            <rss><channel>
              <item>
                <title><![CDATA[హైదరాబాద్‌లో వర్షం]]></title>
                <link>https://www.tv9telugu.com/telangana/1</link>
                <media:thumbnail url="https://www.tv9telugu.com/image.jpg"/>
              </item>
              <item>
                <title><![CDATA[കൊച്ചിയിൽ മഴ]]></title>
                <link>https://www.mathrubhumi.com/ernakulam/1</link>
                <media:thumbnail url="https://img.mathrubhumi.com/cover.jpg"/>
              </item>
            </channel></rss>
        """.trimIndent()
        val items = parseRssItems(xml)
        assertEquals(2, items.size)
        assertEquals("హైదరాబాద్‌లో వర్షం", items[0].title)
        assertEquals("കൊച്ചിയിൽ മഴ", items[1].title)
    }

    @Test
    fun expandsShortDescriptionFromContentEncodedButCapsWordLimit() {
        // Sentence ends near the 70-word target so soft-stretch can snap cleanly.
        val fuller = buildString {
            repeat(55) { append("body${it + 1} ") }
            append("and this closes the teaser cleanly.")
            repeat(40) { append(" extra${it + 1}") }
        }
        val xml = """
            <rss><channel>
              <item>
                <title>Short headline</title>
                <link>https://ddnews.gov.in/story/1</link>
                <description><![CDATA[Official teaser only.]]></description>
                <content:encoded><![CDATA[<p>$fuller</p>]]></content:encoded>
              </item>
            </channel></rss>
        """.trimIndent()
        val item = parseRssItems(xml).first()
        assertTrue(item.description.contains("body1"))
        assertFalse(item.description.contains("Official teaser only"))
        val count = countRssWords(item.description)
        assertTrue(count <= RSS_TEASER_WORD_LIMIT + 30)
        assertTrue(count >= RSS_TEASER_EXPAND_BELOW_WORDS)
        assertFalse(item.description.contains("extra1"))
    }

    @Test
    fun keepsSolidDescriptionAndIgnoresLongerContentEncoded() {
        val solid = (1..50).joinToString(" ") { "teaser$it" } + "."
        val fuller = (1..90).joinToString(" ") { "body$it" } + "."
        val xml = """
            <rss><channel>
              <item>
                <title>Solid teaser</title>
                <link>https://example.com/story</link>
                <description><![CDATA[$solid]]></description>
                <content:encoded><![CDATA[<p>$fuller</p>]]></content:encoded>
              </item>
            </channel></rss>
        """.trimIndent()
        val item = parseRssItems(xml).first()
        assertTrue(item.description.contains("teaser1"))
        assertFalse(item.description.contains("body1"))
    }

    @Test
    fun usesContentEncodedWhenDescriptionIsMissing() {
        val fuller = (1..60).joinToString(" ") { "only$it" } + "."
        val xml = """
            <rss><channel>
              <item>
                <title>Headline only</title>
                <link>https://example.com/story</link>
                <content:encoded><![CDATA[<p>$fuller</p>]]></content:encoded>
              </item>
            </channel></rss>
        """.trimIndent()
        val item = parseRssItems(xml).first()
        assertTrue(item.description.contains("only1"))
        assertTrue(countRssWords(item.description) <= RSS_TEASER_WORD_LIMIT)
    }

    @Test
    fun pickRssTeaserTextPrefersFullerWhenDescriptionIsThin() {
        val thin = "The Unibook is a weird entry-level laptop for people with patience."
        val fuller = List(55) { "detail$it" }.joinToString(" ") + "."
        val picked = pickRssTeaserText(thin, fuller)
        assertTrue(picked.contains("detail0"))
        assertFalse(picked.contains("Unibook"))
        assertTrue(countRssWords(picked) <= RSS_TEASER_WORD_LIMIT)
    }

    @Test
    fun truncatesLongDescriptionToTeaserWordLimit() {
        val words = (1..(RSS_TEASER_WORD_LIMIT + 30)).joinToString(" ") { "word$it" }
        val xml = """
            <rss><channel>
              <item>
                <title>Long</title>
                <link>https://example.com/long</link>
                <description>$words</description>
              </item>
            </channel></rss>
        """.trimIndent()
        val item = parseRssItems(xml).first()
        val count = item.description.split(Regex("\\s+")).count { it.isNotEmpty() }
        assertTrue(count <= RSS_TEASER_WORD_LIMIT)
        assertTrue(item.description.endsWith("…") || item.description.last() in setOf('.', '!', '?'))
    }

    @Test
    fun parsesRssPubDateRfc822() {
        val xml = """
            <rss><channel>
              <item>
                <title>Dated story</title>
                <link>https://example.com/dated</link>
                <description>A short but useful teaser about the dated story for the feed.</description>
                <pubDate>Tue, 25 Aug 2026 10:15:30 GMT</pubDate>
                <enclosure url="https://example.com/cover.jpg" type="image/jpeg" />
              </item>
            </channel></rss>
        """.trimIndent()
        val item = parseRssItems(xml).first()
        assertTrue(item.publishedAtEpochMillis != null && item.publishedAtEpochMillis!! > 0L)
        assertEquals(
            parseRssDate("Tue, 25 Aug 2026 10:15:30 GMT"),
            item.publishedAtEpochMillis,
        )
    }

    @Test
    fun parsesAtomPublishedIso() {
        assertEquals(
            Instant.parse("2026-08-25T10:15:30Z").toEpochMilliseconds(),
            parseRssDate("2026-08-25T10:15:30Z"),
        )
        assertEquals(null, parseRssDate(null))
        assertEquals(null, parseRssDate(""))
    }
}

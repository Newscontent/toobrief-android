package com.prod.contentnews.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArticleSummaryDisplayTest {

    @Test
    fun blinkBriefPreservesFinalSentenceWithoutOldMetadata() {
        val summary = List(68) { "fact$it" }.joinToString(" ") + " Final decision remains unchanged."
        val article = com.prod.contentnews.core.model.Article(
            id = "blink-card",
            headline = "Council approves additional vehicles for suburban railway connections",
            summary = summary,
            originalUrl = "https://example.com/story",
            publisher = com.prod.contentnews.core.model.Publisher("pub", "Publisher", "https://example.com"),
            publishedAtEpochMillis = 1L,
            category = com.prod.contentnews.core.model.NewsCategory.DistrictNews,
            readingTimeMinutes = 1,
            summaryOrigin = "blink70",
            lede = "Old publisher excerpt that must not replace the validated brief.",
            whyItMatters = "Old speculative benefit.",
            tags = listOf("old metadata"),
        )
        assertEquals(summary, article.feedBodyText())
        val cpuArticle = article.copy(summaryOrigin = "cpu_qwen")
        assertEquals(summary, cpuArticle.feedBodyText())
        assertTrue(cpuArticle.isClearTake)
        // The postcard retains long briefs of every origin, without stale metadata.
        assertEquals(summary, article.copy(summaryOrigin = "bart").postcardBriefText())
        assertEquals(summary, article.postcardBriefText())

        val extractive = article.copy(
            summaryOrigin = "extractive",
            summary = "Andhra Pradesh tourism is set for a boost as eight Centre-funded projects worth four hundred crore near completion after field reviews by the tourism minister with department officials this week ensuring early delivery, while officials track construction milestones and publish regular updates on outstanding work.",
            lede = "Andhra Pradesh tourism is set for a boost.",
        )
        assertEquals(extractive.summary, extractive.feedBodyText())
        assertTrue(extractive.hasFeedReadyBrief())
        assertEquals(42, MIN_FEED_BRIEF_WORDS)
    }

    @Test
    fun shortApiBriefIsNotFeedReady() {
        val article = com.prod.contentnews.core.model.Article(
            id = "short-brief",
            headline = "Russian Drone Hits Ukraine's Intelligence Service Headquarters In Kyiv",
            summary = "Russia has escalated its daytime strikes on Ukraine in recent weeks. Russian Drone Hits Ukraine's Intelligence Service Headquarters In Kyiv.",
            originalUrl = "https://example.com/short-brief",
            publisher = com.prod.contentnews.core.model.Publisher("ndtv", "NDTV", "https://www.ndtv.com"),
            publishedAtEpochMillis = 1L,
            category = com.prod.contentnews.core.model.NewsCategory.DistrictNews,
            readingTimeMinutes = 1,
        )

        assertFalse(article.hasFeedReadyBrief())
    }

    @Test
    fun fullerApiBriefIsFeedReady() {
        val article = com.prod.contentnews.core.model.Article(
            id = "fuller-brief",
            headline = "City officials expand flood response after heavy rainfall",
            summary = "City officials expanded emergency response teams after heavy rainfall flooded several low-lying neighbourhoods and disrupted traffic through the morning. Local authorities said pumps, medical teams, and temporary shelters were deployed near the worst-hit areas while residents were asked to avoid waterlogged routes and follow verified updates from district control rooms.",
            originalUrl = "https://example.com/fuller-brief",
            publisher = com.prod.contentnews.core.model.Publisher("local", "Local News", "https://example.com"),
            publishedAtEpochMillis = 1L,
            category = com.prod.contentnews.core.model.NewsCategory.DistrictNews,
            readingTimeMinutes = 1,
        )

        assertTrue(article.hasFeedReadyBrief())
    }

    @Test
    fun buildFeedBodyTextDoesNotPadShortSummaries() {
        val summary = "Meta has automatically opted all public accounts into its Muse Image AI."
        val text = buildFeedBodyText(
            headline = "Here's how to block Meta from using your Instagram pictures for its AI",
            summary = summary,
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Engadget",
            categoryName = "Technology",
        )

        val wordCount = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        assertTrue(wordCount < FEED_SUMMARY_WORD_LIMIT)
        assertFalse(text.contains("More context is in the original report", ignoreCase = true))
        assertEquals(summary, text)
    }

    @Test
    fun feedBodyTextPrefersLongerSummaryOverShortLede() {
        val article = com.prod.contentnews.core.model.Article(
            id = "1",
            headline = "Maharashtra police dogs to spend retirement with their handlers",
            summary = "Retired police dogs in Maharashtra will now be allowed to stay with the security force for life rather than being sent to adoptive homes, following a directive from the state home department that covers kennel care and handler bonding.",
            originalUrl = "https://example.com/1",
            publisher = com.prod.contentnews.core.model.Publisher("rediff", "rediff.com", "https://rediff.com"),
            publishedAtEpochMillis = 1L,
            category = com.prod.contentnews.core.model.NewsCategory.DistrictNews,
            readingTimeMinutes = 1,
            lede = "Police dogs can retire with handlers.",
            summaryOrigin = "bart",
        )
        val text = article.feedBodyText()
        assertTrue(text.length > 80)
        assertTrue(text.contains("adoptive homes", ignoreCase = true))
        assertFalse(text.equals("Brief updating…", ignoreCase = true))
    }

    @Test
    fun pickBestBriefDoesNotDuplicateOverlappingTruncatedTeaser() {
        val truncated =
            "Aishwarya Lekshmi has carved a space for herself as one of the most recognised names in Malayalam c…"
        val fuller =
            "Aishwarya Lekshmi has carved a space for herself as one of the most recognised names in Malayalam cinema. The actress chose films over medicine and is now among the most bankable stars in the industry."
        val picked = pickBestBrief(truncated, fuller)
        assertEquals(fuller, picked)
        assertFalse(picked.contains("Malayalam c… Malayalam", ignoreCase = true))
        val count = picked.lowercase().split("aishwarya lekshmi").size - 1
        assertEquals(1, count)
    }

    @Test
    fun buildFeedBodyTextCapsLongSummariesAtWordLimit() {
        val longSummary = List(120) { "word$it" }.joinToString(" ")
        val text = buildFeedBodyText(
            headline = "Headline",
            summary = longSummary,
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Publisher",
            categoryName = "Technology",
        )

        val wordCount = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        assertEquals(65, FEED_SUMMARY_WORD_LIMIT)
        assertEquals(65, wordCount)
        assertTrue(text.last() in setOf('.', '!', '?'))
        assertFalse(text.endsWith("…"))
    }

    @Test
    fun buildFeedBodyTextSnapsToSentenceNearWordLimit() {
        val sentences = buildString {
            repeat(8) { i ->
                append("This is complete sentence number ${i + 1} with enough words to fill the brief. ")
            }
            append("This trailing clause has no period and would otherwise leave a mid-sentence cut")
        }
        val text = buildFeedBodyText(
            headline = "Headline",
            summary = sentences,
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Publisher",
            categoryName = "Technology",
        )
        assertTrue(text.last() in setOf('.', '!', '?'))
        assertFalse(text.endsWith("cut") || text.endsWith("cut…"))
        assertTrue(
            text.split(Regex("\\s+")).count { it.isNotEmpty() } <=
                FEED_SUMMARY_WORD_LIMIT,
        )
    }

    @Test
    fun toFeedHeadlineDisplayKeepsFullShortTitles() {
        val title = "India-Japan business mission to focus on semiconductors and electronics"
        assertEquals(title, title.toFeedHeadlineDisplay())
    }

    @Test
    fun toFeedHeadlineDisplayKeepsFullLongTitlesByDefault() {
        val title = List(40) { "headline$it" }.joinToString(" ")
        assertEquals(title, title.toFeedHeadlineDisplay())
        assertFalse(title.toFeedHeadlineDisplay().endsWith("…"))
    }

    @Test
    fun shortSummaryWithoutPunctuationEndsWithFullStop() {
        val text = buildFeedBodyText(
            headline = "Headline",
            summary = "Officials announced the updated policy after completing their review",
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Publisher",
            categoryName = "India",
        )

        assertEquals(
            "Officials announced the updated policy after completing their review.",
            text,
        )
    }

    @Test
    fun longSummaryWithoutSentenceBoundaryStopsAtWordLimitAndFullStop() {
        val summary = List(150) { "word$it" }.joinToString(" ")
        val text = buildFeedBodyText(
            headline = "Headline",
            summary = summary,
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Publisher",
            categoryName = "India",
        )

        assertEquals(FEED_SUMMARY_WORD_LIMIT, text.split(Regex("\\s+")).size)
        assertTrue(text.endsWith("word64."))
        assertFalse(text.endsWith("…"))
    }

    @Test
    fun emptySummaryReturnsBriefUpdatingInsteadOfCategoryFiller() {
        val text = buildFeedBodyText(
            headline = "",
            summary = "",
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Publisher",
            categoryName = "Technology",
        )
        assertEquals(BRIEF_UPDATING_COPY, text)
    }

    @Test
    fun trimDoesNotCutAtEarlySentence() {
        val longSummary = buildString {
            append("First short sentence. ")
            append(
                "Then a much longer second sentence that continues with more detail about the story so the brief stays useful for readers who want context before opening the full publisher page online today.",
            )
        }
        val text = buildFeedBodyText(
            headline = "Headline",
            summary = longSummary,
            whyItMatters = null,
            tags = emptyList(),
            publisherName = "Publisher",
            categoryName = "Technology",
        )
        assertTrue(text.contains("much longer second sentence", ignoreCase = true))
        assertTrue(text.split(Regex("\\s+")).count { it.isNotEmpty() } > 20)
    }

    @Test
    fun dedupeRepeatedBriefRemovesRestartedCopy() {
        val duplicated =
            "Veteran Indian leg-spinner Karn Sharma announced his retirement from all formats. " +
                "He made the call during the UPT20 League 2026. The spinner won four IPL titles. " +
                "Veteran Indian leg-spinner Karn Sharma announced his retirement from all formats. " +
                "He made the call during the UPT20 League 2026 while playing for his team."
        val once = dedupeRepeatedBrief(duplicated)
        assertFalse(once.contains("UPT20 League 2026 while"))
        assertTrue(once.startsWith("Veteran Indian leg-spinner"))
    }

    @Test
    fun feedAttributionLineMatchesInshortsOrder() {
        val article = com.prod.contentnews.core.model.Article(
            id = "1",
            headline = "Test",
            summary = "A full summary with enough words to not look weak for the card body display path.",
            originalUrl = "https://example.com/1",
            publisher = com.prod.contentnews.core.model.Publisher("livemint", "Livemint", "https://livemint.com"),
            publishedAtEpochMillis = 1_700_000_000_000L,
            category = com.prod.contentnews.core.model.NewsCategory.Technology,
            readingTimeMinutes = 1,
            summaryOrigin = "bart",
        )
        val line = article.feedAttributionLine()
        assertTrue(line.contains(" | "))
        assertTrue(line.contains("Technology"))
        assertTrue(line.endsWith("Livemint"))
        assertTrue(line.indexOf("Technology") < line.indexOf("Livemint"))
    }

    @Test
    fun feedBodyKeepsNearSixtyWordBriefWhenHeadlineEchoWouldGutIt() {
        val headline = "Farakka rail restoration nears completion; North Bengal train services may"
        val summary =
            "Farakka rail restoration nears completion; North Bengal train services may resume soon. " +
                "Trial runs on the restored tracks have already started, and as part of the trial runs, " +
                "a goods carriage passed through the down line in Farakka. Many of the North Bengal-bound " +
                "trains have been suspended since Thursday and were still suspended on Saturday. " +
                "The cancellations have affected many travel plans for tourists."
        val article = com.prod.contentnews.core.model.Article(
            id = "farakka",
            headline = headline,
            summary = summary,
            originalUrl = "https://example.com/farakka",
            publisher = com.prod.contentnews.core.model.Publisher(
                "hindu",
                "The Hindu National",
                "https://www.thehindu.com",
            ),
            publishedAtEpochMillis = 1L,
            category = com.prod.contentnews.core.model.NewsCategory.DistrictNews,
            readingTimeMinutes = 1,
            summaryOrigin = "publisher",
        )
        val text = article.feedBodyText()
        val words = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        assertTrue(words >= MIN_FEED_BRIEF_WORDS, "expected >= $MIN_FEED_BRIEF_WORDS words, got $words: $text")
        assertTrue(words <= FEED_SUMMARY_WORD_LIMIT)
        assertTrue(text.contains("Trial runs", ignoreCase = true))
        assertTrue(text.contains("tourists", ignoreCase = true))
    }
}

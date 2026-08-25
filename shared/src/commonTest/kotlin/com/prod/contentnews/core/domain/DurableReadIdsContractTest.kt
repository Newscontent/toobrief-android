package com.prod.contentnews.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract for durable read IDs: feed cache wipes must not resurrect watched stories.
 * Android persists these in Room `read_article_ids`; iOS in a separate JSON file.
 */
class DurableReadIdsContractTest {
    @Test
    fun unseenFilterSkipsDurableReadsAfterFeedWipe() {
        val durableReadIds = linkedSetOf("rss-lwai-abc")
        // Simulate replaceFeedFromRemote wiping article rows (isRead lost on rows).
        val cachedArticles = emptyList<String>()
        assertTrue(cachedArticles.none { it == "rss-lwai-abc" })

        val remotePage = listOf("rss-lwai-abc", "india-budget-1", "pune-local-2")
        val unseen = remotePage.filter { id -> id !in durableReadIds }
        assertEquals(listOf("india-budget-1", "pune-local-2"), unseen)
        assertFalse("rss-lwai-abc" in unseen)
    }

    @Test
    fun reapplyMarksFeedRowsReadWhenStillInRemotePage() {
        val durableReadIds = setOf("a", "b")
        val remoteIds = listOf("a", "c")
        val toMark = remoteIds.filter { it in durableReadIds }
        assertEquals(listOf("a"), toMark)
    }
}

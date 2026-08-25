package com.prod.contentnews.core.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RssPublishedAtTest {
    @Test
    fun datedRssKeepsPublisherTimestamp() {
        val (publishedAt, reliable) = resolveRssPublishedAt(1_700_000_000_000L)
        assertTrue(reliable)
        assertEquals(1_700_000_000_000L, publishedAt)
    }

    @Test
    fun undatedRssUsesStableSentinelNotClockNow() {
        val (publishedAt, reliable) = resolveRssPublishedAt(null)
        assertFalse(reliable)
        assertEquals(RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS, publishedAt)
        val (zero, alsoUnreliable) = resolveRssPublishedAt(0L)
        assertFalse(alsoUnreliable)
        assertEquals(RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS, zero)
    }
}

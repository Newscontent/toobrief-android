package com.prod.contentnews.feature.feed

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedVisitPolicyTest {
    @Test fun coldOpenAndDuplicateStartDoNotTriggerAnExtraRefresh() {
        val policy = FeedVisitPolicy()
        assertFalse(policy.foreground(100))
        policy.background(100)
        assertTrue(policy.foreground(30_100))
        assertFalse(policy.foreground(30_101))
    }
    @Test fun explicitlyDeferredInterruptionsKeepReadingPosition() {
        val policy = FeedVisitPolicy(minimumAwayMs = 30_000L)
        policy.background(100)
        assertFalse(policy.foreground(5_100))
        policy.background(10_000)
        assertTrue(policy.foreground(40_000))
    }
    @Test fun aShortGenuineReturnStartsUnread() {
        val policy = FeedVisitPolicy()
        policy.background(100)
        assertTrue(policy.foreground(110))
    }
    @Test fun duplicateBackgroundAndClockRollbackAreSafe() {
        val policy = FeedVisitPolicy()
        policy.background(100)
        policy.background(20_000)
        assertTrue(policy.foreground(30_100))
        policy.background(40_000)
        assertFalse(policy.foreground(39_000))
    }
}

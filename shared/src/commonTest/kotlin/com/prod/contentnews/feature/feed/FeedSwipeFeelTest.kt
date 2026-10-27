package com.prod.contentnews.feature.feed

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeedSwipeFeelTest {

    @Test
    fun pagerPageOffset_matchesCurrentMinusPagePlusFraction() {
        assertEquals(0f, pagerPageOffset(currentPage = 2, currentPageOffsetFraction = 0f, page = 2))
        assertEquals(0.3f, pagerPageOffset(currentPage = 0, currentPageOffsetFraction = 0.3f, page = 0))
        assertEquals(-0.7f, pagerPageOffset(currentPage = 0, currentPageOffsetFraction = 0.3f, page = 1))
        assertEquals(0.7f, pagerPageOffset(currentPage = 1, currentPageOffsetFraction = -0.3f, page = 0))
    }

    @Test
    fun reelSnapProgress_isAbsoluteOffsetClamped() {
        assertEquals(0f, reelSnapProgress(0f))
        assertEquals(0.4f, reelSnapProgress(0.4f))
        assertEquals(0.4f, reelSnapProgress(-0.4f))
        assertEquals(1f, reelSnapProgress(1.5f))
        assertEquals(1f, reelSnapProgress(-2f))
    }

    @Test
    fun reelSnapValues_atRest_isIdentity() {
        val values = reelSnapValues(0f)
        assertEquals(0f, values.progress)
        assertEquals(1f, values.scale)
        assertEquals(1f, values.alpha)
    }

    @Test
    fun reelSnapValues_atFullOffset_hitsMinScaleAndAlpha() {
        val forward = reelSnapValues(1f)
        assertEquals(1f, forward.progress)
        assertEquals(ReelSnapMinScale, forward.scale, 0.0001f)
        assertEquals(ReelSnapMinAlpha, forward.alpha, 0.0001f)

        val back = reelSnapValues(-1f)
        assertEquals(1f, back.progress)
        assertEquals(ReelSnapMinScale, back.scale, 0.0001f)
        assertEquals(ReelSnapMinAlpha, back.alpha, 0.0001f)
    }

    @Test
    fun reelSnapValues_midSwipe_easesWithSquarePunch() {
        val values = reelSnapValues(0.5f)
        // progress 0.5 → punch t² = 0.25
        assertEquals(0.5f, values.progress)
        val expectedScale = 1f - (1f - ReelSnapMinScale) * 0.25f
        val expectedAlpha = 1f - (1f - ReelSnapMinAlpha) * 0.25f
        assertEquals(expectedScale, values.scale, 0.0001f)
        assertEquals(expectedAlpha, values.alpha, 0.0001f)
        assertTrue(values.scale in ReelSnapMinScale..1f)
        assertTrue(values.alpha in ReelSnapMinAlpha..1f)
    }

    @Test
    fun reelSnapValues_forwardAndBack_areSymmetric() {
        val forward = reelSnapValues(0.4f)
        val back = reelSnapValues(-0.4f)
        assertEquals(forward.progress, back.progress)
        assertEquals(forward.scale, back.scale)
        assertEquals(forward.alpha, back.alpha)
    }

    @Test
    fun snapPositionalThreshold_isBelowDefaultHalf() {
        assertTrue(FeedSwipeSnapPositionalThreshold < 0.5f)
        assertTrue(FeedSwipeSnapPositionalThreshold > 0f)
        // Easy commits without mid-card hang/dither.
        assertTrue(FeedSwipeSnapPositionalThreshold in 0.01f..0.05f)
    }

    @Test
    fun snapSettle_isContinuousWithoutMidHang() {
        assertTrue(FeedSwipeSnapDurationMs in 90..160)
        // Friction must stay low so flings do not die mid-page before snap.
        assertTrue(FeedSwipeFlingFrictionMultiplier in 1.1f..1.45f)
    }
}

package com.prod.contentnews.feature.feed

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import kotlin.math.absoluteValue

/**
 * Inshorts / Reels-style vertical paging: full-screen pages, continuous snap on release.
 * Keep transforms off the draw path — plain pager translation is the fastest feel.
 *
 * Hang mid-swipe usually means fling friction killed velocity before the page
 * boundary, then snap started late. Keep friction low and snap take-over fast.
 */

/** Brief settle — starts immediately (LinearOutSlowIn) so there is no dead pause. */
const val FeedSwipeSnapDurationMs = 120

/** Fast take-over after release / fling end (no FastOut slow start). */
val FeedSwipeSnapSpec: AnimationSpec<Float> = tween(
    durationMillis = FeedSwipeSnapDurationMs,
    easing = LinearOutSlowInEasing,
)

/**
 * Commit once drag passes this fraction of page size.
 * Low enough for light flicks; avoids dither without waiting for mid-card stop.
 */
const val FeedSwipeSnapPositionalThreshold = 0.05f

/**
 * Low friction keeps fling alive through the middle of the card so snap
 * inherits momentum instead of a hang-then-snap.
 */
const val FeedSwipeFlingFrictionMultiplier = 1.25f

/** Scale at full page offset (leaving / approaching) — next-brief tease. */
const val ReelSnapMinScale = 0.90f

/** Alpha at full page offset. */
const val ReelSnapMinAlpha = 0.62f

data class ReelSnapValues(
    val progress: Float,
    val scale: Float,
    val alpha: Float,
)

/**
 * Continuous page offset: `(currentPage - page) + currentPageOffsetFraction`.
 * Positive → page is above the snap line; negative → below.
 */
fun pagerPageOffset(currentPage: Int, currentPageOffsetFraction: Float, page: Int): Float =
    (currentPage - page) + currentPageOffsetFraction

fun reelSnapProgress(pageOffset: Float): Float =
    pageOffset.absoluteValue.coerceIn(0f, 1f)

/**
 * Scale + fade driven by pager offset.
 * [progress] 0 = settled full card, 1 = fully off-center (min scale/alpha).
 */
fun reelSnapValues(pageOffset: Float): ReelSnapValues {
    val t = reelSnapProgress(pageOffset)
    if (t < 0.001f) {
        return ReelSnapValues(progress = 0f, scale = 1f, alpha = 1f)
    }
    // Ease-in so the card stays bold early, then punches down near mid-swipe.
    val punch = t * t
    return ReelSnapValues(
        progress = t,
        scale = 1f - (1f - ReelSnapMinScale) * punch,
        alpha = 1f - (1f - ReelSnapMinAlpha) * punch,
    )
}

/** Plain vertical translation avoids scale/fade and composition on every drag frame. */
@Suppress("UNUSED_PARAMETER")
fun Modifier.feedSwipeTransform(pagerState: PagerState, page: Int): Modifier = this

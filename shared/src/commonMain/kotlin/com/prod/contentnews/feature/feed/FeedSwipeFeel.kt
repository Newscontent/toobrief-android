package com.prod.contentnews.feature.feed

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import kotlin.math.absoluteValue

/**
 * Inshorts / Reels-style vertical paging: full-screen pages, continuous snap on release.
 * Keep transforms off the draw path — plain pager translation is the fastest feel.
 *
 * Avoid ultra-high fling friction: it kills velocity mid-card and feels like a hang
 * before the snap finishes.
 */

/** Continuous settle — long enough to bridge mid-page without a pause. */
const val FeedSwipeSnapDurationMs = 140

/** Smooth lock-in (no abrupt stop mid-swipe). */
val FeedSwipeSnapSpec: AnimationSpec<Float> = tween(
    durationMillis = FeedSwipeSnapDurationMs,
    easing = FastOutSlowInEasing,
)

/**
 * Commit once drag passes this fraction of page size.
 * Low enough for light flicks, high enough to avoid mid-card dither.
 */
const val FeedSwipeSnapPositionalThreshold = 0.12f

/**
 * Moderate friction keeps fling momentum through the middle of the card
 * so the snap takes over without a dead hang.
 */
const val FeedSwipeFlingFrictionMultiplier = 1.55f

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

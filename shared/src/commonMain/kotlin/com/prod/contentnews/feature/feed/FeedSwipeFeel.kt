package com.prod.contentnews.feature.feed

import androidx.compose.animation.core.spring
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlin.math.absoluteValue

/**
 * Reels-style vertical snap: full-screen pages slide with a firm fling,
 * while the leaving/entering card scales and fades for punch.
 */

/** Spark snappy settle — firm lock-in for peak–end card settle dopamine. */
val FeedSwipeSnapSpec = spring<Float>(
    dampingRatio = 0.86f,
    // Between Medium (1500) and High (10000); StiffnessMediumHigh isn't in this Compose set.
    stiffness = 2800f,
)

/**
 * Commit to the next page once drag passes this fraction of page size.
 * Lower than the default 0.5 so a decisive fling locks in sooner.
 */
const val FeedSwipeSnapPositionalThreshold = 0.26f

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

/**
 * Apply Reels snap feel on top of the default vertical pager slide.
 * Pager offset for transforms is read inside [graphicsLayer] (draw-phase invalidation);
 * [composed] re-reads for z-order so the nearer page stays on top.
 */
fun Modifier.feedSwipeTransform(
    pagerState: PagerState,
    page: Int,
): Modifier = composed {
    val pageOffset = pagerPageOffset(
        currentPage = pagerState.currentPage,
        currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
        page = page,
    )
    // Settled / nearer pages draw above so the active story stays sharp.
    val z = 1f - pageOffset.absoluteValue.coerceIn(0f, 1f)
    this
        .zIndex(z)
        .graphicsLayer {
            val offset = pagerPageOffset(
                currentPage = pagerState.currentPage,
                currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                page = page,
            )
            val absOffset = offset.absoluteValue
            if (absOffset >= 1f || absOffset < 0.001f) {
                return@graphicsLayer
            }
            val values = reelSnapValues(offset)
            transformOrigin = TransformOrigin.Center
            scaleX = values.scale
            scaleY = values.scale
            alpha = values.alpha
        }
}

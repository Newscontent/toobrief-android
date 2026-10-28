package com.prod.contentnews.feature.feed

/** Give still images a consistent landscape area without crowding the brief. */
internal fun postcardHeroHeight(cardHeight: Float, cardWidth: Float, storyHeight: Float): Float {
    val landscapeCap = minOf(cardWidth * 0.72f, cardHeight * 0.48f)
    return (cardHeight - storyHeight).coerceIn(104f, landscapeCap.coerceAtLeast(104f))
}

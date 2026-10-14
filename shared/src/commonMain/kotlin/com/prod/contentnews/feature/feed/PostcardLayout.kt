package com.prod.contentnews.feature.feed

/** Let the photograph use free space while keeping the complete brief on the card. */
internal fun postcardHeroHeight(cardHeight: Float, cardWidth: Float, storyHeight: Float): Float {
    val preferred = minOf(cardWidth * 0.75f, cardHeight * 0.55f, 320f)
    return minOf(preferred, cardHeight - storyHeight).coerceAtLeast(104f)
}

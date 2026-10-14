package com.prod.contentnews.feature.feed

/** Keep a consistent cover on ordinary cards; give longer stories room before scrolling. */
internal fun postcardHeroHeight(cardHeight: Float, cardWidth: Float, storyHeight: Float): Float {
    val preferred = minOf(cardWidth * 9f / 16f, cardHeight * 0.34f, 260f)
    return minOf(preferred, cardHeight - storyHeight).coerceAtLeast(104f)
}

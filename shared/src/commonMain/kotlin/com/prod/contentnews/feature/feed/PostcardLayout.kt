package com.prod.contentnews.feature.feed

/** Let the photograph use free space while keeping the complete brief on the card. */
internal fun postcardHeroHeight(cardHeight: Float, @Suppress("UNUSED_PARAMETER") cardWidth: Float, storyHeight: Float): Float {
    // Use the space left by the complete brief instead of capping every image
    // at a fixed height and leaving an empty strip beneath short stories.
    return (cardHeight - storyHeight).coerceAtLeast(104f)
}

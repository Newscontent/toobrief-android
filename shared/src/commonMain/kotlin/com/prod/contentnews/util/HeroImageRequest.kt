package com.prod.contentnews.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size

private const val DEFAULT_HERO_WIDTH_PX = 720
private const val DEFAULT_HERO_HEIGHT_PX = 480

@Composable
fun rememberHeroImageRequest(
    imageUrl: String?,
    widthPx: Int = DEFAULT_HERO_WIDTH_PX,
    heightPx: Int = DEFAULT_HERO_HEIGHT_PX,
): ImageRequest? {
    if (imageUrl.isNullOrBlank()) return null
    val context = LocalPlatformContext.current
    return ImageRequest.Builder(context)
        .data(imageUrl)
        .size(Size(widthPx, heightPx))
        .crossfade(180)
        .build()
}

@Composable
fun rememberHeroImageWidthPx(): Int {
    val density = LocalDensity.current
    return with(density) { DEFAULT_HERO_WIDTH_PX }
}

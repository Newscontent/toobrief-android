package com.prod.contentnews.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size

private const val MIN_HERO_WIDTH_PX = 480
private const val MAX_HERO_WIDTH_PX = 1440

@Composable
fun rememberHeroImageRequest(
    imageUrl: String?,
    widthPx: Int = rememberHeroImageWidthPx(),
    heightPx: Int = (widthPx * 2) / 3,
    placeholderUrl: String? = null,
): ImageRequest? {
    if (imageUrl.isNullOrBlank()) return null
    val context = LocalPlatformContext.current
    val thumb = placeholderUrl?.takeIf {
        it.isNotBlank() && it != imageUrl && !isPlaceholderOrGenericImageUrl(it)
    }
    return remember(imageUrl, widthPx, heightPx, thumb, context) {
        val builder = ImageRequest.Builder(context)
            .data(imageUrl)
            .size(Size(widthPx, heightPx))
            .crossfade(120)
        if (thumb != null) {
            // Progressive: show cached/low-res thumb while full hero downloads.
            builder.placeholderMemoryCacheKey(thumb)
            builder.memoryCacheKey(imageUrl)
        }
        builder.build()
    }
}

/**
 * Density-aware decode width so heroes stay sharp on high-DPI phones
 * (~full card width at ~420dp).
 */
@Composable
fun rememberHeroImageWidthPx(): Int {
    val density = LocalDensity.current
    val widthPx = with(density) { 420.dp.roundToPx() }
    return widthPx.coerceIn(MIN_HERO_WIDTH_PX, MAX_HERO_WIDTH_PX)
}

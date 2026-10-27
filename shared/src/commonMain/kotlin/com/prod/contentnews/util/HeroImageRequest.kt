package com.prod.contentnews.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size

private const val MIN_HERO_WIDTH_PX = 320
private const val MAX_HERO_WIDTH_PX = 720
private const val PREFERRED_HERO_WIDTH_DP = 360

/**
 * Referer (and Origin) so hotlink-protected CDNs (NDTV Akamai, some Hindu
 * edges) accept the phone's request. Without this, Coil gets 403 and the
 * feed shows a gray publisher placeholder.
 */
fun refererForImageUrl(imageUrl: String): String? {
    if (!isHotlinkProtectedImageUrl(imageUrl)) return null
    val lowered = imageUrl.trim().lowercase()
    return when {
        "ndtvimg.com" in lowered || "ndtv.com" in lowered -> "https://www.ndtv.com/"
        "thgim.com" in lowered || "thehindu.com" in lowered -> "https://www.thehindu.com/"
        "indianexpress.com" in lowered -> "https://indianexpress.com/"
        "news18.com" in lowered -> "https://www.news18.com/"
        else -> null
    }
}

@Composable
fun rememberHeroImageRequest(
    imageUrl: String?,
    widthPx: Int = rememberHeroImageWidthPx(),
    heightPx: Int = (widthPx * 2) / 3,
    placeholderUrl: String? = null,
): ImageRequest? {
    if (imageUrl.isNullOrBlank()) return null
    val context = LocalPlatformContext.current
    return remember(context, imageUrl, widthPx, heightPx, placeholderUrl) {
        val builder = ImageRequest.Builder(context)
            .data(imageUrl)
            .size(Size(widthPx, heightPx))
            .crossfade(120)

        val referer = refererForImageUrl(imageUrl)
        if (referer != null) {
            val headers = NetworkHeaders.Builder()
                .set("Referer", referer)
                .set("Origin", referer.trimEnd('/'))
                .set(
                    "Accept",
                    "image/avif,image/webp,image/apng,image/jpeg,image/png,image/*,*/*;q=0.8",
                )
                .build()
            builder.httpHeaders(headers)
        }

        val thumb = placeholderUrl?.takeIf {
            it.isNotBlank() && it != imageUrl && !isPlaceholderOrGenericImageUrl(it)
        }
        if (thumb != null) {
            // Progressive: show cached/low-res thumb while full hero downloads.
            builder.placeholderMemoryCacheKey(thumb)
            builder.memoryCacheKey(imageUrl)
        }
        builder.build()
    }
}

/**
 * Density-aware decode width capped for weak networks (~360dp card width).
 */
@Composable
fun rememberHeroImageWidthPx(): Int {
    val density = LocalDensity.current
    val widthPx = with(density) { PREFERRED_HERO_WIDTH_DP.dp.roundToPx() }
    return widthPx.coerceIn(MIN_HERO_WIDTH_PX, MAX_HERO_WIDTH_PX)
}

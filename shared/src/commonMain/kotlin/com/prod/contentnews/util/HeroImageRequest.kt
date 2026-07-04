package com.prod.contentnews.util

import androidx.compose.runtime.Composable
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size

@Composable
fun rememberHeroImageRequest(imageUrl: String?): ImageRequest? {
    if (imageUrl.isNullOrBlank()) return null
    val context = LocalPlatformContext.current
    return ImageRequest.Builder(context)
        .data(imageUrl)
        .size(Size.ORIGINAL)
        .crossfade(false)
        .build()
}

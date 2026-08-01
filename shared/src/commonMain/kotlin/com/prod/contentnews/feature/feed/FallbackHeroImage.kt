package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.ui.theme.relativeLuminance
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.rememberHeroImageWidthPx

@Composable
fun FallbackHeroImage(
    imageUrls: List<String>,
    contentDescription: String,
    @Suppress("UNUSED_PARAMETER") category: NewsCategory,
    @Suppress("UNUSED_PARAMETER") publisherName: String,
    modifier: Modifier = Modifier,
    onHeroUnavailable: (() -> Unit)? = null,
    placeholderUrl: String? = null,
) {
    var candidateIndex by remember(imageUrls) { mutableIntStateOf(0) }
    val imageUrl = imageUrls.getOrNull(candidateIndex)
    val heroWidthPx = rememberHeroImageWidthPx()
    val imageRequest = rememberHeroImageRequest(
        imageUrl = imageUrl,
        widthPx = heroWidthPx,
        placeholderUrl = placeholderUrl,
    )
    val dark = MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f
    val loadingColor = if (dark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    }
    val thumbRequest = rememberHeroImageRequest(
        imageUrl = placeholderUrl?.takeIf { it != imageUrl },
        widthPx = (heroWidthPx / 2).coerceAtLeast(240),
        heightPx = ((heroWidthPx / 2).coerceAtLeast(240) * 2) / 3,
    )

    if (imageRequest == null) {
        // No real cover — never show category emoji placeholders in the feed.
        LaunchedEffect(Unit) { onHeroUnavailable?.invoke() }
        Box(modifier = modifier.fillMaxSize().background(loadingColor))
        return
    }

    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = contentDescription,
        modifier = modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        loading = {
            if (thumbRequest != null) {
                AsyncImage(
                    model = thumbRequest,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(loadingColor))
            }
        },
        error = {
            if (candidateIndex < imageUrls.lastIndex) {
                candidateIndex += 1
            } else {
                LaunchedEffect(imageUrls) { onHeroUnavailable?.invoke() }
                Box(modifier = Modifier.fillMaxSize().background(loadingColor))
            }
        },
    )
}

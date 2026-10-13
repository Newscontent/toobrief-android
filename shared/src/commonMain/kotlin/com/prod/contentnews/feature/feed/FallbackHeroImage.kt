package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    category: NewsCategory,
    publisherName: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") onHeroUnavailable: (() -> Unit)? = null,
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
    // Skip nested thumb decode while the full hero loads — one Coil request is enough for swipe FPS.
    val thumbRequest = rememberHeroImageRequest(
        imageUrl = placeholderUrl?.takeIf { it != imageUrl },
        widthPx = (heroWidthPx / 2).coerceAtLeast(240),
        heightPx = ((heroWidthPx / 2).coerceAtLeast(240) * 2) / 3,
    )

    if (imageRequest == null) {
        HeroUnavailablePlaceholder(
            publisherName = publisherName,
            categoryLabel = category.displayName,
            modifier = modifier,
            color = loadingColor,
        )
        return
    }

    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = contentDescription,
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
        // Fit keeps full graphics (incl. on-image text) visible — Crop was clipping
        // left/right on wide mobiles and TV-style lower-thirds.
        contentScale = ContentScale.Fit,
        alignment = Alignment.Center,
        loading = {
            Box(modifier = Modifier.fillMaxSize().background(loadingColor)) {
                // Only paint a tiny progressive thumb when it is a distinct URL.
                if (thumbRequest != null) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                    )
                }
            }
        },
        error = {
            val canTryNext = candidateIndex < imageUrls.lastIndex
            LaunchedEffect(imageUrl) {
                if (canTryNext) {
                    candidateIndex += 1
                }
            }
            if (canTryNext) {
                Box(modifier = Modifier.fillMaxSize().background(loadingColor))
            } else {
                HeroUnavailablePlaceholder(
                    publisherName = publisherName,
                    categoryLabel = category.displayName,
                    modifier = Modifier.fillMaxSize(),
                    color = loadingColor,
                )
            }
        },
    )
}

@Composable
private fun HeroUnavailablePlaceholder(
    publisherName: String,
    categoryLabel: String,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = publisherName,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    fontWeight = FontWeight.Bold,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

package com.prod.contentnews.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.SubcomposeAsyncImage
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.util.rememberHeroImageRequest

@Composable
fun FallbackHeroImage(
    imageUrls: List<String>,
    contentDescription: String,
    category: NewsCategory,
    publisherName: String,
    modifier: Modifier = Modifier,
) {
    var candidateIndex by remember(imageUrls) { mutableIntStateOf(0) }
    val imageUrl = imageUrls.getOrNull(candidateIndex)
    val imageRequest = rememberHeroImageRequest(imageUrl)

    if (imageRequest == null) {
        CategoryHeroPlaceholder(
            category = category,
            publisherName = publisherName,
            modifier = modifier,
        )
        return
    }

    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = contentDescription,
        modifier = modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        loading = {
            CategoryHeroPlaceholder(
                category = category,
                publisherName = publisherName,
                modifier = Modifier.fillMaxSize(),
            )
        },
        error = {
            if (candidateIndex < imageUrls.lastIndex) {
                candidateIndex += 1
            } else {
                CategoryHeroPlaceholder(
                    category = category,
                    publisherName = publisherName,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
    )
}

package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.rememberHeroImageRequest

@Composable
actual fun ArticleHeroMedia(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val imageLoader = coil3.SingletonImageLoader.get(context)
    val thumbnailModel = article.thumbnailUrl?.let { url ->
        if (url.startsWith("http")) url else "$apiBaseUrl/v1/articles/${article.id}/image"
    } ?: imageModel

    LaunchedEffect(isActive, thumbnailModel) {
        if (isActive && !imageModel.isNullOrBlank() && imageModel != thumbnailModel) {
            imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(imageModel)
                    .size(Size.ORIGINAL)
                    .build(),
            )
        }
    }

    if (article.mediaType == "video" && !article.videoUrl.isNullOrBlank()) {
        FeedVideoPlayer(
            videoUrl = article.videoUrl,
            posterUrl = article.posterUrl ?: thumbnailModel,
            isActive = isActive,
            modifier = modifier,
        )
        return
    }

    val imageRequest = rememberHeroImageRequest(thumbnailModel)
    if (imageRequest == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(categoryPlaceholderColor(article.category)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = article.category.displayName,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
            )
        }
        return
    }

    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = article.headline,
        modifier = modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(categoryPlaceholderColor(article.category)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = article.category.displayName,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                )
            }
        },
    )
}

package com.prod.contentnews.feature.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.isYouTubeVideoUrl
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.rememberHeroImageWidthPx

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
    val heroWidthPx = rememberHeroImageWidthPx()
    val thumbnailModel = article.thumbnailUrl?.let { url ->
        if (url.startsWith("http")) url else "$apiBaseUrl/v1/articles/${article.id}/image?w=$heroWidthPx"
    } ?: imageModel?.let { url ->
        if (url.contains("?")) "$url&w=$heroWidthPx" else "$url?w=$heroWidthPx"
    }

    LaunchedEffect(isActive, imageModel, thumbnailModel) {
        if (!isActive) return@LaunchedEffect
        listOfNotNull(thumbnailModel, imageModel)
            .distinct()
            .forEach { model ->
                imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(model)
                        .size(Size(heroWidthPx, heroWidthPx * 2 / 3))
                        .build(),
                )
            }
    }

    if (article.mediaType == "video" && !article.videoUrl.isNullOrBlank()) {
        val videoUrl = article.videoUrl!!
        val poster = article.posterUrl ?: thumbnailModel
        if (videoUrl.isYouTubeVideoUrl()) {
            ArticleHeroVideo(
                videoUrl = videoUrl,
                thumbnailUrl = poster,
                contentDescription = article.headline,
                modifier = modifier,
            )
            return
        }
        FeedVideoPlayer(
            videoUrl = videoUrl,
            posterUrl = poster,
            isActive = isActive,
            modifier = modifier,
        )
        return
    }

    val imageRequest = rememberHeroImageRequest(thumbnailModel)
    if (imageRequest == null) {
        CategoryHeroPlaceholder(
            category = article.category,
            publisherName = article.publisher.name,
            modifier = modifier,
        )
        return
    }

    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = article.headline,
        modifier = modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        loading = {
            CategoryHeroPlaceholder(
                category = article.category,
                publisherName = article.publisher.name,
                modifier = Modifier.fillMaxSize(),
            )
        },
        error = {
            CategoryHeroPlaceholder(
                category = article.category,
                publisherName = article.publisher.name,
                modifier = Modifier.fillMaxSize(),
            )
        },
    )
}

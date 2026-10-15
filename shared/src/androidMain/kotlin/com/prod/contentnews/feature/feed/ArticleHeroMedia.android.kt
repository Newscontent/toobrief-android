package com.prod.contentnews.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.size.Size
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.LocalCategoryImagePool
import com.prod.contentnews.util.heroImageCandidatesWithRelated
import com.prod.contentnews.util.heroThumbnailUrl
import com.prod.contentnews.util.isYouTubeVideoUrl
import com.prod.contentnews.util.playbackVideoUrl
import com.prod.contentnews.util.refererForImageUrl
import com.prod.contentnews.util.rememberHeroImageWidthPx

@Composable
actual fun ArticleHeroMedia(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    soundEnabled: Boolean,
    modifier: Modifier,
    onHeroUnavailable: (() -> Unit)?,
) {
    val context = LocalContext.current
    val imageLoader = coil3.SingletonImageLoader.get(context)
    val heroWidthPx = rememberHeroImageWidthPx()
    val categoryPool = LocalCategoryImagePool.current
    val imageCandidates = article.heroImageCandidatesWithRelated(
        apiBaseUrl = apiBaseUrl,
        relatedByCategory = categoryPool,
        widthPx = heroWidthPx,
    )

    LaunchedEffect(isActive, imageCandidates.firstOrNull()) {
        if (!isActive) return@LaunchedEffect
        val primary = imageCandidates.firstOrNull() ?: return@LaunchedEffect
        val req = ImageRequest.Builder(context)
            .data(primary)
            .size(Size(heroWidthPx, heroWidthPx * 2 / 3))
        refererForImageUrl(primary)?.let { referer ->
            req.httpHeaders(
                NetworkHeaders.Builder()
                    .set("Referer", referer)
                    .set("Origin", referer.trimEnd('/'))
                    .build(),
            )
        }
        imageLoader.enqueue(req.build())
    }

    if (imageCandidates.isEmpty() && article.mediaType != "video") {
        FallbackHeroImage(
            imageUrls = emptyList(),
            contentDescription = article.headline,
            category = article.category,
            publisherName = article.publisher.name,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
        return
    }

    if (article.mediaType == "video" && (!article.videoUrl.isNullOrBlank() || !article.hostedVideoUrl.isNullOrBlank())) {
        val videoUrl = article.videoUrl?.takeIf { it.isNotBlank() } ?: article.playbackVideoUrl(apiBaseUrl).orEmpty()
        val poster = article.posterUrl
            ?: article.imageUrl
            ?: imageCandidates.firstOrNull()
        if (videoUrl.isYouTubeVideoUrl()) {
            // Only the settled card attaches the single player owned by its tab session.
            if (isActive && videoAutoplayEnabled) {
                ArticleHeroVideo(
                    videoUrl = videoUrl,
                    thumbnailUrl = poster,
                    contentDescription = article.headline,
                    modifier = modifier,
                    soundEnabled = soundEnabled,
                )
            } else {
                FallbackHeroImage(
                    imageUrls = listOfNotNull(poster) + imageCandidates,
                    contentDescription = article.headline,
                    category = article.category,
                    publisherName = article.publisher.name,
                    modifier = modifier,
                    contentScale = ContentScale.Crop,
                    onHeroUnavailable = onHeroUnavailable,
                    placeholderUrl = article.heroThumbnailUrl(apiBaseUrl),
                )
            }
            return
        }
        FeedVideoPlayer(
            videoUrl = article.playbackVideoUrl(apiBaseUrl) ?: videoUrl,
            posterUrl = poster,
            isActive = isActive && videoAutoplayEnabled,
            soundEnabled = soundEnabled,
            modifier = modifier,
        )
        return
    }

    FallbackHeroImage(
        imageUrls = imageCandidates,
        contentDescription = article.headline,
        category = article.category,
        publisherName = article.publisher.name,
        modifier = modifier,
        contentScale = ContentScale.Crop,
        onHeroUnavailable = onHeroUnavailable,
        placeholderUrl = article.heroThumbnailUrl(apiBaseUrl),
    )
}

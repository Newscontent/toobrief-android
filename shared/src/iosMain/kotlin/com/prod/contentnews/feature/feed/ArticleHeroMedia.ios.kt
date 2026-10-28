package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.UIKitViewController
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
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
import kotlinx.cinterop.ExperimentalForeignApi
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.currentItem
import platform.AVFoundation.muted
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.seekToTime
import platform.AVKit.AVPlayerViewController
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSURL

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
    val context = LocalPlatformContext.current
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
        // Always paint a hero surface (category/text fallback) — never leave a blank slot.
        // Matches Android ArticleHeroMedia so iOS and Android stay in parity.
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
                )
            }
            return
        }
        IosFeedVideoPlayer(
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

@OptIn(ExperimentalForeignApi::class)
@Composable
private fun IosFeedVideoPlayer(
    videoUrl: String,
    posterUrl: String?,
    isActive: Boolean,
    soundEnabled: Boolean,
    modifier: Modifier,
) {
    val player = remember(videoUrl) {
        val url = NSURL.URLWithString(videoUrl) ?: return@remember null
        AVPlayer(uRL = url).apply {
            muted = true
        }
    }

    if (player == null) {
        Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }

    DisposableEffect(player) {
        val observer = NSNotificationCenter.defaultCenter.addObserverForName(
            name = AVPlayerItemDidPlayToEndTimeNotification,
            `object` = player.currentItem,
            queue = null,
        ) { _ ->
            player.seekToTime(CMTimeMake(0, 1))
            player.play()
        }
        onDispose {
            player.pause()
            NSNotificationCenter.defaultCenter.removeObserver(observer)
        }
    }

    DisposableEffect(isActive, player) {
        if (isActive) player.play() else player.pause()
        onDispose { }
    }

    DisposableEffect(soundEnabled, player) {
        player.muted = !soundEnabled
        onDispose { }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!isActive && !posterUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            UIKitViewController(
                factory = {
                    AVPlayerViewController().apply {
                        this.player = player
                        showsPlaybackControls = false
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

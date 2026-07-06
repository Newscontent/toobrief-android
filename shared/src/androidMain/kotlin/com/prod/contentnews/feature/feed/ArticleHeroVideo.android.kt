package com.prod.contentnews.feature.feed

import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.SubcomposeAsyncImage
import com.prod.contentnews.util.isYouTubeVideoUrl
import com.prod.contentnews.util.rememberHeroImageRequest

@Composable
actual fun ArticleHeroVideo(
    videoUrl: String,
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
) {
    when {
        videoUrl.isYouTubeVideoUrl() -> YouTubeHeroVideo(
            videoUrl = videoUrl,
            thumbnailUrl = thumbnailUrl,
            contentDescription = contentDescription,
            modifier = modifier,
        )
        else -> InlineHeroVideo(
            videoUrl = videoUrl,
            thumbnailUrl = thumbnailUrl,
            contentDescription = contentDescription,
            modifier = modifier,
        )
    }
}

@Composable
private fun InlineHeroVideo(
    videoUrl: String,
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(videoUrl) {
        onDispose { exoPlayer.release() }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (!thumbnailUrl.isNullOrBlank() && exoPlayer.playbackState == Player.STATE_BUFFERING) {
            val imageRequest = rememberHeroImageRequest(thumbnailUrl)
            if (imageRequest != null) {
                SubcomposeAsyncImage(
                    model = imageRequest,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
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
                )
            }
        }
    }
}

@Composable
private fun YouTubeHeroVideo(
    videoUrl: String,
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
) {
    val videoId = remember(videoUrl) {
        Regex("(?:v=|youtu\\.be/|embed/|shorts/)([A-Za-z0-9_-]{6,})")
            .find(videoUrl)
            ?.groupValues
            ?.getOrNull(1)
    }
    val embedUrl = videoId?.let { id -> "https://www.youtube.com/embed/$id?autoplay=0&controls=1&playsinline=1" }

    if (embedUrl == null) {
        VideoThumbnailFallback(
            thumbnailUrl = thumbnailUrl,
            contentDescription = contentDescription,
            modifier = modifier,
        )
        return
    }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                loadUrl(embedUrl)
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun VideoThumbnailFallback(
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
) {
    val imageRequest = rememberHeroImageRequest(thumbnailUrl)
    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (imageRequest != null) {
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Icon(
            imageVector = Icons.Filled.PlayCircle,
            contentDescription = "Video",
            tint = Color.White,
            modifier = Modifier.size(64.dp),
        )
    }
}

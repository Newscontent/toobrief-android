package com.prod.contentnews.feature.feed

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.SubcomposeAsyncImage
import com.prod.contentnews.util.SafeExternalUrl
import com.prod.contentnews.util.isYouTubeVideoUrl
import com.prod.contentnews.util.rememberHeroImageRequest

@Composable
actual fun ArticleHeroVideo(
    videoUrl: String,
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
    soundEnabled: Boolean,
) {
    when {
        videoUrl.isYouTubeVideoUrl() -> YouTubeHeroVideo(
            videoUrl = videoUrl,
            thumbnailUrl = thumbnailUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            soundEnabled = soundEnabled,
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
    if (!SafeExternalUrl.isSafeMediaUrl(videoUrl)) {
        VideoThumbnailFallback(
            thumbnailUrl = thumbnailUrl,
            contentDescription = contentDescription,
            modifier = modifier,
        )
        return
    }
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
    videoUrl: String, thumbnailUrl: String?, contentDescription: String,
    modifier: Modifier, soundEnabled: Boolean,
) {
    val fallbackSession = if (LocalFeedVideoSession.current == null) rememberFeedVideoSession(true) else null
    val session = (LocalFeedVideoSession.current ?: fallbackSession)?.platformPlayer as? YouTubeTabPlayer
    val active = LocalVideoPlaybackActive.current
    val id = remember(videoUrl) {
        Regex("(?:v=|youtu\\.be/|embed/|shorts/)([A-Za-z0-9_-]{11})(?:[^A-Za-z0-9_-]|$)")
            .find(videoUrl)?.groupValues?.getOrNull(1)
    }
    val context = LocalContext.current
    if (id == null || session == null) {
        VideoThumbnailFallback(thumbnailUrl, contentDescription, modifier, "Video unavailable")
        return
    }
    androidx.compose.runtime.LaunchedEffect(id, active, soundEnabled) { session.select(id, soundEnabled, active) }
    DisposableEffect(session, id) { onDispose { session.pause() } }
    androidx.compose.foundation.layout.Column(modifier) {
        Box(Modifier.fillMaxSize().weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    (session.webView.parent as? ViewGroup)?.removeView(session.webView)
                    session.webView
                },
                update = { session.select(id, soundEnabled, active) },
                onRelease = { session.pause() },
            )
            if (!session.ready) {
                VideoThumbnailFallback(
                    thumbnailUrl, contentDescription, Modifier.fillMaxSize(),
                    if (session.state == "failed") "Video unavailable" else "Loading video",
                )
            }
        }
        if (session.state == "blocked" || session.state == "failed") {
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth()) {
                androidx.compose.material3.TextButton(onClick = { if (session.state == "blocked") session.play() else session.retry() }) {
                    Text(if (session.state == "blocked") "Play" else "Retry")
                }
                androidx.compose.material3.TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id")))
                }) { Text("Watch on YouTube") }
            }
        }
    }
}

@Composable
private fun VideoThumbnailFallback(
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
    label: String = "Video",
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.PlayCircle,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

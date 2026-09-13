package com.prod.contentnews.feature.feed

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun FeedVideoPlayer(
    videoUrl: String,
    posterUrl: String?,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    soundEnabled: Boolean = false,
) {
    val context = LocalContext.current
    // Prepare the active clip immediately; warm the adjacent (composed) clip shortly after
    // so swipe-to-next starts without a cold ExoPlayer.
    var shouldPrepare by remember(videoUrl) { mutableStateOf(isActive) }
    LaunchedEffect(videoUrl, isActive) {
        if (isActive) {
            shouldPrepare = true
        } else {
            delay(120)
            shouldPrepare = true
        }
    }

    val player = remember(videoUrl, shouldPrepare) {
        if (!shouldPrepare) return@remember null
        runCatching {
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs */ 1_500,
                    /* maxBufferMs */ 5_000,
                    /* bufferForPlaybackMs */ 250,
                    /* bufferForPlaybackAfterRebufferMs */ 500,
                )
                .build()
            ExoPlayer.Builder(context)
                .setLoadControl(loadControl)
                .build()
                .apply {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_ONE
                    playWhenReady = false
                    setMediaItem(MediaItem.fromUri(videoUrl))
                    prepare()
                }
        }.getOrNull()
    }

    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    DisposableEffect(isActive, player) {
        val exo = player
        if (exo != null) {
            if (isActive) {
                exo.playWhenReady = true
                exo.play()
            } else {
                exo.playWhenReady = false
                exo.pause()
            }
        }
        onDispose { }
    }

    DisposableEffect(soundEnabled, player) {
        player?.volume = if (soundEnabled) 1f else 0f
        onDispose { }
    }

    Box(modifier = modifier.fillMaxSize()) {
        val showPoster = !isActive || player == null ||
            player.playbackState == Player.STATE_BUFFERING ||
            player.playbackState == Player.STATE_IDLE
        if (showPoster && !posterUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (player != null && isActive) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        useController = false
                        resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        this.player = player
                    }
                },
                update = { view ->
                    view.player = player
                    view.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                },
            )
            if (player.playbackState == Player.STATE_BUFFERING) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (player == null && isActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

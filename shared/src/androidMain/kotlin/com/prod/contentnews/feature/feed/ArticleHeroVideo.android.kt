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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeHeroVideo(
    videoUrl: String,
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
    soundEnabled: Boolean,
) {
    val context = LocalContext.current
    val latestSound by rememberUpdatedState(soundEnabled)
    val videoId = remember(videoUrl) {
        Regex("(?:v=|youtu\\.be/|embed/|shorts/)([A-Za-z0-9_-]{6,})")
            .find(videoUrl)
            ?.groupValues
            ?.getOrNull(1)
    }
    var loadFailed by remember(videoId) { mutableStateOf(false) }

    if (videoId == null || loadFailed) {
        VideoThumbnailFallback(
            thumbnailUrl = thumbnailUrl,
            contentDescription = contentDescription,
            modifier = modifier.clickable {
                val watchUrl = videoId?.let { "https://www.youtube.com/watch?v=$it" } ?: videoUrl
                SafeExternalUrl.sanitizeBrowsable(watchUrl)?.let { safeUrl ->
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            },
            label = "Watch on YouTube",
        )
        return
    }

    val html = remember(videoId) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0"/>
          <style>
            html, body { margin:0; padding:0; background:#000; height:100%; overflow:hidden; }
            iframe { position:absolute; inset:0; width:100%; height:100%; border:0; }
          </style>
        </head>
        <body>
          <iframe id="youtube-player"
            src="https://www.youtube.com/embed/$videoId?playsinline=1&autoplay=1&mute=1&controls=1&rel=0&enablejsapi=1&origin=https://toobrief.com&loop=1&playlist=$videoId"
            referrerpolicy="strict-origin-when-cross-origin"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            allowfullscreen
          ></iframe>
          <script>
            window.requestedSound = $soundEnabled;
            function onYouTubeIframeAPIReady() {
              window.player = new YT.Player('youtube-player', {events: {
                onReady: function(event) {
                  if (window.requestedSound) event.target.unMute(); else event.target.mute();
                  event.target.playVideo();
                },
                onError: function() { window.location.href = 'https://toobrief.com/video-error'; }
              }});
            }
          </script>
          <script src="https://www.youtube.com/iframe_api"
            onerror="window.location.href='https://toobrief.com/video-error'"></script>
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        factory = { viewContext ->
            WebView(viewContext).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val target = request?.url?.toString().orEmpty()
                        if (target.isBlank()) return false
                        if (target == "https://toobrief.com/video-error") {
                            loadFailed = true
                            return true
                        }
                        return !SafeExternalUrl.isAllowedYouTubeEmbedNavigation(target)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        view?.evaluateJavascript(youtubeSoundScript(latestSound), null)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?,
                    ) {
                        if (request?.isForMainFrame == true) {
                            loadFailed = true
                        }
                    }
                }
                loadDataWithBaseURL(
                    "https://toobrief.com/",
                    html,
                    "text/html",
                    "UTF-8",
                    null,
                )
            }
        },
        modifier = modifier,
        update = { it.evaluateJavascript(youtubeSoundScript(soundEnabled), null) },
        onRelease = { webView ->
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        },
    )
}

private fun youtubeSoundScript(enabled: Boolean): String =
    "window.requestedSound=$enabled;if(window.player && window.player.mute){window.player." +
        (if (enabled) "unMute" else "mute") + "();}"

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

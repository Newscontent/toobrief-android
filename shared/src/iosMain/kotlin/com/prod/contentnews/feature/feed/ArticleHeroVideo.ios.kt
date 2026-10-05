package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import coil3.compose.AsyncImage
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.UIKit.UIColor
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun ArticleHeroVideo(
    videoUrl: String,
    thumbnailUrl: String?,
    contentDescription: String,
    modifier: Modifier,
    soundEnabled: Boolean,
) {
    val videoId = remember(videoUrl) { youtubeVideoId(videoUrl) }
    if (videoId.isNullOrBlank()) {
        Box(
            modifier = modifier.background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (!thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = thumbnailUrl,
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
        return
    }

    val html = remember(videoId) {
        """
        <html>
          <head>
            <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
            <style>html,body{margin:0;padding:0;background:#000;height:100%;}iframe{border:0;width:100%;height:100%;}</style>
          </head>
          <body>
            <iframe id="youtube-player"
              src="https://www.youtube.com/embed/$videoId?playsinline=1&autoplay=1&mute=1&controls=1&rel=0&enablejsapi=1&origin=https://toobrief.com&loop=1&playlist=$videoId"
              allow="autoplay; encrypted-media; picture-in-picture"
              allowfullscreen>
            </iframe>
            <script>
              window.requestedSound = $soundEnabled;
              function onYouTubeIframeAPIReady() {
                window.player = new YT.Player('youtube-player', {events: {
                  onReady: function(event) {
                    if (window.requestedSound) event.target.unMute(); else event.target.mute();
                    event.target.playVideo();
                  }
                }});
              }
            </script>
            <script src="https://www.youtube.com/iframe_api"></script>
          </body>
        </html>
        """.trimIndent()
    }

    UIKitView(
        factory = {
            val config = WKWebViewConfiguration()
            config.allowsInlineMediaPlayback = true
            WKWebView(frame = CGRectMake(0.0, 0.0, 1.0, 1.0), configuration = config).apply {
                scrollView.scrollEnabled = false
                opaque = false
                backgroundColor = UIColor.blackColor
                loadHTMLString(html, baseURL = NSURL.URLWithString("https://toobrief.com/"))
            }
        },
        modifier = modifier.background(Color.Black),
        update = { webView ->
            webView.evaluateJavaScript(
                "window.requestedSound=$soundEnabled;if(window.player && window.player.mute){window.player." +
                    (if (soundEnabled) "unMute" else "mute") + "();}",
                completionHandler = null,
            )
        },
    )
}

private fun youtubeVideoId(url: String): String? {
    val trimmed = url.trim()
    Regex("""[?&]v=([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    Regex("""youtu\.be/([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    Regex("""youtube\.com/embed/([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    Regex("""youtube\.com/shorts/([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    return null
}

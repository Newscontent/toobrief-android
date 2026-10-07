package com.prod.contentnews.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** One platform player owned by the video-tab session, never by an individual card. */
class FeedVideoSession(val platformPlayer: Any?) {
    var playbackReporter: ((String, Map<String, String>) -> Unit)? = null
    var pausePlayback: (() -> Unit)? = null
}
val LocalFeedVideoSession = staticCompositionLocalOf<FeedVideoSession?> { null }
val LocalVideoPlaybackActive = staticCompositionLocalOf { true }

@Composable
expect fun rememberFeedVideoSession(enabled: Boolean): FeedVideoSession?

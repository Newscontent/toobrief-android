package com.prod.contentnews.feature.feed

/**
 * Prefetch the next hosted Shorts clips into the platform video cache.
 * No-op on platforms without an in-feed ExoPlayer/AVPlayer disk cache yet.
 */
expect fun prefetchFeedVideoUrls(platformContext: Any?, urls: List<String>)

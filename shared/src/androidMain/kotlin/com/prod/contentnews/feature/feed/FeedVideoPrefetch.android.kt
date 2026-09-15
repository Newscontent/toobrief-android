package com.prod.contentnews.feature.feed

import android.content.Context

actual fun prefetchFeedVideoUrls(platformContext: Any?, urls: List<String>) {
    val context = platformContext as? Context ?: return
    if (urls.isEmpty()) return
    FeedVideoPlayback.prefetch(context, urls)
}

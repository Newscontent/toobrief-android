package com.prod.contentnews.feature.feed

actual fun prefetchFeedVideoUrls(platformContext: Any?, urls: List<String>) {
    // iOS AVPlayer asset preload can land in a follow-up; posters still prefetch via Coil.
}

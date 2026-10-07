package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

/** Reject legacy unverified cached clips; server verification remains authoritative. */
fun Article.hasLaunchReadyVideo(): Boolean {
    if (mediaType != "video") return false
    val url = videoUrl?.takeIf { it.isNotBlank() } ?: hostedVideoUrl?.takeIf { it.isNotBlank() } ?: return false
    val duration = videoDurationMs ?: return false
    return if (url.isYouTubeVideoUrl()) {
        summaryOrigin == "video_metadata" && contentLanguage == "en" && duration in 1L..180_000L
    } else duration in 1L..15_000L
}

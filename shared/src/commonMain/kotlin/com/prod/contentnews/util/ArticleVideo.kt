package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

fun String.isYouTubeVideoUrl(): Boolean {
    val lowered = lowercase()
    return "youtube.com" in lowered || "youtu.be" in lowered
}

fun Article.isDirectPlayableVideo(): Boolean {
    val url = videoUrl?.trim().orEmpty()
    if (url.isBlank()) return false
    val lowered = url.lowercase()
    return lowered.contains(".m3u8") ||
        lowered.endsWith(".mp4") ||
        lowered.endsWith(".webm") ||
        lowered.endsWith(".mov")
}

fun Article.isEmbeddedVideoStory(): Boolean = !videoUrl.isNullOrBlank()

fun Article.isYouTubeVideo(): Boolean = videoUrl?.isYouTubeVideoUrl() == true

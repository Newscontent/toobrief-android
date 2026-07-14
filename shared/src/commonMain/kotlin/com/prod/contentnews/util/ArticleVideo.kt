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

/**
 * Ordered playback sources: self-hosted clip first, then direct publisher stream, then API proxy.
 */
fun Article.heroVideoCandidates(apiBaseUrl: String): List<String> {
    if (mediaType != "video") return emptyList()
    val base = apiBaseUrl.trimEnd('/')
    if (base.isBlank()) return emptyList()

    fun resolveUrl(url: String?): String? {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        return when {
            trimmed.startsWith("https://") || trimmed.startsWith("http://") -> trimmed
            trimmed.startsWith("/") -> "$base$trimmed"
            else -> "$base/$trimmed"
        }
    }

    val proxy = "$base/v1/articles/$id/video"
    val direct = listOfNotNull(
        resolveUrl(hostedVideoUrl),
        resolveUrl(videoUrl?.takeUnless { it.isYouTubeVideoUrl() }),
    ).distinct()

    return (direct + proxy).distinct()
}

fun Article.playbackVideoUrl(apiBaseUrl: String): String? =
    if (isYouTubeVideo()) videoUrl else heroVideoCandidates(apiBaseUrl).firstOrNull()

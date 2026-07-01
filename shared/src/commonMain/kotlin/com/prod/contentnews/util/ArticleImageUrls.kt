package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

fun Article.isMetadataOnly(): Boolean =
    trustSignals.any { signal ->
        signal.label == "Rights" && signal.detail == "MetadataOnly"
    }

/**
 * Direct CDN URL when the API has one; otherwise our backend resolves and proxies the hero image.
 */
fun Article.heroImageModel(apiBaseUrl: String): String? {
    if (!imageUrl.isNullOrBlank()) return imageUrl
    if (isMetadataOnly()) return null
    val base = apiBaseUrl.trimEnd('/')
    if (base.isBlank()) return null
    return "$base/v1/articles/$id/image"
}

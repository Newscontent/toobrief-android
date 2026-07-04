package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

fun Article.isMetadataOnly(): Boolean =
    trustSignals.any { signal ->
        signal.label == "Rights" && signal.detail == "MetadataOnly"
    }

/**
 * Backend proxy resolves OG/full-size images and upgrades common thumbnail URLs.
 */
fun Article.heroImageModel(apiBaseUrl: String): String? {
    if (isMetadataOnly()) return null
    val base = apiBaseUrl.trimEnd('/')
    if (base.isBlank()) return null
    return "$base/v1/articles/$id/image"
}

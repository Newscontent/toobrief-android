package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

fun Article.isMetadataOnly(): Boolean =
    trustSignals.any { signal ->
        signal.label == "Rights" && signal.detail == "MetadataOnly"
    }

/**
 * Ordered image sources: direct publisher media first, then backend resolver proxy.
 */
fun Article.heroImageCandidates(apiBaseUrl: String, widthPx: Int = 720): List<String> {
    if (isMetadataOnly()) return emptyList()
    val base = apiBaseUrl.trimEnd('/')
    if (base.isBlank()) return emptyList()

    val proxy = "$base/v1/articles/$id/image?w=$widthPx"
    val direct = listOfNotNull(
        posterUrl?.takeIf(::isHttpUrl),
        imageUrl?.takeIf(::isHttpUrl),
        thumbnailUrl?.takeIf { isHttpUrl(it) && it != imageUrl },
    ).distinct()

    return (direct + proxy).distinct()
}

/**
 * Backend proxy resolves OG/full-size images and upgrades common thumbnail URLs.
 */
fun Article.heroImageModel(apiBaseUrl: String): String? =
    heroImageCandidates(apiBaseUrl).firstOrNull()

private fun isHttpUrl(url: String): Boolean =
    url.startsWith("https://") || url.startsWith("http://")

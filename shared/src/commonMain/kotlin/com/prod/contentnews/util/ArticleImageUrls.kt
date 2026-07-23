package com.prod.contentnews.util

import androidx.compose.runtime.staticCompositionLocalOf
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

fun Article.isMetadataOnly(): Boolean =
    trustSignals.any { signal ->
        signal.label == "Rights" && signal.detail == "MetadataOnly"
    }

/**
 * Ordered image sources for feed heroes.
 *
 * Publisher URLs first (phone IPs usually work when our server IP is CDN-blocked),
 * then the backend proxy as backup for hosts that only allow server-side fetch.
 * Never invent a proxy-only candidate when the article has no image fields.
 */
fun Article.heroImageCandidates(apiBaseUrl: String, widthPx: Int = 720): List<String> {
    val base = apiBaseUrl.trimEnd('/')
    val proxy = if (base.isNotBlank()) "$base/v1/articles/$id/image?w=$widthPx" else null

    fun isOurProxy(url: String): Boolean {
        if (base.isBlank()) return false
        return url.startsWith(base) && url.contains("/v1/articles/") && url.contains("/image")
    }

    val publisherUrls = listOfNotNull(
        posterUrl?.takeIf(::isHttpUrl),
        imageUrl?.takeIf(::isHttpUrl),
        thumbnailUrl?.takeIf(::isHttpUrl),
    ).filterNot(::isOurProxy).distinct()

    val proxyUrls = buildList {
        imageUrl?.takeIf { isHttpUrl(it) && isOurProxy(it) }?.let(::add)
        proxy?.let(::add)
    }.distinct()

    // No invented proxy URL when the article has no image — keep imageless cards hidden.
    if (publisherUrls.isEmpty() && proxyUrls.isEmpty()) return emptyList()
    return (publisherUrls + proxyUrls).distinct()
}

/**
 * Direct HTTP image URLs only (no proxy) — used to borrow covers from related stories.
 */
fun Article.directImageUrls(): List<String> =
    listOfNotNull(
        posterUrl?.takeIf(::isHttpUrl),
        imageUrl?.takeIf(::isHttpUrl),
        thumbnailUrl?.takeIf { isHttpUrl(it) && it != imageUrl },
    ).distinct()

/**
 * Map of category → up to a few working image URLs from other articles in the feed.
 */
fun buildCategoryImagePool(articles: List<Article>, maxPerCategory: Int = 4): Map<NewsCategory, List<String>> {
    val pool = linkedMapOf<NewsCategory, MutableList<String>>()
    for (article in articles) {
        val urls = article.directImageUrls()
        if (urls.isEmpty()) continue
        val bucket = pool.getOrPut(article.category) { mutableListOf() }
        for (url in urls) {
            if (url !in bucket) {
                bucket += url
                if (bucket.size >= maxPerCategory) break
            }
        }
    }
    return pool
}

/**
 * Own image candidates first; related category covers only after own sources
 * (used by FallbackHeroImage error chain — never shown as primary when own exists).
 */
fun Article.heroImageCandidatesWithRelated(
    apiBaseUrl: String,
    @Suppress("UNUSED_PARAMETER") relatedByCategory: Map<NewsCategory, List<String>>,
    widthPx: Int = 720,
): List<String> {
    // Never borrow another story's photo to fake a hero — only own images.
    return heroImageCandidates(apiBaseUrl, widthPx)
}

/**
 * Backend proxy resolves OG/full-size images and upgrades common thumbnail URLs.
 */
fun Article.heroImageModel(apiBaseUrl: String): String? =
    heroImageCandidates(apiBaseUrl).firstOrNull()

fun isHttpUrl(url: String): Boolean =
    url.startsWith("https://") || url.startsWith("http://")

/** Provided around the feed so heroes can borrow images from same-category stories. */
val LocalCategoryImagePool = staticCompositionLocalOf<Map<NewsCategory, List<String>>> {
    emptyMap()
}

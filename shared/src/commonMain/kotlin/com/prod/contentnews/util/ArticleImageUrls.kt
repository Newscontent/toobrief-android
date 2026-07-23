package com.prod.contentnews.util

import androidx.compose.runtime.staticCompositionLocalOf
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

fun Article.isMetadataOnly(): Boolean =
    trustSignals.any { signal ->
        signal.label == "Rights" && signal.detail == "MetadataOnly"
    }

/** True for placehold.co / logos / icons that must never appear as feed heroes. */
fun isPlaceholderOrGenericImageUrl(url: String): Boolean {
    val lowered = url.trim().lowercase()
    if (lowered.isEmpty()) return true
    if (!isHttpUrl(lowered)) return true
    val hints = listOf(
        "placehold.co",
        "placeholder",
        "via.placeholder",
        "dummyimage",
        "favicon",
        "apple-touch-icon",
        "default-og",
        "default_share",
        "fallback-image",
        "/assets/icons/",
        "/static/icons/",
        "/theme/images/",
    )
    if (hints.any { it in lowered }) return true
    val path = lowered.split("?", limit = 2).first()
    return path.endsWith(".svg") || path.endsWith(".ico") || path.endsWith(".gif")
}

/**
 * Story has a real cover photo the feed is allowed to show.
 * Videos with a playable URL are allowed even without a poster.
 */
fun Article.hasFeedVisual(): Boolean {
    if (mediaType == "video" && !videoUrl.isNullOrBlank()) return true
    return hasRealCoverImage()
}

fun Article.hasRealCoverImage(): Boolean =
    listOfNotNull(posterUrl, imageUrl, thumbnailUrl)
        .any { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) }

/**
 * Ordered image sources for feed heroes.
 *
 * Publisher URLs first (phone IPs usually work when our server IP is CDN-blocked),
 * then the backend proxy as backup. Never invents a proxy when there is no cover.
 */
fun Article.heroImageCandidates(apiBaseUrl: String, widthPx: Int = 720): List<String> {
    val base = apiBaseUrl.trimEnd('/')
    val proxy = if (base.isNotBlank()) "$base/v1/articles/$id/image?w=$widthPx" else null

    fun isOurProxy(url: String): Boolean {
        if (proxy != null && url == proxy) return true
        return url.contains("/v1/articles/") && url.contains("/image")
    }

    val publisherUrls = listOfNotNull(
        posterUrl?.takeIf { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) },
        imageUrl?.takeIf { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) },
        thumbnailUrl?.takeIf {
            isHttpUrl(it) && it != imageUrl && !isPlaceholderOrGenericImageUrl(it)
        },
    ).filterNot(::isOurProxy).distinct()

    if (publisherUrls.isEmpty()) {
        // Allow an already-proxied imageUrl left in old cache, otherwise hide.
        val proxied = listOfNotNull(
            imageUrl?.takeIf { isHttpUrl(it) && isOurProxy(it) },
        )
        return proxied
    }
    return (publisherUrls + listOfNotNull(proxy)).distinct()
}

/**
 * Direct HTTP image URLs only (no proxy) — used to borrow covers from related stories.
 */
fun Article.directImageUrls(): List<String> =
    listOfNotNull(
        posterUrl?.takeIf { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) },
        imageUrl?.takeIf { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) },
        thumbnailUrl?.takeIf {
            isHttpUrl(it) && it != imageUrl && !isPlaceholderOrGenericImageUrl(it)
        },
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

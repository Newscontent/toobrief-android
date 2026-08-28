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
        "emblem_of_india",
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

/** CDNs that block our API proxy — load directly on device with Referer. */
fun isHotlinkProtectedImageUrl(url: String): Boolean {
    val lowered = url.trim().lowercase()
    return lowered.contains("ndtvimg.com")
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
 * Screen-sized API WebP proxy first (small download), then publisher/R2 URLs as
 * fallback when the proxy fails (CDN blocks, cold miss). Never invents a proxy
 * when there is no cover photo to back it.
 */
fun Article.heroImageCandidates(apiBaseUrl: String, widthPx: Int = 720): List<String> {
    val clampedWidth = widthPx.coerceIn(240, 1440)
    val base = apiBaseUrl.trimEnd('/')
    val proxy = if (
        base.isNotBlank() &&
        hasRealCoverImage() &&
        !id.startsWith("rss-")
    ) {
        "$base/v1/articles/$id/image?w=$clampedWidth&fmt=webp"
    } else {
        null
    }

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

    val hotlinkDirect = publisherUrls.filter(::isHotlinkProtectedImageUrl)

    if (publisherUrls.isEmpty()) {
        // Allow an already-proxied imageUrl left in old cache, otherwise hide.
        val proxied = listOfNotNull(
            imageUrl?.takeIf { isHttpUrl(it) && isOurProxy(it) },
            proxy,
        )
        return proxied.distinct()
    }
    // NDTV and similar: publisher CDN blocks server proxy — prefer direct URL first.
    if (hotlinkDirect.isNotEmpty()) {
        return (hotlinkDirect + listOfNotNull(proxy) + publisherUrls).distinct()
    }
    // Proxy first for fast downloads; publisher URLs remain fallbacks.
    return (listOfNotNull(proxy) + publisherUrls).distinct()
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
 * Best small URL for progressive placeholder (thumb before full hero).
 * Prefer a non-proxy publisher URL so the feed is not blank while our
 * image proxy is cold; fall back to the API 320px thumb.
 */
fun Article.heroThumbnailUrl(): String? {
    fun isOurProxy(url: String): Boolean =
        url.contains("/v1/articles/") && url.contains("/image")

    val publisher = listOfNotNull(posterUrl, imageUrl, thumbnailUrl)
        .firstOrNull {
            isHttpUrl(it) &&
                !isPlaceholderOrGenericImageUrl(it) &&
                !isOurProxy(it)
        }
    if (publisher != null) return publisher

    return thumbnailUrl?.takeIf {
        isHttpUrl(it) &&
            !isPlaceholderOrGenericImageUrl(it) &&
            it != imageUrl &&
            it != posterUrl
    }
}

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
fun Article.heroImageModel(apiBaseUrl: String, widthPx: Int = 720): String? =
    heroImageCandidates(apiBaseUrl, widthPx).firstOrNull()

fun isHttpUrl(url: String): Boolean =
    url.startsWith("https://") || url.startsWith("http://")

/** Provided around the feed so heroes can borrow images from same-category stories. */
val LocalCategoryImagePool = staticCompositionLocalOf<Map<NewsCategory, List<String>>> {
    emptyMap()
}

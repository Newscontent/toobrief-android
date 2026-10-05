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

/** CDNs that often block bare fetches — load with Referer on device. */
fun isHotlinkProtectedImageUrl(url: String): Boolean {
    val lowered = url.trim().lowercase()
    return lowered.contains("ndtvimg.com") ||
        lowered.contains("thgim.com") ||
        lowered.contains("images.indianexpress.com") ||
        lowered.contains("images.news18.com")
}

/**
 * Akamai Image Manager query params sometimes 403 for non-browser clients.
 * Keep a bare path as an extra fallback candidate.
 */
fun withoutImageTransformQuery(url: String): String? {
    val trimmed = url.trim()
    if (!isHotlinkProtectedImageUrl(trimmed)) return null
    val bare = trimmed.substringBefore('?')
    return bare.takeIf { it.isNotBlank() && it != trimmed }
}

/**
 * Story has a real cover photo the feed is allowed to show.
 * Videos with a playable URL are allowed even without a poster.
 */
fun Article.hasFeedVisual(): Boolean {
    if (mediaType == "video" && (!videoUrl.isNullOrBlank() || !hostedVideoUrl.isNullOrBlank())) return true
    return hasRealCoverImage()
}

fun Article.hasRealCoverImage(): Boolean =
    listOfNotNull(posterUrl, imageUrl, thumbnailUrl)
        .any { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) }

/**
 * Ordered image sources for feed heroes.
 *
 * Prefer durable CDN (CloudFront) URLs from the API when present — skips the
 * VPS image proxy entirely. Fall back to the sized WebP proxy, then publisher
 * hotlinks (with Referer on device for NDTV/etc.).
 */
fun Article.heroImageCandidates(apiBaseUrl: String, widthPx: Int = 720): List<String> {
    val clampedWidth = widthPx.coerceIn(240, 1440)
    val base = apiBaseUrl.trimEnd('/')
    val proxy = if (base.isNotBlank() && id.isNotBlank() && !id.startsWith("rss-")) {
        "$base/v1/articles/$id/image?w=$clampedWidth&fmt=webp"
    } else {
        null
    }

    fun isOurProxy(url: String): Boolean {
        if (proxy != null && url == proxy) return true
        return url.contains("/v1/articles/") && url.contains("/image")
    }

    fun isOurCdn(url: String): Boolean {
        val lowered = url.lowercase()
        return lowered.contains("cloudfront.net") ||
            lowered.contains("cdn.toobrief.com") ||
            "/heroes/" in lowered
    }

    val publisherUrls = listOfNotNull(
        posterUrl?.takeIf { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) },
        imageUrl?.takeIf { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) },
        thumbnailUrl?.takeIf {
            isHttpUrl(it) && it != imageUrl && !isPlaceholderOrGenericImageUrl(it)
        },
    ).filterNot(::isOurProxy).distinct()

    val cdnUrls = publisherUrls.filter(::isOurCdn)
    val publisherWithBare = buildList {
        for (url in publisherUrls) {
            add(url)
            withoutImageTransformQuery(url)?.let { add(it) }
        }
    }.distinct()

    val hotlinkDirect = publisherWithBare.filter(::isHotlinkProtectedImageUrl)

    // Fast path: our CloudFront/S3 heroes only — skip publisher/proxy thrash on weak nets.
    if (cdnUrls.isNotEmpty()) {
        return cdnUrls.distinct()
    }

    if (publisherWithBare.isEmpty()) {
        val proxied = listOfNotNull(
            imageUrl?.takeIf { isHttpUrl(it) && isOurProxy(it) },
            proxy,
        )
        return proxied.distinct()
    }
    // NDTV / hotlink CDNs: try publisher URL first (phone + Referer via
    // rememberHeroImageRequest), then TooBrief proxy (bytes or category art).
    if (hotlinkDirect.isNotEmpty()) {
        return (hotlinkDirect + listOfNotNull(proxy) + publisherWithBare).distinct()
    }
    // Proxy first when no CDN mirror; publisher URLs remain fallbacks.
    return (listOfNotNull(proxy) + publisherWithBare).distinct()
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
 * Prefer our CDN hero, then a non-proxy publisher URL, then API 320px thumb.
 */
fun Article.heroThumbnailUrl(apiBaseUrl: String = ""): String? {
    fun isOurProxy(url: String): Boolean =
        url.contains("/v1/articles/") && url.contains("/image")

    fun isOurCdn(url: String): Boolean {
        val lowered = url.lowercase()
        return lowered.contains("cloudfront.net") ||
            lowered.contains("cdn.toobrief.com") ||
            "/heroes/" in lowered
    }

    val cdn = listOfNotNull(imageUrl, thumbnailUrl, posterUrl)
        .firstOrNull {
            isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) && isOurCdn(it)
        }
    if (cdn != null) return cdn

    val publisher = listOfNotNull(posterUrl, imageUrl, thumbnailUrl)
        .firstOrNull {
            isHttpUrl(it) &&
                !isPlaceholderOrGenericImageUrl(it) &&
                !isOurProxy(it)
        }
    if (publisher != null) return publisher

    val thumb = thumbnailUrl?.takeIf {
        isHttpUrl(it) &&
            !isPlaceholderOrGenericImageUrl(it) &&
            it != imageUrl &&
            it != posterUrl
    }
    if (thumb != null) return thumb

    val base = apiBaseUrl.trimEnd('/')
    if (base.isNotBlank() && id.isNotBlank() && !id.startsWith("rss-")) {
        return "$base/v1/articles/$id/image?w=320&fmt=webp"
    }
    return null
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
 * Own image candidates first; same-category covers only after own sources fail
 * (never shown as primary when the story has its own photo).
 */
fun Article.heroImageCandidatesWithRelated(
    apiBaseUrl: String,
    relatedByCategory: Map<NewsCategory, List<String>>,
    widthPx: Int = 720,
): List<String> {
    val own = heroImageCandidates(apiBaseUrl, widthPx)
    val related = relatedByCategory[category]
        .orEmpty()
        .asSequence()
        .filter { isHttpUrl(it) && !isPlaceholderOrGenericImageUrl(it) && it !in own }
        .take(2)
        .toList()
    return (own + related).distinct()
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

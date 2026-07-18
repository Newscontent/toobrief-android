package com.prod.contentnews.util

import androidx.compose.runtime.staticCompositionLocalOf
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

fun Article.isMetadataOnly(): Boolean =
    trustSignals.any { signal ->
        signal.label == "Rights" && signal.detail == "MetadataOnly"
    }

/**
 * Ordered image sources: backend proxy first (sends Referer), then direct publisher media.
 * MetadataOnly articles still show images when URLs exist.
 */
fun Article.heroImageCandidates(apiBaseUrl: String, widthPx: Int = 720): List<String> {
    val base = apiBaseUrl.trimEnd('/')
    val direct = listOfNotNull(
        posterUrl?.takeIf(::isHttpUrl),
        imageUrl?.takeIf(::isHttpUrl),
        thumbnailUrl?.takeIf { isHttpUrl(it) && it != imageUrl },
    ).distinct()

    if (base.isBlank()) return direct

    val proxy = "$base/v1/articles/$id/image?w=$widthPx"
    // Prefer proxy for hotlink-prone publishers; still allow direct as fallback.
    return (listOf(proxy) + direct).distinct()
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
 * Own candidates first when present; if this story has no image, prefer covers
 * from other same-category (then any) feed stories before proxy / placeholder.
 */
fun Article.heroImageCandidatesWithRelated(
    apiBaseUrl: String,
    relatedByCategory: Map<NewsCategory, List<String>>,
    widthPx: Int = 720,
): List<String> {
    val ownDirect = directImageUrls()
    val sameCategory = relatedByCategory[category].orEmpty()
    val pool = if (sameCategory.isNotEmpty()) {
        sameCategory
    } else {
        relatedByCategory.values.flatten().distinct()
    }
    val related = pool.filter { it !in ownDirect }.take(3)
    val own = heroImageCandidates(apiBaseUrl, widthPx)
    return if (ownDirect.isEmpty()) {
        (related + own).distinct()
    } else {
        (own + related).distinct()
    }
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

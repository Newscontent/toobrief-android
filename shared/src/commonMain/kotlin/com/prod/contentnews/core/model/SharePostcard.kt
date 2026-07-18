package com.prod.contentnews.core.model

/**
 * In-feed share postcard creative (Inshorts-style interstitial).
 * Image is designed outside the app; CTA uses [shareText] + [shareUrl].
 */
data class SharePostcard(
    val id: String,
    val title: String,
    val imageUrl: String,
    val shareText: String,
    val ctaLabel: String = "Share App",
    val insertEveryN: Int = 8,
    val shareUrl: String,
)

sealed class FeedPage {
    data class Story(val article: Article) : FeedPage()
    data class Postcard(val postcard: SharePostcard) : FeedPage()
}

fun buildFeedPages(
    articles: List<Article>,
    postcard: SharePostcard?,
): List<FeedPage> {
    if (articles.isEmpty()) return emptyList()
    if (postcard == null) {
        return articles.map { FeedPage.Story(it) }
    }
    val every = postcard.insertEveryN.coerceIn(1, 50)
    val pages = ArrayList<FeedPage>(articles.size + articles.size / every + 1)
    articles.forEachIndexed { index, article ->
        pages.add(FeedPage.Story(article))
        if ((index + 1) % every == 0) {
            pages.add(FeedPage.Postcard(postcard))
        }
    }
    return pages
}

fun FeedPage.stableKey(): String = when (this) {
    is FeedPage.Story -> "story:${article.id}"
    is FeedPage.Postcard -> "postcard:${postcard.id}"
}

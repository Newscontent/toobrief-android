package com.prod.contentnews.core.model

/**
 * In-feed share postcard / Unfold creative (TooBrief interstitial).
 */
data class UnfoldSlide(
    val headline: String,
    val body: String,
    val imageUrl: String = "",
    val label: String = "SIGNAL",
)

data class SharePostcard(
    val id: String,
    val title: String,
    val imageUrl: String,
    val shareText: String,
    val ctaLabel: String = "Share App",
    val insertEveryN: Int = 35,
    val shareUrl: String,
    /** share | unfold */
    val postcardType: String = "share",
    val slides: List<UnfoldSlide> = emptyList(),
) {
    val isUnfold: Boolean
        get() = postcardType.equals("unfold", ignoreCase = true) && slides.size >= 2
}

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
    val every = postcard.insertEveryN.coerceIn(1, 60)
    // Cap Unfold density: at most one interstitial per 20 feed pages.
    val maxInserts = if (postcard.isUnfold) {
        (articles.size / 20).coerceAtLeast(1)
    } else {
        Int.MAX_VALUE
    }
    val pages = ArrayList<FeedPage>(articles.size + articles.size / every + 1)
    var inserts = 0
    articles.forEachIndexed { index, article ->
        pages.add(FeedPage.Story(article))
        val afterFirstThree = index + 1 >= 3
        if (afterFirstThree && (index + 1) % every == 0 && inserts < maxInserts) {
            pages.add(FeedPage.Postcard(postcard))
            inserts += 1
        }
    }
    return pages
}

fun FeedPage.stableKey(): String = when (this) {
    is FeedPage.Story -> "story:${article.id}"
    is FeedPage.Postcard -> "postcard:${postcard.id}"
}

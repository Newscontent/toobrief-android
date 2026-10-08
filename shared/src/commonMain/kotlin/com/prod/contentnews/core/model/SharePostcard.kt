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
    data class Postcard(val postcard: SharePostcard, val afterArticleId: String? = null) : FeedPage()
    /** Soft separator after latest unread — more stories continue after this page. */
    data object CaughtUp : FeedPage()
}

fun buildFeedPages(
    articles: List<Article>,
    postcard: SharePostcard?,
    /** Insert "You're caught up" before this index (stories already built as pages). Null = none. */
    caughtUpBeforeIndex: Int? = null,
): List<FeedPage> {
    if (articles.isEmpty()) return emptyList()
    if (postcard == null) {
        val pages: MutableList<FeedPage> = articles.map { FeedPage.Story(it) }.toMutableList()
        val cut = caughtUpBeforeIndex
        if (cut != null && cut in 0..pages.size) {
            pages.add(cut, FeedPage.CaughtUp)
        }
        return pages
    }
    val every = postcard.insertEveryN.coerceIn(1, 60)
    // Cap Unfold density: at most one interstitial per 20 feed pages.
    val maxInserts = if (postcard.isUnfold) {
        (articles.size / 20).coerceAtLeast(1)
    } else {
        Int.MAX_VALUE
    }
    val pages = ArrayList<FeedPage>(articles.size + articles.size / every + 2)
    var inserts = 0
    var storyOrdinal = 0
    articles.forEachIndexed { index, article ->
        if (caughtUpBeforeIndex != null && storyOrdinal == caughtUpBeforeIndex) {
            pages.add(FeedPage.CaughtUp)
        }
        pages.add(FeedPage.Story(article))
        storyOrdinal += 1
        val afterFirstThree = index + 1 >= 3
        if (afterFirstThree && (index + 1) % every == 0 && inserts < maxInserts) {
            pages.add(FeedPage.Postcard(postcard, afterArticleId = article.id))
            inserts += 1
        }
    }
    if (caughtUpBeforeIndex != null && caughtUpBeforeIndex >= storyOrdinal) {
        pages.add(FeedPage.CaughtUp)
    }
    return pages
}

fun FeedPage.stableKey(): String = when (this) {
    is FeedPage.Story -> "story:${article.id}"
    is FeedPage.Postcard -> "postcard:${postcard.id}:${afterArticleId ?: "standalone"}"
    is FeedPage.CaughtUp -> "caught-up"
}

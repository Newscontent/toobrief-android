package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.NewsCategory

internal fun filterArticlesByTopic(articles: List<Article>, topic: String): List<Article> {
    // Product rule: only show cards with a real hero image (no imageless placeholders).
    val withHero = articles.filter { article ->
        !article.imageUrl.isNullOrBlank() || !article.posterUrl.isNullOrBlank()
    }
    if (topic == FeedHub.ALL_LABEL || topic == "My Feed") return withHero
    if (topic == FeedHub.VIDEOS_LABEL || topic == "Videos") {
        return withHero.filter { article ->
            article.mediaType == "video" && !article.videoUrl.isNullOrBlank()
        }
    }
    val categories = topicCategories(topic)
    if (categories.isEmpty()) return emptyList()
    return withHero.filter { article -> article.category in categories }
}

/** Server feed query for the selected hub strip label. */
internal fun feedQueryForTopic(topic: String): FeedQuery {
    if (topic == FeedHub.VIDEOS_LABEL || topic == "Videos") {
        return FeedQuery(contentType = "video")
    }
    if (topic == FeedHub.ALL_LABEL || topic == "My Feed") {
        return FeedQuery(contentType = "image")
    }
    val categories = topicCategories(topic)
    return FeedQuery(
        categories = categories.joinToString(",") { it.name },
        contentType = "image",
    )
}

internal fun topicCategories(topic: String): Set<NewsCategory> {
    FeedHub.fromDisplayName(topic)?.let { return it.categories }
    return when (topic) {
        "AI" -> setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.MachineLearning,
            NewsCategory.OpenAI,
            NewsCategory.Anthropic,
            NewsCategory.Meta,
            NewsCategory.Google,
        )
        "Tech" -> setOf(
            NewsCategory.Technology,
            NewsCategory.Android,
            NewsCategory.Apple,
            NewsCategory.Microsoft,
            NewsCategory.Cloud,
            NewsCategory.Programming,
            NewsCategory.Cybersecurity,
            NewsCategory.DeveloperTools,
            NewsCategory.OpenSource,
            NewsCategory.Nvidia,
        )
        "Startups" -> setOf(NewsCategory.Startups, NewsCategory.Business)
        "Layoffs" -> setOf(NewsCategory.Layoffs, NewsCategory.RemoteWork)
        "Sports" -> setOf(NewsCategory.Sports)
        "Bollywood" -> setOf(NewsCategory.Bollywood)
        "Hollywood" -> setOf(NewsCategory.Entertainment)
        "Agriculture" -> setOf(NewsCategory.Agriculture)
        "Finance" -> setOf(NewsCategory.Finance, NewsCategory.Business)
        "Schemes" -> setOf(NewsCategory.GovernmentSchemes)
        "Jobs" -> setOf(NewsCategory.Jobs, NewsCategory.Hiring, NewsCategory.RemoteWork, NewsCategory.Layoffs)
        "Science" -> setOf(NewsCategory.Science, NewsCategory.Space)
        "Space" -> setOf(NewsCategory.Space)
        "World" -> setOf(NewsCategory.WorldNews, NewsCategory.GovernmentPolicies)
        "India" -> setOf(
            NewsCategory.DistrictNews,
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
            NewsCategory.Education,
        )
        else -> NewsCategory.entries.firstOrNull { it.displayName.equals(topic, ignoreCase = true) }
            ?.let { setOf(it) }
            .orEmpty()
    }
}

internal val allFeedTopicLabels: List<String> = buildList {
    add(FeedHub.ALL_LABEL)
    addAll(FeedHub.entries.map { it.displayName })
    add(FeedHub.VIDEOS_LABEL)
}

/** Personalized strip: All + Daily Ritual + selected hubs + Videos (+ More for full list). */
internal fun buildFeedTopicLabels(favoriteTopics: Set<String>, showAllTopics: Boolean): List<String> {
    if (showAllTopics) {
        return buildList {
            add(FeedHub.ALL_LABEL)
            add(FeedHub.DailyRitual.displayName)
            addAll(FeedHub.entries.filter { it != FeedHub.DailyRitual }.map { it.displayName })
            add(FeedHub.VIDEOS_LABEL)
        }
    }
    val labels = FeedHub.stripLabelsForFeed(favoriteTopics)
    val hubCount = labels.count {
        it != FeedHub.ALL_LABEL && it != FeedHub.VIDEOS_LABEL && it != FeedHub.DailyRitual.displayName
    }
    val otherHubs = FeedHub.entries.count { it != FeedHub.DailyRitual }
    return if (hubCount < otherHubs) labels + "More" else labels
}

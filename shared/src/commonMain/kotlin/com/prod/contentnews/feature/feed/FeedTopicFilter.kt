package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.NewsCategory

internal fun isForYouHomeTopic(topic: String): Boolean =
    topic == FeedHub.FOR_YOU_LABEL ||
        topic == FeedHub.ALL_LABEL ||
        topic == "My Feed"

internal fun filterArticlesByTopic(articles: List<Article>, topic: String): List<Article> {
    // Product rule: only show cards with a real hero image (no imageless placeholders).
    val withHero = articles.filter { article ->
        !article.imageUrl.isNullOrBlank() || !article.posterUrl.isNullOrBlank()
    }
    if (isForYouHomeTopic(topic)) return withHero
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
    if (isForYouHomeTopic(topic)) {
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

/** Hubs shown in the feed strip / onboarding (excludes pinned Mind Fuel and removed New AI Models). */
internal val stripVisibleHubs: List<FeedHub> = FeedHub.entries.filter {
    it != FeedHub.DailyRitual && it != FeedHub.NewAiModels
}

internal val allFeedTopicLabels: List<String> = buildList {
    add(FeedHub.FOR_YOU_LABEL)
    add(FeedHub.DailyRitual.displayName)
    addAll(stripVisibleHubs.map { it.displayName })
}

/** Personalized strip: For You + Daily Ritual + selected hubs (+ More for full list). */
internal fun buildFeedTopicLabels(favoriteTopics: Set<String>, showAllTopics: Boolean): List<String> {
    if (showAllTopics) {
        return allFeedTopicLabels
    }
    val labels = FeedHub.stripLabelsForFeed(favoriteTopics)
        .filter { it != FeedHub.NewAiModels.displayName && it != FeedHub.VIDEOS_LABEL }
    val hubCount = labels.count {
        !isForYouHomeTopic(it) && it != FeedHub.DailyRitual.displayName
    }
    return if (hubCount < stripVisibleHubs.size) labels + "More" else labels
}

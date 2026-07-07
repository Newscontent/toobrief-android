package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

internal fun filterArticlesByTopic(articles: List<Article>, topic: String): List<Article> {
    if (topic == "My Feed") return articles
    if (topic == "Videos") {
        return articles.filter { article ->
            article.mediaType == "video" && !article.videoUrl.isNullOrBlank()
        }
    }
    val categories = topicCategories(topic)
    if (categories.isEmpty()) return articles
    return articles.filter { article -> article.category in categories }
}

private fun topicCategories(topic: String): Set<NewsCategory> =
    when (topic) {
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
        else -> emptySet()
    }

internal val allFeedTopicLabels: List<String> = listOf(
    "My Feed",
    "AI",
    "Tech",
    "Startups",
    "Layoffs",
    "Sports",
    "Bollywood",
    "Hollywood",
    "Agriculture",
    "Finance",
    "Schemes",
    "Jobs",
    "Videos",
)

/** Personalized strip: My Feed + up to 7 favorite topics + Videos (+ More if many favorites). */
internal fun buildFeedTopicLabels(favoriteTopics: Set<String>, showAllTopics: Boolean): List<String> {
    if (showAllTopics) return allFeedTopicLabels
    val defaults = listOf("Tech", "Sports", "Bollywood", "Finance", "AI")
    val picks = favoriteTopics.filter { it != "My Feed" }.take(7)
    val topics = if (picks.size >= 3) picks else defaults
    return buildList {
        add("My Feed")
        addAll(topics)
        add("Videos")
        if (favoriteTopics.size > 7) add("More")
    }
}

/** @deprecated Use [buildFeedTopicLabels] with preferences. */
internal val feedTopicLabels: List<String> = allFeedTopicLabels

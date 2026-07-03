package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

internal fun filterArticlesByTopic(articles: List<Article>, topic: String): List<Article> {
    if (topic == "My Feed") return articles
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

internal val feedTopicLabels: List<String> = listOf(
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
)

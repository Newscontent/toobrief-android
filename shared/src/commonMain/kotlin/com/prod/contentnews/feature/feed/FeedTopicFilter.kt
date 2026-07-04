package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.UserNewsPreferences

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
        "Space" -> setOf(NewsCategory.Space)
        "Science" -> setOf(NewsCategory.Science)
        else -> emptySet()
    }

/** Maps a [NewsCategory] to the display label used in the topic strip. */
private fun NewsCategory.toTopicLabel(): String? = when (this) {
    NewsCategory.ArtificialIntelligence, NewsCategory.MachineLearning,
    NewsCategory.OpenAI, NewsCategory.Anthropic, NewsCategory.Google,
    NewsCategory.Meta -> "AI"

    NewsCategory.Technology, NewsCategory.Android, NewsCategory.Apple,
    NewsCategory.Microsoft, NewsCategory.Cloud, NewsCategory.Programming,
    NewsCategory.Cybersecurity, NewsCategory.DeveloperTools,
    NewsCategory.OpenSource, NewsCategory.Nvidia -> "Tech"

    NewsCategory.Startups, NewsCategory.Business -> "Startups"
    NewsCategory.Layoffs, NewsCategory.RemoteWork -> "Layoffs"
    NewsCategory.Sports -> "Sports"
    NewsCategory.Bollywood -> "Bollywood"
    NewsCategory.Entertainment -> "Hollywood"
    NewsCategory.Agriculture -> "Agriculture"
    NewsCategory.Finance -> "Finance"
    NewsCategory.GovernmentSchemes -> "Schemes"
    NewsCategory.Jobs, NewsCategory.Hiring, NewsCategory.LocalJobs -> "Jobs"
    NewsCategory.Space -> "Space"
    NewsCategory.Science -> "Science"
    else -> null
}

/**
 * Builds the topic strip dynamically:
 * 1. "My Feed" is always first.
 * 2. Favourite topics (from user prefs) appear next, pinned.
 * 3. Topics present in the current article set follow, ordered by article count.
 * 4. Topics whose underlying categories are all hidden are excluded.
 */
internal fun buildDynamicTopicLabels(
    articles: List<Article>,
    preferences: UserNewsPreferences,
): List<String> {
    val hiddenCategories = preferences.hiddenCategories
    val favourites = preferences.favoriteTopics

    // Derive which topic labels actually have articles (after hidden-category filter)
    val availableTopics = articles
        .filter { it.category !in hiddenCategories }
        .mapNotNull { it.category.toTopicLabel() }
        .groupingBy { it }
        .eachCount()
        .filterValues { count -> count > 0 }
        .keys

    val pinned = favourites.filter { it in availableTopics }
    val remaining = availableTopics
        .filter { it !in pinned }
        .sortedByDescending { topic ->
            articles.count { article ->
                article.category !in hiddenCategories &&
                    article.category.toTopicLabel() == topic
            }
        }

    return buildList {
        add("My Feed")
        addAll(pinned)
        addAll(remaining)
    }
}

/** Fallback static list used before any articles load. */
internal val defaultTopicLabels: List<String> = listOf(
    "My Feed", "AI", "Tech", "Startups", "Layoffs",
    "Sports", "Bollywood", "Hollywood", "Agriculture", "Finance", "Schemes", "Jobs",
)

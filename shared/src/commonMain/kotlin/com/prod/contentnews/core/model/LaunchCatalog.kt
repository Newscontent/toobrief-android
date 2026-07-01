package com.prod.contentnews.core.model

/**
 * Categories backed by production RSS feeds in backend/api/ingest.py.
 * Other [NewsCategory] values are reserved for future sources.
 */
object LaunchCatalog {
    val supportedCategories: List<NewsCategory> = listOf(
        NewsCategory.Android,
        NewsCategory.Apple,
        NewsCategory.Microsoft,
        NewsCategory.ArtificialIntelligence,
        NewsCategory.OpenSource,
        NewsCategory.Cybersecurity,
        NewsCategory.Programming,
        NewsCategory.DeveloperTools,
        NewsCategory.Cloud,
        NewsCategory.Nvidia,
        NewsCategory.Technology,
        NewsCategory.Startups,
        NewsCategory.OpenAI,
        NewsCategory.Anthropic,
        NewsCategory.Meta,
        NewsCategory.Google,
    )
}

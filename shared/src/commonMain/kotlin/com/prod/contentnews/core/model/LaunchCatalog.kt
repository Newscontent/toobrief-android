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
        NewsCategory.MachineLearning,
        NewsCategory.OpenSource,
        NewsCategory.Cybersecurity,
        NewsCategory.Programming,
        NewsCategory.DeveloperTools,
        NewsCategory.Cloud,
        NewsCategory.Nvidia,
        NewsCategory.Technology,
        NewsCategory.Startups,
        NewsCategory.Business,
        NewsCategory.Jobs,
        NewsCategory.Hiring,
        NewsCategory.Layoffs,
        NewsCategory.RemoteWork,
        NewsCategory.Science,
        NewsCategory.Space,
        NewsCategory.Sports,
        NewsCategory.Bollywood,
        NewsCategory.Entertainment,
        NewsCategory.Agriculture,
        NewsCategory.GovernmentSchemes,
        NewsCategory.Finance,
        NewsCategory.DistrictNews,
        NewsCategory.OpenAI,
        NewsCategory.Anthropic,
        NewsCategory.Meta,
        NewsCategory.Google,
        NewsCategory.Gadgets,
        NewsCategory.FinTech,
        NewsCategory.Industry,
        NewsCategory.Automotive,
        NewsCategory.Internet,
        NewsCategory.Telecom,
        NewsCategory.HealthTech,
        NewsCategory.AiPolicy,
        NewsCategory.IndiaTech,
        NewsCategory.Robotics,
        NewsCategory.Climate,
        NewsCategory.WorldNews,
    )

    val localPriorityCategories: List<NewsCategory> = listOf(
        NewsCategory.Agriculture,
        NewsCategory.GovernmentSchemes,
        NewsCategory.Finance,
        NewsCategory.DistrictNews,
        NewsCategory.Sports,
        NewsCategory.Bollywood,
        NewsCategory.Entertainment,
    )
}

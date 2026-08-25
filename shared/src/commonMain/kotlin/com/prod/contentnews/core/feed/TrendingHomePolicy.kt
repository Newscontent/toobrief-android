package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.UserNewsPreferences

/**
 * Home Trending prefers India politics + local/hyperlocal + entertainment,
 * and never shows tech (that belongs in Technology hubs).
 *
 * Non-tech stories are still allowed as fill so Trending is never blank when
 * inventory is thin.
 */
object TrendingHomePolicy {
    val techCategories: Set<NewsCategory> = setOf(
        NewsCategory.ArtificialIntelligence,
        NewsCategory.MachineLearning,
        NewsCategory.Programming,
        NewsCategory.Cybersecurity,
        NewsCategory.Cloud,
        NewsCategory.Startups,
        NewsCategory.Technology,
        NewsCategory.OpenSource,
        NewsCategory.DeveloperTools,
        NewsCategory.Android,
        NewsCategory.Apple,
        NewsCategory.Microsoft,
        NewsCategory.Google,
        NewsCategory.OpenAI,
        NewsCategory.Anthropic,
        NewsCategory.Meta,
        NewsCategory.Nvidia,
        NewsCategory.Semiconductors,
        NewsCategory.Robotics,
        NewsCategory.Gadgets,
        NewsCategory.Telecom,
        NewsCategory.Internet,
        NewsCategory.FinTech,
        NewsCategory.HealthTech,
        NewsCategory.IndiaTech,
        NewsCategory.Automotive,
    )

    val politicsCategories: Set<NewsCategory> = setOf(
        NewsCategory.GovernmentPolicies,
        NewsCategory.GovernmentSchemes,
        NewsCategory.AiPolicy,
    )

    val entertainmentCategories: Set<NewsCategory> = setOf(
        NewsCategory.Entertainment,
        NewsCategory.Bollywood,
        NewsCategory.Gaming,
    )

    val localCivicCategories: Set<NewsCategory> = setOf(
        NewsCategory.DistrictNews,
        NewsCategory.LocalJobs,
        NewsCategory.Weather,
        NewsCategory.Agriculture,
        NewsCategory.Transport,
        NewsCategory.MandiPrices,
        NewsCategory.WomenSafety,
        NewsCategory.Education,
        NewsCategory.Healthcare,
    )

    fun isTechCategory(category: NewsCategory): Boolean = category in techCategories

    fun isEntertainment(category: NewsCategory): Boolean = category in entertainmentCategories

    fun isPolitics(category: NewsCategory): Boolean = category in politicsCategories

    fun isPreferredTrendingBand(article: Article): Boolean {
        if (isTechCategory(article.category)) return false
        if (article.geoScope == GeoScope.Hyperlocal || article.geoScope == GeoScope.Local) {
            return true
        }
        if (isEntertainment(article.category) || isPolitics(article.category)) return true
        if (article.category in localCivicCategories) return true
        return false
    }

    /** Hard rule: keep tech out of Trending; allow all other stories. */
    fun belongsInTrendingHome(
        article: Article,
        preferences: UserNewsPreferences,
    ): Boolean {
        // preferences kept for call-site compatibility / future geo tweaks
        @Suppress("UNUSED_PARAMETER")
        val ignored = preferences
        return !isTechCategory(article.category)
    }

    fun filterForTrendingHome(
        articles: List<Article>,
        preferences: UserNewsPreferences,
    ): List<Article> = articles.filter { belongsInTrendingHome(it, preferences) }
}

package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.feed.ExamCurrentAffairsPolicy
import com.prod.contentnews.core.feed.TrendingHomePolicy
import com.prod.contentnews.core.feed.resolvedAgainst
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.DiscoverCategory
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.interleaveViralAndTechVideos
import com.prod.contentnews.util.hasFeedVisual

internal fun isTrendingHomeTopic(topic: String): Boolean =
    topic == FeedHub.TRENDING_LABEL ||
        topic == FeedHub.ALL_LABEL ||
        topic.equals("Mix", ignoreCase = true) ||
        topic.equals("For You", ignoreCase = true) ||
        topic.equals("Today", ignoreCase = true) ||
        topic == "My Feed"

/** @deprecated Use [isTrendingHomeTopic]. */
internal fun isForYouHomeTopic(topic: String): Boolean = isTrendingHomeTopic(topic)

internal fun isExamCurrentAffairsTopic(topic: String): Boolean =
    topic.equals(FeedHub.ExamAndCurrentAffairs.displayName, ignoreCase = true) ||
        topic.equals("Exam", ignoreCase = true) ||
        topic.equals("Current Affairs", ignoreCase = true)

internal fun filterArticlesByTopic(
    articles: List<Article>,
    topic: String,
    preferences: UserNewsPreferences? = null,
): List<Article> {
    // Product rule: only show cards with a real hero image (no imageless placeholders).
    val withHero = articles.filter { article -> article.hasFeedVisual() }
    if (isTrendingHomeTopic(topic)) {
        val prefs = preferences ?: UserNewsPreferences()
        return withHero.filter { article ->
            article.mediaType != "video" &&
                TrendingHomePolicy.belongsInTrendingHome(article, prefs)
        }
    }
    if (topic == FeedHub.VIDEOS_LABEL || topic == "Videos") {
        // Room display: trust API-sourced clips (server already filtered). Keep a light
        // gate for RSS leftovers — mediaType + playable URL only, not headline heuristics.
        return interleaveViralAndTechVideos(
            withHero.filter { article ->
                article.mediaType == "video" && (!article.videoUrl.isNullOrBlank() || !article.hostedVideoUrl.isNullOrBlank())
            },
        )
    }
    if (topic.equals(FeedHub.TRENDING_AI_LABEL, ignoreCase = true) ||
        topic.equals("Trending Tech AI", ignoreCase = true) ||
        topic.equals("AI Pulse", ignoreCase = true)
    ) {
        return withHero.filter { article ->
            article.mediaType != "video" &&
                article.category in FeedHub.trendingAiCategories
        }
    }
    if (topic == FeedHub.DailyRitual.displayName) {
        return withHero.filter(com.prod.contentnews.core.feed.MindFuelPolicy::belongs)
    }
    if (isExamCurrentAffairsTopic(topic)) {
        return ExamCurrentAffairsPolicy.filterForExamHub(withHero)
    }
    val categories = topicCategories(topic)
    if (categories.isEmpty()) return emptyList()
    if (topic == FeedHub.Technology.displayName) {
        return withHero.filter { article ->
            article.mediaType != "video" &&
                TrendingHomePolicy.isTechCategory(article.category)
        }
    }
    if (topic == FeedHub.Local.displayName) {
        val resolved = if (preferences != null) {
            withHero.map { it.resolvedAgainst(preferences) }
        } else {
            withHero
        }
        val userCity = preferences?.city?.trim().orEmpty()
        val userState = preferences?.state?.trim().orEmpty()
        val nearby = resolved.filter { article ->
            article.mediaType != "video" &&
                (article.geoScope == GeoScope.Hyperlocal || article.geoScope == GeoScope.Local)
        }
        val placeMatched = if (userCity.isNotBlank() || userState.isNotBlank()) {
            nearby.filter { article ->
                (userCity.isNotBlank() &&
                    article.geoCity?.equals(userCity, ignoreCase = true) == true) ||
                    (userState.isNotBlank() &&
                        article.geoState?.equals(userState, ignoreCase = true) == true) ||
                    article.geoScope == GeoScope.Hyperlocal ||
                    article.geoScope == GeoScope.Local
            }.sortedByDescending { article ->
                when {
                    userCity.isNotBlank() &&
                        article.geoCity?.equals(userCity, ignoreCase = true) == true -> 3
                    article.geoScope == GeoScope.Hyperlocal -> 2
                    userState.isNotBlank() &&
                        article.geoState?.equals(userState, ignoreCase = true) == true -> 1
                    else -> 0
                }
            }
        } else {
            nearby
        }
        return placeMatched.ifEmpty {
            resolved.filter { article ->
                article.category in categories && article.geoScope != GeoScope.World
            }
        }
    }
    return withHero.filter { article ->
        if (article.mediaType == "video") return@filter false
        when (topic) {
            FeedHub.India.displayName ->
                (article.geoScope == GeoScope.National && article.countryCode == "in") ||
                    article.category in categories
            FeedHub.World.displayName ->
                article.geoScope == GeoScope.World || article.category in categories
            FeedHub.EntertainmentNews.displayName,
            FeedHub.ENTERTAINMENT_LABEL,
            -> TrendingHomePolicy.isEntertainment(article.category)
            FeedHub.PoliticsNews.displayName,
            FeedHub.POLITICS_LABEL,
            -> TrendingHomePolicy.isPolitics(article.category)
            FeedHub.JobsAndCareers.displayName -> article.category in categories
            else -> article.category in categories
        }
    }
}

/** Server feed query for the selected hub strip label. */
internal fun feedQueryForTopic(topic: String): FeedQuery {
    if (topic == FeedHub.VIDEOS_LABEL || topic == "Videos") {
        return FeedQuery(contentType = "video")
    }
    if (topic.equals(FeedHub.TRENDING_AI_LABEL, ignoreCase = true) ||
        topic.equals("Trending Tech AI", ignoreCase = true) ||
        topic.equals("AI Pulse", ignoreCase = true)
    ) {
        return FeedQuery(
            categories = FeedHub.trendingAiCategories.joinToString(",") { it.name },
            contentType = "image",
        )
    }
    if (isTrendingHomeTopic(topic)) {
        return FeedQuery(contentType = "image")
    }
    if (isExamCurrentAffairsTopic(topic)) {
        return FeedQuery(
            categories = ExamCurrentAffairsPolicy.primaryCategories.joinToString(",") { it.name },
            contentType = "image",
        )
    }
    if (topic.equals(FeedHub.TECH_AND_AI_LABEL, ignoreCase = true) ||
        topic.equals("Technology and AI", ignoreCase = true)
    ) {
        return FeedQuery(
            categories = FeedHub.techAndAiCategories.joinToString(",") { it.name },
            contentType = "image",
        )
    }
    mediastackFeedCategories(topic)?.let { categories ->
        return FeedQuery(
            categories = categories.joinToString(",") { it.name },
            contentType = "image",
        )
    }
    FeedHub.fromDisplayName(topic)?.let { hub ->
        return FeedQuery(
            categories = hub.categories.joinToString(",") { it.name },
            contentType = "image",
        )
    }
    DiscoverCategory.fromLabel(topic)?.let { discover ->
        return FeedQuery(
            categories = discover.feedCategoryParam,
            contentType = "image",
        )
    }
    val categories = topicCategories(topic)
    return FeedQuery(
        categories = categories.joinToString(",") { it.name },
        contentType = "image",
    )
}

/** Mediastack chip → TooBrief [NewsCategory] set used for API filter + local filter. */
internal fun mediastackFeedCategories(topic: String): Set<NewsCategory>? = when {
    topic.equals(FeedHub.GENERAL_LABEL, ignoreCase = true) -> setOf(NewsCategory.DistrictNews)
    topic.equals(FeedHub.BUSINESS_LABEL, ignoreCase = true) -> setOf(NewsCategory.Business)
    // Prefer full hub sets so one soft fetch fills the strip (not a single sparse category).
    topic.equals(FeedHub.ENTERTAINMENT_LABEL, ignoreCase = true) ->
        TrendingHomePolicy.entertainmentCategories
    topic.equals(FeedHub.HEALTH_LABEL, ignoreCase = true) -> setOf(NewsCategory.Healthcare)
    topic.equals(FeedHub.SCIENCE_LABEL, ignoreCase = true) -> setOf(NewsCategory.Science)
    topic.equals(FeedHub.SPORTS_LABEL, ignoreCase = true) -> setOf(NewsCategory.Sports)
    topic.equals(FeedHub.TECHNOLOGY_LABEL, ignoreCase = true) ->
        TrendingHomePolicy.techCategories
    topic.equals(FeedHub.POLITICS_LABEL, ignoreCase = true) ->
        TrendingHomePolicy.politicsCategories
    else -> null
}

internal fun topicCategories(topic: String): Set<NewsCategory> {
    if (topic.equals(FeedHub.TRENDING_AI_LABEL, ignoreCase = true) ||
        topic.equals("Trending Tech AI", ignoreCase = true) ||
        topic.equals("AI Pulse", ignoreCase = true)
    ) {
        return FeedHub.trendingAiCategories
    }
    if (topic.equals(FeedHub.TECH_AND_AI_LABEL, ignoreCase = true) ||
        topic.equals("Technology and AI", ignoreCase = true)
    ) {
        return FeedHub.techAndAiCategories
    }
    mediastackFeedCategories(topic)?.let { return it }
    FeedHub.fromDisplayName(topic)?.let { return it.categories }
    DiscoverCategory.fromLabel(topic)?.let { discover ->
        return discover.articleCategories
    }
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
        "Jobs" -> setOf(
            NewsCategory.Jobs,
            NewsCategory.Hiring,
            NewsCategory.RemoteWork,
            NewsCategory.Layoffs,
            NewsCategory.LocalJobs,
        )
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

/** Hubs shown in the feed strip / onboarding (excludes pinned Mind Fuel). */
internal val stripVisibleHubs: List<FeedHub> = FeedHub.entries.filter {
    it != FeedHub.DailyRitual
}

internal val allFeedTopicLabels: List<String> = FeedHub.primaryStripLabels

/** Personalized strip: fixed product categories (no Videos / Local / More). */
internal fun buildFeedTopicLabels(
    favoriteTopics: Set<String>,
    showAllTopics: Boolean,
    language: AppLanguage = AppLanguage.English,
    region: NewsRegion = NewsRegion.India,
): List<String> {
    @Suppress("UNUSED_PARAMETER")
    val ignoredShowAll = showAllTopics
    return FeedHub.stripLabelsForFeed(favoriteTopics, language, region)
}

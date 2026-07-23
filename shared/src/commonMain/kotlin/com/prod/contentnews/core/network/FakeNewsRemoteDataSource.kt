package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.UserNewsPreferences

class FakeNewsRemoteDataSource : NewsRemoteDataSource {
    override suspend fun fetchFeedPage(
        cursor: String?,
        preferences: UserNewsPreferences,
        deviceId: String,
        pageSize: Int,
        categories: String,
        contentType: String,
    ): FeedPageResult {
        val all = latestArticles(preferences, deviceId)
            .let { list ->
                if (categories.isBlank()) {
                    list
                } else {
                    val allowed = categories.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    list.filter { it.category.name in allowed }
                }
            }
            .let { list ->
                when (contentType) {
                    "video" -> list.filter { it.mediaType == "video" }
                    "image" -> list.filter { it.mediaType != "video" }
                    else -> list
                }
            }
        val start = cursor?.let { id -> all.indexOfFirst { it.id == id } + 1 }?.coerceAtLeast(0) ?: 0
        val page = all.drop(start).take(pageSize)
        val next = if (start + pageSize < all.size) page.lastOrNull()?.id else null
        return FeedPageResult(articles = page, nextCursor = next)
    }

    override suspend fun syncUserState(deviceId: String, preferences: UserNewsPreferences) = Unit

    override suspend fun latestArticles(
        preferences: UserNewsPreferences,
        deviceId: String,
    ): List<Article> {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        return sampleArticles
            .mapIndexed { index, dto ->
                dto.copy(publishedAtEpochMillis = now - index * ONE_HOUR_MILLIS)
                    .asExternalModel()
            }
            .sortedByDescending { article -> article.publishedAtEpochMillis }
    }

    override suspend fun searchArticles(
        query: String,
        preferences: UserNewsPreferences,
        deviceId: String,
    ): List<Article> {
        val needle = query.trim().lowercase()
        if (needle.isBlank()) return emptyList()
        return latestArticles(preferences, deviceId).filter { article ->
            val haystack =
                "${article.headline} ${article.summary} ${article.category.displayName} ${article.publisher.name}"
                    .lowercase()
            haystack.contains(needle)
        }
    }

    override suspend fun fetchArticle(articleId: String): Article? =
        latestArticles().firstOrNull { it.id == articleId }
}

private const val ONE_HOUR_MILLIS = 60L * 60L * 1_000L

private val sampleArticles = listOf(
    BackendArticleDto(
        id = "android-ai-privacy-sandbox",
        headline = "Android expands privacy tooling for AI-powered apps",
        summary = "Google published updated Android guidance for developers building AI features that handle user data. The guidance emphasizes on-device processing, scoped permissions, clear disclosure, and reduced data retention for apps using personalization or summarization. Teams are advised to document data flows, limit collection to what is necessary, and provide users with understandable controls before enabling model-driven features in production apps.",
        originalUrl = "https://android-developers.googleblog.com/",
        publisherId = "android-developers",
        publisherName = "Android Developers Blog",
        publisherHomeUrl = "https://android-developers.googleblog.com/",
        publishedAtEpochMillis = 1_798_480_000_000,
        category = NewsCategory.Android.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/android-privacy/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "openai-enterprise-controls",
        headline = "OpenAI adds new enterprise controls for model usage",
        summary = "OpenAI announced administration controls aimed at companies deploying AI tools across teams. The update focuses on access policies, usage visibility, and governance features intended to help organizations manage sensitive workflows. Administrators can review activity, restrict model access by role, and apply safeguards before employees use generative tools with confidential documents, customer data, or regulated information in daily operations.",
        originalUrl = "https://openai.com/news/",
        publisherId = "openai",
        publisherName = "OpenAI News",
        publisherHomeUrl = "https://openai.com/",
        publishedAtEpochMillis = 1_798_430_000_000,
        category = NewsCategory.OpenAI.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/openai-enterprise/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "github-security-release",
        headline = "GitHub details security improvements for open source maintainers",
        summary = "GitHub outlined updates for maintainers focused on dependency review, secret scanning, and repository-level security alerts. The changes are intended to reduce time spent triaging common supply-chain risks. Maintainers can receive clearer alerts when vulnerable packages appear in pull requests, when credentials are exposed, or when protected branches need updated policies before code reaches users in production environments.",
        originalUrl = "https://github.blog/",
        publisherId = "github-blog",
        publisherName = "GitHub Blog",
        publisherHomeUrl = "https://github.blog/",
        publishedAtEpochMillis = 1_798_350_000_000,
        category = NewsCategory.Cybersecurity.name,
        readingTimeMinutes = 3,
        imageUrl = "https://picsum.photos/seed/github-security/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "startup-hiring-slowdown",
        headline = "Startup hiring remains selective as teams prioritize efficiency",
        summary = "Recent startup hiring updates show continued demand for senior engineering, AI infrastructure, security, and go-to-market roles. Companies are filling fewer roles but moving faster on candidates tied directly to revenue or product velocity. Recruiters report shorter interview loops, tighter compensation bands, and stronger emphasis on candidates who can ship quickly with limited onboarding in fast-moving early-stage teams.",
        originalUrl = "https://www.ycombinator.com/blog",
        publisherId = "yc-blog",
        publisherName = "Y Combinator",
        publisherHomeUrl = "https://www.ycombinator.com/",
        publishedAtEpochMillis = 1_798_260_000_000,
        category = NewsCategory.Hiring.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/startup-hiring/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "nvidia-robotics-platform",
        headline = "NVIDIA highlights robotics development tools for industrial teams",
        summary = "NVIDIA shared updates to its robotics software stack for simulation, training, and deployment. The tooling targets companies building autonomous machines in logistics, manufacturing, and physical AI research. Engineers can test robot behavior in virtual environments, iterate on perception models faster, and move validated workflows to hardware with fewer costly field failures during early deployment cycles.",
        originalUrl = "https://blogs.nvidia.com/",
        publisherId = "nvidia-blog",
        publisherName = "NVIDIA Blog",
        publisherHomeUrl = "https://blogs.nvidia.com/",
        publishedAtEpochMillis = 1_798_170_000_000,
        category = NewsCategory.Robotics.name,
        readingTimeMinutes = 3,
        imageUrl = "https://picsum.photos/seed/nvidia-robotics/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "sports-cricket-world-cup",
        headline = "Cricket teams prepare fresh strategies ahead of a packed tournament season",
        summary = "Coaches are balancing player workload, aggressive batting plans, and data-backed bowling matchups as major cricket fixtures approach. Analysts say teams that rotate players smartly and adapt quickly to venue conditions can gain an edge across formats, especially when travel schedules and injuries start testing squad depth.",
        originalUrl = "https://www.bbc.com/sport",
        publisherId = "bbc-sport",
        publisherName = "BBC Sport",
        publisherHomeUrl = "https://www.bbc.com/sport",
        publishedAtEpochMillis = 1_798_120_000_000,
        category = NewsCategory.Sports.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/cricket-season/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "bollywood-box-office",
        headline = "Bollywood releases chase strong weekend openings with regional promotions",
        summary = "Studios are leaning on city tours, short-form video campaigns, and regional-language promotions to build early momentum for new film releases. Trade watchers say audience response outside metros is becoming more important, with family audiences and smaller towns often deciding whether a movie sustains beyond opening weekend.",
        originalUrl = "https://indianexpress.com/section/entertainment/bollywood/",
        publisherId = "indianexpress-bollywood",
        publisherName = "Indian Express Bollywood",
        publisherHomeUrl = "https://indianexpress.com/section/entertainment/bollywood/",
        publishedAtEpochMillis = 1_798_110_000_000,
        category = NewsCategory.Bollywood.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/bollywood-box-office/1200/800",
        license = ContentLicense.MetadataOnly,
        region = "in",
    ),
    BackendArticleDto(
        id = "layoffs-tech-restructuring",
        headline = "Tech firms keep restructuring teams as AI spending reshapes budgets",
        summary = "Several technology companies are reviewing team structures while shifting more money toward AI infrastructure and automation products. Career advisors say workers should track roles tied to revenue, security, cloud reliability, and applied AI, as hiring remains active in focused areas even while broader teams face slower growth.",
        originalUrl = "https://techcrunch.com/category/layoffs/",
        publisherId = "techcrunch-layoffs",
        publisherName = "TechCrunch Layoffs",
        publisherHomeUrl = "https://techcrunch.com/category/layoffs/",
        publishedAtEpochMillis = 1_798_100_000_000,
        category = NewsCategory.Layoffs.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/tech-layoffs/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "agriculture-weather-mandi",
        headline = "Farmers track weather shifts and mandi prices before crop sales",
        summary = "Agriculture advisors are asking farmers to compare local mandi arrivals, short-term rainfall forecasts, and transport costs before selling produce. Even small changes in weather or nearby market supply can affect daily prices, making timely local information valuable for growers planning harvest, storage, and sales decisions.",
        originalUrl = "https://www.downtoearth.org.in/agriculture",
        publisherId = "down-to-earth-agri",
        publisherName = "Down To Earth Agriculture",
        publisherHomeUrl = "https://www.downtoearth.org.in/agriculture",
        publishedAtEpochMillis = 1_798_090_000_000,
        category = NewsCategory.Agriculture.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/agriculture-mandi/1200/800",
        license = ContentLicense.MetadataOnly,
        region = "in",
    ),
)

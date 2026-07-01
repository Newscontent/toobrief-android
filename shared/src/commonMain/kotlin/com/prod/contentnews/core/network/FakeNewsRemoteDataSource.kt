package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

class FakeNewsRemoteDataSource : NewsRemoteDataSource {
    override suspend fun latestArticles(): List<Article> {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        return sampleArticles
            .mapIndexed { index, dto ->
                dto.copy(publishedAtEpochMillis = now - index * ONE_HOUR_MILLIS)
                    .asExternalModel()
            }
            .sortedByDescending { article -> article.publishedAtEpochMillis }
    }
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
        category = NewsCategory.Android,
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
        category = NewsCategory.OpenAI,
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
        category = NewsCategory.Cybersecurity,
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
        category = NewsCategory.Hiring,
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
        category = NewsCategory.Robotics,
        readingTimeMinutes = 3,
        imageUrl = "https://picsum.photos/seed/nvidia-robotics/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
)

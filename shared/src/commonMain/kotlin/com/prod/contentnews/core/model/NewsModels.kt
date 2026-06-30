package com.prod.contentnews.core.model

import kotlinx.serialization.Serializable

data class Article(
    val id: String,
    val headline: String,
    val summary: String,
    val originalUrl: String,
    val publisher: Publisher,
    val publishedAtEpochMillis: Long,
    val category: NewsCategory,
    val readingTimeMinutes: Int,
    val imageUrl: String? = null,
    val isSaved: Boolean = false,
    val isRead: Boolean = false,
    val trustSignals: List<TrustSignal> = emptyList(),
)

data class Publisher(
    val id: String,
    val name: String,
    val homeUrl: String,
)

@Serializable
enum class NewsCategory(val displayName: String) {
    ArtificialIntelligence("Artificial Intelligence"),
    MachineLearning("Machine Learning"),
    Programming("Programming"),
    Cybersecurity("Cybersecurity"),
    Cloud("Cloud"),
    Startups("Startups"),
    Technology("Technology"),
    Science("Science"),
    Space("Space"),
    Business("Business"),
    Finance("Finance"),
    Jobs("Jobs"),
    Hiring("Hiring"),
    Layoffs("Layoffs"),
    RemoteWork("Remote Work"),
    OpenSource("Open Source"),
    DeveloperTools("Developer Tools"),
    Android("Android"),
    Apple("Apple"),
    Microsoft("Microsoft"),
    Google("Google"),
    OpenAI("OpenAI"),
    Anthropic("Anthropic"),
    Meta("Meta"),
    Nvidia("NVIDIA"),
    Semiconductors("Semiconductors"),
    Robotics("Robotics"),
    Gaming("Gaming"),
    Healthcare("Healthcare"),
    Education("Education"),
    GovernmentPolicies("Government Policies"),
    WorldNews("World News"),
}

data class TrustSignal(
    val label: String,
    val detail: String,
)

data class UserNewsPreferences(
    val hiddenCategories: Set<NewsCategory> = emptySet(),
    val blockedPublisherIds: Set<String> = emptySet(),
    val blockedKeywords: Set<String> = emptySet(),
    val favoriteTopics: Set<String> = emptySet(),
    val dailyDigestEnabled: Boolean = false,
)

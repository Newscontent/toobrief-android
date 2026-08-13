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
    val thumbnailUrl: String? = null,
    val isSaved: Boolean = false,
    val isRead: Boolean = false,
    val trustSignals: List<TrustSignal> = emptyList(),
    val tags: List<String> = emptyList(),
    val whyItMatters: String? = null,
    val takeaways: List<String> = emptyList(),
    val quizPrompt: String? = null,
    val quizOptions: List<String> = emptyList(),
    val quizAnswerIndex: Int? = null,
    val mediaType: String = "image",
    val videoUrl: String? = null,
    val hostedVideoUrl: String? = null,
    val videoMimeType: String? = null,
    val videoDurationMs: Long? = null,
    val posterUrl: String? = null,
    /** Backend ClearTake origin, e.g. "bart". */
    val summaryOrigin: String? = null,
    val lede: String? = null,
    val recommendationReason: String? = null,
    val recommendationLabel: String? = null,
) {
    val isClearTake: Boolean
        get() {
            val origin = summaryOrigin?.trim()?.lowercase().orEmpty()
            return origin == "bart" || origin == "cleartake" || origin == "clear_take"
        }

    val showRecommendationExplain: Boolean
        get() {
            val reason = recommendationReason?.trim()?.lowercase().orEmpty()
            return reason == "interest" || reason == "local"
        }
}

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
    Sports("Sports"),
    Bollywood("Bollywood"),
    Entertainment("Entertainment"),
    Healthcare("Healthcare"),
    Education("Education"),
    Agriculture("Agriculture"),
    MandiPrices("Mandi Prices"),
    Weather("Weather"),
    GovernmentSchemes("Government Schemes"),
    LocalJobs("Local Jobs"),
    DistrictNews("District News"),
    WomenSafety("Women & Safety"),
    Transport("Transport"),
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
    val language: AppLanguage = AppLanguage.English,
    val themeMode: AppThemeMode = AppThemeMode.System,
    val textSize: TextSizePreference = TextSizePreference.Default,
    val videoWifiOnly: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val region: NewsRegion = NewsRegion.India,
    /** Optional city/district for local For You pool (no GPS). */
    val city: String? = null,
    val notificationsEnabled: Boolean = true,
    val notificationTopics: Set<String> = emptySet(),
    val recentSearches: List<String> = emptyList(),
    val learnedStreakDays: Int = 0,
    val learnedCountToday: Int = 0,
    val lastLearnedDay: String? = null,
    val learnedArticleIdsToday: Set<String> = emptySet(),
    val hasCompletedRitualOnboarding: Boolean = false,
    val ritualGoalReason: String? = null,
    val ritualCompletedDays: Set<String> = emptySet(),
    /** ISO date for today's Spark Drop pack. */
    val sparkDropDate: String? = null,
    /** Ordered article ids in today's 5-Spark Drop. */
    val sparkDropArticleIds: List<String> = emptyList(),
    /** Spark ids the user finished in today's Drop. */
    val sparkCompletedIds: Set<String> = emptySet(),
    /** Encoded as "articleId|emoji". */
    val sparkReacts: Set<String> = emptySet(),
    val sparkChallengeDate: String? = null,
    val sparkChallengeScore: Int = 0,
    val sparkChallengeBestWeekly: Int = 0,
    /** Pending referrer uid from a shared deep link (cleared after attribution complete). */
    val pendingReferrerUserId: String? = null,
    /** Soft badge: unlocked when a referred friend learns their first card. */
    val hasMindFuelForTwoBadge: Boolean = false,
    /** After opening a push, prompt WhatsApp share on the next learned card. */
    val promptShareAfterLearn: Boolean = false,
    /** ISO week key for which Mind Fuel Wrapped was last generated/shared. */
    val lastWrappedWeekKey: String? = null,
)

/** Daily Ritual reading goal (learned stories per calendar day). */
const val DAILY_RITUAL_GOAL = 10

/** Daily Spark Drop size (Reels-style 2-minute habit). */
const val DAILY_SPARK_DROP_SIZE = 5

/** FCM topic for morning Spark Drop pushes. */
const val DAILY_SPARK_FCM_TOPIC = "daily_spark"

/** Streak milestone badges unlocked by consecutive completed ritual days. */
val DAILY_RITUAL_BADGE_DAYS: List<Int> = listOf(3, 7, 14, 30)

@Serializable
enum class NewsRegion(val code: String, val displayName: String) {
    Global("global", "International"),
    India("in", "India"),
    UnitedStates("us", "United States"),
    UnitedKingdom("uk", "United Kingdom"),
    Europe("eu", "Europe"),
    Germany("de", "Germany"),
}

@Serializable
enum class AppLanguage(
    val displayName: String,
    val nativeName: String,
    val languageTag: String,
) {
    English("English", "English", "en"),
    Hindi("Hindi", "Hindi", "hi"),
    Marathi("Marathi", "Marathi", "mr"),
    Tamil("Tamil", "Tamil", "ta"),
    Telugu("Telugu", "Telugu", "te"),
    Bengali("Bengali", "Bengali", "bn"),
    Kannada("Kannada", "Kannada", "kn"),
    Malayalam("Malayalam", "Malayalam", "ml"),
    Gujarati("Gujarati", "Gujarati", "gu"),
    Punjabi("Punjabi", "Punjabi", "pa"),
    Odia("Odia", "Odia", "or"),
    Assamese("Assamese", "Assamese", "as"),
    Urdu("Urdu", "Urdu", "ur"),
    ;

    companion object {
        /** Languages exposed in onboarding / settings UI. English-only for v1. */
        val launchLanguages: List<AppLanguage> = listOf(English)
    }
}

@Serializable
enum class AppThemeMode {
    System,
    Light,
    Dark,
}

@Serializable
enum class TextSizePreference(val scale: Float) {
    Compact(0.92f),
    Default(1f),
    Large(1.12f),
}

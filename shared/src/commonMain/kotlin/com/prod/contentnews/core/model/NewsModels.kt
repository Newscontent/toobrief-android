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
    /** Backend brief origin, e.g. "bart" / "lumen". */
    val summaryOrigin: String? = null,
    val lede: String? = null,
    val recommendationReason: String? = null,
    val recommendationLabel: String? = null,
    /** ISO 639 tag from the API (`en`, `hi`, `mr`, `ml`, `te`). */
    val contentLanguage: String = "en",
    val geoScope: GeoScope = GeoScope.National,
    /** ISO-like region code from ingest (`in`, `us`, `global`). */
    val countryCode: String = "global",
    val geoState: String? = null,
    val geoCity: String? = null,
    val isTrending: Boolean = false,
    /** Backend story cluster id — one card per cluster in the feed. */
    val clusterId: String? = null,
    /** Distinct publishers in the same cluster (multi-source signal). */
    val clusterSourceCount: Int = 1,
    /** True when the story qualifies for the viral multi-source stack banner. */
    val isViralStack: Boolean = false,
    val stackTitle: String? = null,
    val stackThumbUrls: List<String> = emptyList(),
) {
    val isClearTake: Boolean
        get() {
            val origin = summaryOrigin?.trim()?.lowercase().orEmpty()
            return origin == "blink70" ||
                origin == "cpu_qwen" ||
                origin == "blink70_multi" ||
                origin == "bart" ||
                origin == "lumen" ||
                origin == "gemini" ||
                origin == "bedrock" ||
                origin == "cleartake" ||
                origin == "clear_take" ||
                origin == "extractive"
        }

    val showRecommendationExplain: Boolean
        get() {
            val reason = recommendationReason?.trim()?.lowercase().orEmpty()
            return reason == "interest" || reason == "local"
        }

    /** Prefer cluster for dedupe; fall back to article id. */
    fun dedupeKey(): String = clusterId?.trim()?.takeIf { it.isNotEmpty() } ?: id
}

@Serializable
enum class GeoScope {
    Hyperlocal,
    Local,
    National,
    World,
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
    Gadgets("Gadgets"),
    Automotive("Automotive"),
    Climate("Climate"),
    Telecom("Telecom"),
    FinTech("FinTech"),
    HealthTech("HealthTech"),
    Industry("Industry"),
    Internet("Internet"),
    AiPolicy("AI Policy"),
    IndiaTech("India Tech"),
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
    /** Publisher ids the user Follows — soft-boost in Mix. */
    val favoritePublisherIds: Set<String> = emptySet(),
    /**
     * Display names for Followed publishers (id → name).
     * Populated when the user taps Follow on a feed card.
     */
    val favoritePublisherNames: Map<String, String> = emptyMap(),
    val language: AppLanguage = AppLanguage.English,
    val themeMode: AppThemeMode = AppThemeMode.System,
    val textSize: TextSizePreference = TextSizePreference.Default,
    val videoWifiOnly: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val region: NewsRegion = NewsRegion.India,
    /** Optional city/district for local For You pool (no GPS). */
    val city: String? = null,
    /** Indian state name for hyperlocal RSS; null outside India. */
    val state: String? = null,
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
    /** True after user taps Rate now (or permanently dismisses after snoozes). */
    val ratePromptCompleted: Boolean = false,
    /** Epoch millis until which the rate prompt stays hidden after Later. */
    val ratePromptSnoozeUntilEpochMs: Long = 0L,
    /** How many times the user tapped Later (complete after 2). */
    val ratePromptSnoozeCount: Int = 0,
    /** Stories viewed since the last in-feed interest prompt. */
    val interestPromptStoriesSince: Int = 0,
    /** Show the personalize sheet after this many viewed stories. */
    val interestPromptNextAt: Int = PERSONALIZE_FEED_VIEW_INTERVAL,
    val lastInterestPromptEpochMs: Long = 0L,
    val locationPromptDismissed: Boolean = false,
    val locationPromptLastShownEpochMs: Long = 0L,
)

/** Daily Ritual reading goal (learned stories per calendar day). */
const val DAILY_RITUAL_GOAL = 10

const val PERSONALIZE_FEED_VIEW_INTERVAL = 100

private const val PUBLISHER_LABEL_SEP = "||"

/** Encode Followed publisher id + display name for DataStore string-set storage. */
fun encodeFavoritePublisherLabel(id: String, name: String): String =
    "${id.trim()}$PUBLISHER_LABEL_SEP${name.trim()}"

/** Parse encoded Follow labels into id → name. Drops blank entries. */
fun parseFavoritePublisherNames(encoded: Set<String>): Map<String, String> {
    if (encoded.isEmpty()) return emptyMap()
    return encoded.mapNotNull { raw ->
        val sep = raw.indexOf(PUBLISHER_LABEL_SEP)
        if (sep <= 0) return@mapNotNull null
        val id = raw.substring(0, sep).trim()
        val name = raw.substring(sep + PUBLISHER_LABEL_SEP.length).trim()
        if (id.isEmpty() || name.isEmpty()) null else id to name
    }.toMap()
}

/** Humanize a publisher id when no display name was stored. */
fun displayNameForFollowedPublisher(id: String, names: Map<String, String>): String {
    names[id]?.takeIf { it.isNotBlank() }?.let { return it }
    return id.replace('_', ' ').replace('-', ' ').trim()
        .split(' ')
        .filter { it.isNotEmpty() }
        .joinToString(" ") { part ->
            part.replaceFirstChar { ch -> ch.uppercaseChar() }
        }
        .ifBlank { id }
}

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
    ;

    companion object
}

fun NewsRegion.Companion.onboardingOrder(): List<NewsRegion> = listOf(
    NewsRegion.India,
)

@Serializable
enum class AppLanguage(
    val displayName: String,
    val nativeName: String,
    val languageTag: String,
) {
    English("English", "English", "en"),
    Hindi("Hindi", "हिंदी", "hi"),
    Marathi("Marathi", "मराठी", "mr"),
    Tamil("Tamil", "தமிழ்", "ta"),
    Telugu("Telugu", "తెలుగు", "te"),
    Bengali("Bengali", "বাংলা", "bn"),
    Kannada("Kannada", "ಕನ್ನಡ", "kn"),
    Malayalam("Malayalam", "മലയാളം", "ml"),
    Gujarati("Gujarati", "ગુજરાતી", "gu"),
    Punjabi("Punjabi", "ਪੰਜਾਬੀ", "pa"),
    Odia("Odia", "ଓଡ଼ିଆ", "or"),
    Assamese("Assamese", "অসমীয়া", "as"),
    Urdu("Urdu", "اردو", "ur"),
    ;

    companion object {
        /** First six: en → hi → ta → te → mr → bn (kn/gu/ml later). */
        val launchLanguages: List<AppLanguage> = listOf(
            English,
            Hindi,
            Tamil,
            Telugu,
            Marathi,
            Bengali,
        )
    }

    val usesLatinTypography: Boolean get() = this == English

    fun acceptLanguageHeader(): String = when (this) {
        English -> "en-IN,en;q=0.9"
        Hindi -> "hi-IN,hi,en;q=0.8"
        Marathi -> "mr-IN,mr,hi,en;q=0.8"
        Telugu -> "te-IN,te,en;q=0.8"
        Malayalam -> "ml-IN,ml,en;q=0.8"
        Tamil -> "ta-IN,ta,en;q=0.8"
        Bengali -> "bn-IN,bn,en;q=0.8"
        Kannada -> "kn-IN,kn,en;q=0.8"
        Gujarati -> "gu-IN,gu,en;q=0.8"
        Punjabi -> "pa-IN,pa,en;q=0.8"
        Odia -> "or-IN,or,en;q=0.8"
        Assamese -> "as-IN,as,en;q=0.8"
        Urdu -> "ur-IN,ur,en;q=0.8"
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
    /** Extra-large reading size for feed headlines and briefs. */
    XL(1.25f),
}

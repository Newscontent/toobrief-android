package com.prod.contentnews.core.model

/**
 * User-facing category hubs. Each hub expands to [NewsCategory] values
 * with mostly exclusive primary sets so topic strips feel distinct.
 */
enum class FeedHub(
    val displayName: String,
    val subtitle: String,
    val categories: Set<NewsCategory>,
) {
    ForEveryone(
        displayName = "AI",
        subtitle = "AI models, ChatGPT, Gemini, Claude, agents",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.MachineLearning,
            NewsCategory.OpenAI,
            NewsCategory.Anthropic,
        ),
    ),
    Technology(
        displayName = "Technology",
        subtitle = "Gadgets, software, internet, platforms",
        categories = setOf(
            NewsCategory.Technology,
            NewsCategory.Gadgets,
            NewsCategory.Internet,
            NewsCategory.Telecom,
            NewsCategory.Automotive,
        ),
    ),
    HowToUseAi(
        displayName = "AI Learning",
        subtitle = "One AI concept explained simply every day",
        categories = setOf(
            NewsCategory.Education,
            NewsCategory.DeveloperTools,
        ),
    ),
    ToolsAndApps(
        displayName = "Tools & Apps",
        subtitle = "ChatGPT, Gemini, Claude, Copilot…",
        categories = setOf(
            NewsCategory.DeveloperTools,
            NewsCategory.OpenAI,
            NewsCategory.Anthropic,
            NewsCategory.Google,
            NewsCategory.Microsoft,
        ),
    ),
    JobsAndCareers(
        displayName = "Jobs",
        subtitle = "Vacancies, hiring, skills, layoffs",
        categories = setOf(
            NewsCategory.Jobs,
            NewsCategory.Hiring,
            NewsCategory.Layoffs,
            NewsCategory.RemoteWork,
            NewsCategory.LocalJobs,
        ),
    ),
    BuildersTech(
        displayName = "Builders / Tech",
        subtitle = "For developers and builders",
        categories = setOf(
            NewsCategory.Programming,
            NewsCategory.OpenSource,
            NewsCategory.Cybersecurity,
            NewsCategory.Cloud,
            NewsCategory.Android,
            NewsCategory.Apple,
        ),
    ),
    Companies(
        displayName = "Companies",
        subtitle = "OpenAI, Google, Meta, Nvidia…",
        categories = setOf(
            NewsCategory.OpenAI,
            NewsCategory.Anthropic,
            NewsCategory.Google,
            NewsCategory.Meta,
            NewsCategory.Microsoft,
            NewsCategory.Nvidia,
            NewsCategory.Apple,
            NewsCategory.Startups,
            NewsCategory.Business,
        ),
    ),
    IndiaAi(
        displayName = "India + AI",
        subtitle = "Policy, education, startups",
        categories = setOf(
            NewsCategory.GovernmentPolicies,
            NewsCategory.GovernmentSchemes,
            NewsCategory.Startups,
            NewsCategory.Business,
            NewsCategory.Finance,
        ),
    ),
    ScienceFuture(
        displayName = "Science & Future",
        subtitle = "Science, space, robotics",
        categories = setOf(
            NewsCategory.Science,
            NewsCategory.Space,
            NewsCategory.Robotics,
        ),
    ),
    ExamAndCurrentAffairs(
        displayName = "Exam & Current Affairs",
        subtitle = "UPSC / SSC / boards — facts that stick",
        categories = setOf(
            NewsCategory.Education,
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
        ),
    ),
    DailyRitual(
        displayName = "Mind Fuel",
        subtitle = "10 briefs a day — build your streak",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.Technology,
            NewsCategory.Education,
            NewsCategory.WorldNews,
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
            NewsCategory.DistrictNews,
            NewsCategory.Finance,
        ),
    ),
    CuriosityCivic(
        displayName = "Curiosity & Civic",
        subtitle = "Science, schemes, money sense",
        categories = setOf(
            NewsCategory.Science,
            NewsCategory.Healthcare,
            NewsCategory.Agriculture,
            NewsCategory.Finance,
        ),
    ),
    Local(
        displayName = "Local",
        subtitle = "Your city and district",
        categories = setOf(
            NewsCategory.DistrictNews,
            NewsCategory.LocalJobs,
            NewsCategory.Weather,
            NewsCategory.Agriculture,
            NewsCategory.Transport,
            NewsCategory.MandiPrices,
        ),
    ),
    India(
        displayName = "India",
        subtitle = "National news and policy",
        categories = setOf(
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
            NewsCategory.Education,
            NewsCategory.IndiaTech,
        ),
    ),
    World(
        displayName = "World",
        subtitle = "Global news and markets",
        categories = setOf(
            NewsCategory.WorldNews,
            NewsCategory.Climate,
        ),
    ),
    Money(
        displayName = "Money",
        subtitle = "Economy, markets, FinTech, UPI",
        categories = setOf(
            NewsCategory.Finance,
            NewsCategory.FinTech,
            NewsCategory.Business,
        ),
    ),
    Policy(
        displayName = "Policy",
        subtitle = "AI laws, privacy, governance",
        categories = setOf(
            NewsCategory.AiPolicy,
            NewsCategory.GovernmentPolicies,
        ),
    ),
    IndiaTechnology(
        displayName = "India Tech",
        subtitle = "Indian AI, startups, government tech",
        categories = setOf(
            NewsCategory.IndiaTech,
            NewsCategory.Startups,
            NewsCategory.AiPolicy,
        ),
    ),
    Sports(
        displayName = "Sports",
        subtitle = "Cricket and more",
        categories = setOf(NewsCategory.Sports),
    ),
    Cinema(
        displayName = "Cinema",
        subtitle = "Movies and entertainment",
        categories = setOf(
            NewsCategory.Bollywood,
            NewsCategory.Entertainment,
        ),
    ),
    Schemes(
        displayName = "Schemes",
        subtitle = "Government schemes and jobs",
        categories = setOf(
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
            NewsCategory.Jobs,
        ),
    ),
    General(
        displayName = "General",
        subtitle = "Everyday news and civic updates",
        categories = setOf(
            NewsCategory.WorldNews,
            NewsCategory.DistrictNews,
            NewsCategory.Education,
            NewsCategory.Industry,
            NewsCategory.Weather,
            NewsCategory.Transport,
            NewsCategory.Agriculture,
            NewsCategory.WomenSafety,
            NewsCategory.LocalJobs,
            NewsCategory.MandiPrices,
        ),
    ),
    BusinessNews(
        displayName = "Business",
        subtitle = "Markets, economy, and companies",
        categories = setOf(
            NewsCategory.Business,
            NewsCategory.Finance,
            NewsCategory.FinTech,
            NewsCategory.Industry,
            NewsCategory.Startups,
        ),
    ),
    EntertainmentNews(
        displayName = "Entertainment",
        subtitle = "Movies, shows, and culture",
        categories = setOf(
            NewsCategory.Entertainment,
            NewsCategory.Bollywood,
            NewsCategory.Gaming,
        ),
    ),
    HealthNews(
        displayName = "Health",
        subtitle = "Healthcare and wellness",
        categories = setOf(
            NewsCategory.Healthcare,
            NewsCategory.HealthTech,
        ),
    ),
    ScienceNews(
        displayName = "Science",
        subtitle = "Science, space, and discovery",
        categories = setOf(
            NewsCategory.Science,
            NewsCategory.Space,
            NewsCategory.Robotics,
            NewsCategory.Climate,
        ),
    ),
    PoliticsNews(
        displayName = "Politics",
        subtitle = "Policy, governance, and elections",
        categories = setOf(
            NewsCategory.GovernmentPolicies,
            NewsCategory.GovernmentSchemes,
            NewsCategory.AiPolicy,
        ),
    ),
    ;

    companion object {
        const val ALL_LABEL = "All"
        /** Home strip: Trending heat feed (replaces Mix / For You). */
        const val TRENDING_LABEL = "Trending"

        /** @deprecated Legacy alias — maps to [TRENDING_LABEL]. */
        const val FOR_YOU_LABEL = TRENDING_LABEL
        const val VIDEOS_LABEL = "Videos"

        /**
         * Hide the Videos hub in the category strip until the Shorts experience
         * is ready. Flip to true to surface it again — inventory code stays intact.
         */
        const val VIDEOS_HUB_ENABLED = false

        /** Student promo lane: AI models, labs, papers-as-briefs. */
        const val TRENDING_AI_LABEL = "Trending AI"

        /** Pinned combined hub: Technology + AI category sets. */
        const val TECH_AND_AI_LABEL = "Technology & AI"

        /** Mediastack-aligned category chips (after Money). */
        const val GENERAL_LABEL = "General"
        const val BUSINESS_LABEL = "Business"
        const val ENTERTAINMENT_LABEL = "Entertainment"
        const val HEALTH_LABEL = "Health"
        const val SCIENCE_LABEL = "Science"
        const val SPORTS_LABEL = "Sports"
        const val TECHNOLOGY_LABEL = "Technology"
        const val POLITICS_LABEL = "Politics"

        /** Fixed home category strip (TooBrief youth hubs + core news). */
        val feedStripHubs: List<FeedHub> = listOf(
            ExamAndCurrentAffairs,
            JobsAndCareers,
            PoliticsNews,
            Technology,
            EntertainmentNews,
            Sports,
        )

        /** Home-strip category chips (subset of Mediastack-aligned labels). */
        val mediastackStripLabels: List<String> = feedStripHubs.map { it.displayName }

        /** Fixed primary strip: Trending + Mind Fuel (+ Videos when enabled) + Trending AI + hubs. */
        val primaryStripLabels: List<String> = buildList {
            add(TRENDING_LABEL)
            add(DailyRitual.displayName)
            if (VIDEOS_HUB_ENABLED) add(VIDEOS_LABEL)
            add(TRENDING_AI_LABEL)
            addAll(mediastackStripLabels)
        }

        val trendingAiCategories: Set<NewsCategory> =
            ForEveryone.categories + setOf(
                NewsCategory.OpenAI,
                NewsCategory.Anthropic,
                NewsCategory.MachineLearning,
                NewsCategory.ArtificialIntelligence,
                NewsCategory.DeveloperTools,
            )

        val techAndAiCategories: Set<NewsCategory> =
            Technology.categories + ForEveryone.categories

        val defaultOnboardingSelection: Set<String> = setOf(
            ForEveryone.displayName,
            ExamAndCurrentAffairs.displayName,
            HowToUseAi.displayName,
        )

        fun fromDisplayName(name: String): FeedHub? {
            if (name.equals("New AI Models", ignoreCase = true)) return Technology
            if (name.equals("For Everyone", ignoreCase = true)) return ForEveryone
            if (name.equals("How to Use AI", ignoreCase = true)) return HowToUseAi
            if (name.equals("India + AI", ignoreCase = true)) return IndiaAi
            if (name.equals("Policy", ignoreCase = true)) return PoliticsNews
            if (name.equals("Cinema", ignoreCase = true)) return EntertainmentNews
            if (name.equals("Money", ignoreCase = true)) return BusinessNews
            if (name.equals("Jobs & Careers", ignoreCase = true)) return JobsAndCareers
            if (name.equals(TRENDING_AI_LABEL, ignoreCase = true) ||
                name.equals("AI Pulse", ignoreCase = true) ||
                name.equals("Trending Tech AI", ignoreCase = true)
            ) {
                return ForEveryone
            }
            if (name.equals(TECH_AND_AI_LABEL, ignoreCase = true) ||
                name.equals("Technology and AI", ignoreCase = true)
            ) {
                return Technology
            }
            if (name.equals("Mind Fuel ⚡", ignoreCase = true) || name.equals("Mind Fuel", ignoreCase = true)) {
                return DailyRitual
            }
            return entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
        }

        fun expandFavoriteLabels(hubNames: Set<String>): Set<String> {
            if (hubNames.isEmpty()) return emptySet()
            val hubs = hubNames.mapNotNull { fromDisplayName(it) }
            if (hubs.isEmpty()) return hubNames
            return buildSet {
                hubs.forEach { hub ->
                    add(hub.displayName)
                    hub.categories.forEach { add(it.displayName) }
                }
                if (hubNames.any {
                        it.equals(TECH_AND_AI_LABEL, ignoreCase = true) ||
                            it.equals("Technology and AI", ignoreCase = true)
                    }
                ) {
                    add(TECH_AND_AI_LABEL)
                    techAndAiCategories.forEach { add(it.displayName) }
                }
            }
        }

        val indicLaunchHubs: List<FeedHub> = listOf(
            Local,
            India,
            World,
            IndiaTechnology,
            JobsAndCareers,
            Sports,
            Cinema,
            Schemes,
        )

        fun stripLabelsForFeed(
            favoriteTopics: Set<String>,
            language: AppLanguage = AppLanguage.English,
            region: NewsRegion = NewsRegion.India,
        ): List<String> {
            @Suppress("UNUSED_PARAMETER")
            val ignoredFavorites = favoriteTopics
            @Suppress("UNUSED_PARAMETER")
            val ignoredLanguage = language
            @Suppress("UNUSED_PARAMETER")
            val ignoredRegion = region
            return primaryStripLabels
        }
    }
}

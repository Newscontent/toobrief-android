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
        displayName = "Jobs & Careers",
        subtitle = "Hiring, skills, layoffs, remote",
        categories = setOf(
            NewsCategory.Jobs,
            NewsCategory.Hiring,
            NewsCategory.Layoffs,
            NewsCategory.RemoteWork,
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
            NewsCategory.DistrictNews,
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
            NewsCategory.WorldNews,
            NewsCategory.Education,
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
    ;

    companion object {
        const val ALL_LABEL = "All"
        /** Home strip: Trending heat feed (replaces Mix / For You). */
        const val TRENDING_LABEL = "Trending"

        /** @deprecated Legacy alias — maps to [TRENDING_LABEL]. */
        const val FOR_YOU_LABEL = TRENDING_LABEL
        const val VIDEOS_LABEL = "Videos"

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
            val geoPrefix = buildList {
                add(TRENDING_LABEL)
                add(DailyRitual.displayName)
                add(VIDEOS_LABEL)
                if (region == NewsRegion.India || !language.usesLatinTypography) {
                    add(Local.displayName)
                    add(India.displayName)
                    add(World.displayName)
                } else {
                    add(World.displayName)
                }
            }
            if (!language.usesLatinTypography) {
                return geoPrefix + indicLaunchHubs
                    .filter { it != Local && it != India && it != World }
                    .map { it.displayName }
            }
            val topicHubs = listOf(
                ForEveryone,
                Technology,
                HowToUseAi,
                BuildersTech,
                ScienceFuture,
                Money,
                Policy,
                IndiaTechnology,
                JobsAndCareers,
            )
            val selectedHubs = topicHubs.filter { hub ->
                hub.displayName in favoriteTopics ||
                    hub.categories.any { it.displayName in favoriteTopics }
            }
            val hubs = selectedHubs.ifEmpty {
                listOf(ForEveryone, HowToUseAi, ScienceFuture)
            }
            return geoPrefix + hubs.map { it.displayName }
        }
    }
}

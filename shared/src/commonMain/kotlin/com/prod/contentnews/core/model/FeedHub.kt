package com.prod.contentnews.core.model

/**
 * User-facing category hubs. Each hub expands to [NewsCategory] values
 * so tech and non-tech users can pick a path and get all of it.
 */
enum class FeedHub(
    val displayName: String,
    val subtitle: String,
    val categories: Set<NewsCategory>,
) {
    ForEveryone(
        displayName = "For Everyone",
        subtitle = "Simple AI news for daily life",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.Technology,
            NewsCategory.Education,
        ),
    ),
    NewAiModels(
        displayName = "New AI Models",
        subtitle = "What launched and who it’s for",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.MachineLearning,
            NewsCategory.OpenAI,
            NewsCategory.Anthropic,
            NewsCategory.Google,
            NewsCategory.Meta,
            NewsCategory.Nvidia,
        ),
    ),
    HowToUseAi(
        displayName = "How to Use AI",
        subtitle = "Step-by-step recipes anyone can try",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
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
            NewsCategory.Programming,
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
            NewsCategory.DeveloperTools,
            NewsCategory.MachineLearning,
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
            NewsCategory.Android,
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
            NewsCategory.Education,
            NewsCategory.Startups,
            NewsCategory.Business,
            NewsCategory.Finance,
        ),
    ),
    ScienceFuture(
        displayName = "Science & Future",
        subtitle = "Robotics, space, research",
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
            NewsCategory.Finance,
        ),
    ),
    DailyRitual(
        displayName = "Mind Fuel ⚡",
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
            NewsCategory.Space,
            NewsCategory.GovernmentSchemes,
            NewsCategory.Finance,
            NewsCategory.Education,
            NewsCategory.Healthcare,
            NewsCategory.Agriculture,
        ),
    ),
    ;

    companion object {
        const val ALL_LABEL = "All"
        const val VIDEOS_LABEL = "Videos"

        val defaultOnboardingSelection: Set<String> = setOf(
            ForEveryone.displayName,
            ExamAndCurrentAffairs.displayName,
            HowToUseAi.displayName,
        )

        fun fromDisplayName(name: String): FeedHub? =
            entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) }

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

        fun stripLabelsForFeed(favoriteTopics: Set<String>): List<String> {
            val selectedHubs = entries.filter { hub ->
                hub != DailyRitual && (
                    hub.displayName in favoriteTopics ||
                        hub.categories.any { it.displayName in favoriteTopics }
                    )
            }
            val hubs = if (selectedHubs.isNotEmpty()) {
                selectedHubs
            } else {
                listOf(
                    ForEveryone,
                    ExamAndCurrentAffairs,
                    HowToUseAi,
                    NewAiModels,
                    CuriosityCivic,
                )
            }
            return buildList {
                add(ALL_LABEL)
                add(DailyRitual.displayName)
                addAll(hubs.map { it.displayName })
                add(VIDEOS_LABEL)
            }
        }
    }
}

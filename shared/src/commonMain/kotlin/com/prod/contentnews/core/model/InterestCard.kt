package com.prod.contentnews.core.model

/**
 * Interest cards for onboarding / settings. Expand to [NewsCategory] display names
 * stored in favoriteTopics. Soft-boosts the Trending home feed.
 */
enum class InterestCard(
    val emoji: String,
    val label: String,
    val categories: Set<NewsCategory>,
) {
    Trending(
        emoji = "",
        label = "Trending",
        categories = setOf(
            NewsCategory.GovernmentPolicies,
            NewsCategory.GovernmentSchemes,
            NewsCategory.DistrictNews,
            NewsCategory.Entertainment,
            NewsCategory.Bollywood,
            NewsCategory.Weather,
            NewsCategory.Transport,
        ),
    ),
    MoneyAndBusiness(
        emoji = "",
        label = "Money & Business",
        categories = setOf(NewsCategory.Business, NewsCategory.Finance),
    ),
    AiAndTechnology(
        emoji = "",
        label = "AI & Technology",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.Technology,
            NewsCategory.MachineLearning,
        ),
    ),
    CricketAndSports(
        emoji = "",
        label = "Cricket & Sports",
        categories = setOf(NewsCategory.Sports),
    ),
    Entertainment(
        emoji = "",
        label = "Entertainment",
        categories = setOf(NewsCategory.Entertainment, NewsCategory.Bollywood),
    ),
    India(
        emoji = "",
        label = "India",
        categories = setOf(
            NewsCategory.DistrictNews,
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
        ),
    ),
    World(
        emoji = "",
        label = "World",
        categories = setOf(NewsCategory.WorldNews),
    ),
    LocalNews(
        emoji = "",
        label = "Local News",
        categories = setOf(NewsCategory.DistrictNews),
    ),
    Startups(
        emoji = "",
        label = "Startups",
        categories = setOf(NewsCategory.Startups, NewsCategory.Business),
    ),
    Health(
        emoji = "",
        label = "Health",
        categories = setOf(NewsCategory.Healthcare, NewsCategory.HealthTech),
    ),
    Learning(
        emoji = "",
        label = "Learning",
        categories = setOf(
            NewsCategory.Education,
            NewsCategory.DistrictNews,
            NewsCategory.GovernmentSchemes,
        ),
    ),
    Cybersecurity(
        emoji = "",
        label = "Cybersecurity",
        categories = setOf(NewsCategory.Cybersecurity),
    ),
    Space(
        emoji = "",
        label = "Space",
        categories = setOf(NewsCategory.Space),
    ),
    Gaming(
        emoji = "",
        label = "Gaming",
        categories = setOf(NewsCategory.Gaming),
    ),
    Climate(
        emoji = "",
        label = "Climate",
        categories = setOf(NewsCategory.Climate),
    ),
    Gadgets(
        emoji = "",
        label = "Gadgets",
        categories = setOf(NewsCategory.Gadgets, NewsCategory.Technology),
    ),
    FinTech(
        emoji = "",
        label = "FinTech",
        categories = setOf(NewsCategory.FinTech, NewsCategory.Finance),
    ),
    Automotive(
        emoji = "",
        label = "Automotive Tech",
        categories = setOf(NewsCategory.Automotive),
    ),
    Robotics(
        emoji = "",
        label = "Robotics",
        categories = setOf(NewsCategory.Robotics),
    ),
    Programming(
        emoji = "",
        label = "Programming",
        categories = setOf(
            NewsCategory.Programming,
            NewsCategory.DeveloperTools,
            NewsCategory.OpenSource,
            NewsCategory.Cloud,
        ),
    ),
    AiPolicy(
        emoji = "",
        label = "AI Policy",
        categories = setOf(NewsCategory.AiPolicy, NewsCategory.GovernmentPolicies),
    ),
    IndiaTech(
        emoji = "",
        label = "India Tech",
        categories = setOf(NewsCategory.IndiaTech, NewsCategory.Startups),
    ),
    ;

    companion object {
        const val MIN_SELECTION = 3
        const val MAX_SELECTION = 8

        /** Onboarding page-2 cards: Trending + core topics. */
        val onboardingCards: List<InterestCard> = listOf(
            Trending,
            India,
            World,
            MoneyAndBusiness,
            AiAndTechnology,
            CricketAndSports,
            Entertainment,
            Health,
            LocalNews,
            Learning,
        )

        /** Niche cards kept for Settings “More” / Discover — not shown in onboarding. */
        val moreCards: List<InterestCard> = listOf(
            Startups,
            Cybersecurity,
            Space,
            Gaming,
            Climate,
            Gadgets,
            FinTech,
            Automotive,
            Robotics,
            Programming,
            AiPolicy,
            IndiaTech,
        )

        val defaultSkipSelection: Set<String> = setOf(Trending.label)

        fun fromLabel(label: String): InterestCard? {
            if (label.equals("Mix", ignoreCase = true)) return Trending
            return entries.firstOrNull { it.label.equals(label, ignoreCase = true) }
        }

        /** Trending alone, or ≥3 topics. Legacy "Mix" counts as Trending. */
        fun selectionSatisfiesMinimum(selectedLabels: Set<String>): Boolean {
            if (selectedLabels.isEmpty()) return false
            val normalized = selectedLabels.map {
                if (it.equals("Mix", ignoreCase = true)) Trending.label else it
            }.toSet()
            if (Trending.label in normalized && normalized.size == 1) return true
            return normalized.size >= MIN_SELECTION
        }

        /**
         * Resolve selected InterestCard labels from stored [favoriteTopics].
         * Prefers explicit card labels; soft-migrates legacy category/hub names via intersection.
         */
        fun selectedLabelsFromFavorites(favoriteTopics: Set<String>): Set<String> {
            if (favoriteTopics.isEmpty()) return emptySet()
            val direct = favoriteTopics.mapNotNull { fromLabel(it)?.label }.toSet()
            if (direct.isNotEmpty()) return direct
            return entries
                .filter { card ->
                    card.categories.any { category ->
                        category.displayName in favoriteTopics
                    }
                }
                .map { it.label }
                .toSet()
        }

        /** Expand interest card labels (and pass-through legacy hub/category names). */
        fun expandFavoriteLabels(labels: Set<String>): Set<String> {
            if (labels.isEmpty()) return emptySet()
            return buildSet {
                labels.forEach { label ->
                    val card = fromLabel(label)
                    if (card != null) {
                        add(card.label)
                        card.categories.forEach { add(it.displayName) }
                    } else {
                        add(label)
                    }
                }
            }
        }
    }
}

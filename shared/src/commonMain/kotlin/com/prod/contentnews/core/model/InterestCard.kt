package com.prod.contentnews.core.model

/**
 * General-news interest cards for For You onboarding.
 * Each card expands to [NewsCategory] display names stored in favoriteTopics.
 */
enum class InterestCard(
    val emoji: String,
    val label: String,
    val categories: Set<NewsCategory>,
) {
    Trending(
        emoji = "🔥",
        label = "Trending",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.Technology,
            NewsCategory.WorldNews,
            NewsCategory.Business,
        ),
    ),
    MoneyAndBusiness(
        emoji = "💰",
        label = "Money & Business",
        categories = setOf(NewsCategory.Business, NewsCategory.Finance),
    ),
    AiAndTechnology(
        emoji = "🤖",
        label = "AI & Technology",
        categories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.Technology,
            NewsCategory.MachineLearning,
        ),
    ),
    CricketAndSports(
        emoji = "🏏",
        label = "Cricket & Sports",
        categories = setOf(NewsCategory.Sports),
    ),
    Entertainment(
        emoji = "🎬",
        label = "Entertainment",
        categories = setOf(NewsCategory.Entertainment, NewsCategory.Bollywood),
    ),
    India(
        emoji = "🇮🇳",
        label = "India",
        categories = setOf(
            NewsCategory.DistrictNews,
            NewsCategory.GovernmentSchemes,
            NewsCategory.GovernmentPolicies,
        ),
    ),
    World(
        emoji = "🌍",
        label = "World",
        categories = setOf(NewsCategory.WorldNews),
    ),
    LocalNews(
        emoji = "📍",
        label = "Local News",
        categories = setOf(NewsCategory.DistrictNews),
    ),
    Startups(
        emoji = "🚀",
        label = "Startups",
        categories = setOf(NewsCategory.Startups, NewsCategory.Business),
    ),
    Health(
        emoji = "❤️",
        label = "Health",
        categories = setOf(NewsCategory.Healthcare),
    ),
    Learning(
        emoji = "📚",
        label = "Learning",
        categories = setOf(
            NewsCategory.Education,
            NewsCategory.DistrictNews,
            NewsCategory.GovernmentSchemes,
        ),
    ),
    ;

    companion object {
        const val MIN_SELECTION = 3
        const val MAX_SELECTION = 8

        val defaultSkipSelection: Set<String> = setOf(
            India.label,
            Trending.label,
            AiAndTechnology.label,
        )

        fun fromLabel(label: String): InterestCard? =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) }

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

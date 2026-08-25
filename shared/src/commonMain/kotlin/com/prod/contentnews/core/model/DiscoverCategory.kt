package com.prod.contentnews.core.model

enum class DiscoverCategory(
    val label: String,
    val feedCategoryParam: String,
    val articleCategories: Set<NewsCategory>,
) {
    Ai(
        label = "AI",
        feedCategoryParam = "ArtificialIntelligence",
        articleCategories = setOf(
            NewsCategory.ArtificialIntelligence,
            NewsCategory.MachineLearning,
            NewsCategory.OpenAI,
            NewsCategory.Anthropic,
        ),
    ),
    Tech(
        label = "Tech",
        feedCategoryParam = "Technology",
        articleCategories = setOf(
            NewsCategory.Technology,
            NewsCategory.Gadgets,
            NewsCategory.Internet,
            NewsCategory.Telecom,
        ),
    ),
    Cybersecurity(
        label = "Cybersecurity",
        feedCategoryParam = NewsCategory.Cybersecurity.name,
        articleCategories = setOf(NewsCategory.Cybersecurity),
    ),
    AiLearning(
        label = "AI Learning",
        feedCategoryParam = "${NewsCategory.Education.name},${NewsCategory.DeveloperTools.name}",
        articleCategories = setOf(NewsCategory.Education, NewsCategory.DeveloperTools),
    ),
    Gadgets(
        label = "Gadgets",
        feedCategoryParam = NewsCategory.Gadgets.name,
        articleCategories = setOf(NewsCategory.Gadgets),
    ),
    Automotive(
        label = "Automotive",
        feedCategoryParam = NewsCategory.Automotive.name,
        articleCategories = setOf(NewsCategory.Automotive),
    ),
    Climate(
        label = "Climate",
        feedCategoryParam = NewsCategory.Climate.name,
        articleCategories = setOf(NewsCategory.Climate),
    ),
    Telecom(
        label = "Telecom",
        feedCategoryParam = NewsCategory.Telecom.name,
        articleCategories = setOf(NewsCategory.Telecom),
    ),
    Science(
        label = "Science",
        feedCategoryParam = "Science",
        articleCategories = setOf(NewsCategory.Science, NewsCategory.Space, NewsCategory.Robotics),
    ),
    Money(
        label = "Money",
        feedCategoryParam = "Finance",
        articleCategories = setOf(NewsCategory.Finance, NewsCategory.FinTech, NewsCategory.Business),
    ),
    World(
        label = "World",
        feedCategoryParam = "WorldNews",
        articleCategories = setOf(NewsCategory.WorldNews),
    ),
    ;

    companion object {
        fun fromLabel(label: String): DiscoverCategory? =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) }
    }
}

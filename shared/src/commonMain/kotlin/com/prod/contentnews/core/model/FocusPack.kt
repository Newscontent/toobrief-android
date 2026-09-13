package com.prod.contentnews.core.model

/**
 * Free Exam Focus Pack — offline revision set of exam/jobs/policy briefs.
 * Premium gating can wrap [isPremium] later without changing the pack model.
 */
data class FocusPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryNames: Set<String>,
    val isPremium: Boolean = false,
    val targetCount: Int = 25,
) {
    companion object {
        val examFocus = FocusPack(
            id = "exam-focus",
            title = "Exam Focus Pack",
            subtitle = "Education, Jobs & Policies — offline revision set",
            categoryNames = setOf(
                NewsCategory.Education.name,
                NewsCategory.Jobs.name,
                NewsCategory.GovernmentPolicies.name,
                NewsCategory.GovernmentSchemes.name,
            ),
            isPremium = false,
            targetCount = 25,
        )

        val catalog: List<FocusPack> = listOf(examFocus)
    }
}

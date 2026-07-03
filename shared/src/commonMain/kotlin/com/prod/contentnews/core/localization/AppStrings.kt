package com.prod.contentnews.core.localization

import com.prod.contentnews.core.model.AppLanguage

data class AppStrings(
    val feed: String,
    val discover: String,
    val saved: String,
    val profile: String,
)

object LocalizedStrings {
    fun forLanguage(language: AppLanguage): AppStrings =
        when (language) {
            AppLanguage.Hindi -> AppStrings(
                feed = "Feed",
                discover = "Discover",
                saved = "Saved",
                profile = "Profile",
            )
            else -> AppStrings(
                feed = "Feed",
                discover = "Discover",
                saved = "Saved",
                profile = "Profile",
            )
        }
}

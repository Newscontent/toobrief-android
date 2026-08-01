package com.prod.contentnews.core.localization

import com.prod.contentnews.core.model.AppLanguage

data class AppStrings(
    val feed: String,
    val discover: String,
    val saved: String,
    val profile: String,
    val listen: String,
    val stopListening: String,
    val back: String,
    val openOriginalSource: String,
    val saveArticle: String,
    val removeSaved: String,
    val share: String,
    val articleUnavailable: String,
    val showMore: String,
    val clearTake: String,
    val clearTakeBadge: String,
)

object LocalizedStrings {
    fun forLanguage(language: AppLanguage): AppStrings =
        when (language) {
            AppLanguage.Hindi -> AppStrings(
                feed = "फ़ीड",
                discover = "खोजें",
                saved = "सहेजे",
                profile = "प्रोफ़ाइल",
                listen = "सुनें",
                stopListening = "बंद करें",
                back = "वापस",
                openOriginalSource = "मूल स्रोत खोलें",
                saveArticle = "सेव करें",
                removeSaved = "सेव हटाएँ",
                share = "शेयर",
                articleUnavailable = "लेख ऑफ़लाइन उपलब्ध नहीं है।",
                showMore = "और दिखाएँ",
                clearTake = "ClearTake",
                clearTakeBadge = "ClearTake",
            )
            AppLanguage.Marathi -> AppStrings(
                feed = "फीड",
                discover = "शोधा",
                saved = "जतन",
                profile = "प्रोफाइल",
                listen = "ऐका",
                stopListening = "थांबवा",
                back = "मागे",
                openOriginalSource = "मूळ स्रोत उघडा",
                saveArticle = "जतन करा",
                removeSaved = "जतन काढा",
                share = "शेअर",
                articleUnavailable = "लेख ऑफलाइन उपलब्ध नाही.",
                showMore = "अधिक दाखवा",
                clearTake = "ClearTake",
                clearTakeBadge = "ClearTake",
            )
            else -> AppStrings(
                feed = "Feed",
                discover = "Discover",
                saved = "Saved",
                profile = "Profile",
                listen = "Listen",
                stopListening = "Stop listening",
                back = "Back",
                openOriginalSource = "Open original source",
                saveArticle = "Save article",
                removeSaved = "Remove saved",
                share = "Share",
                articleUnavailable = "Article unavailable offline.",
                showMore = "Show more",
                clearTake = "ClearTake",
                clearTakeBadge = "ClearTake",
            )
        }
}

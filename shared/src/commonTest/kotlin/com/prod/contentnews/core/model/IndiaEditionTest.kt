package com.prod.contentnews.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IndiaEditionTest {
    @Test
    fun onlyIndiaIsOfferedAsACountry() {
        assertEquals(listOf(NewsRegion.India), NewsRegion.onboardingOrder())
    }

    @Test
    fun offersFirstSixLanguagesForProductionLaunch() {
        assertEquals(
            listOf("en", "hi", "ta", "te", "mr", "bn"),
            AppLanguage.launchLanguages.map { it.languageTag },
        )
        assertEquals(AppLanguage.launchLanguages, CountryPacks.forRegion(NewsRegion.India).languages)
    }

    @Test
    fun migratesEveryLegacyRegionWithoutLosingReaderPreferences() {
        NewsRegion.entries.filter { it != NewsRegion.India }.forEach { region ->
            val original = UserNewsPreferences(
                region = region,
                city = "London",
                state = "England",
                language = AppLanguage.Hindi,
                favoriteTopics = setOf("Technology"),
                hasCompletedOnboarding = true,
                learnedStreakDays = 7,
            )
            val migrated = original.forIndiaEdition()
            assertEquals(original.copy(region = NewsRegion.India, city = null, state = null), migrated)
            assertNull(migrated.city)
            assertNull(migrated.state)
            assertEquals(migrated, migrated.forIndiaEdition())
        }
    }

    @Test
    fun preservesIndianLocationAndEverySupportedLanguage() {
        AppLanguage.launchLanguages.forEach { language ->
            val preferences = UserNewsPreferences(
                region = NewsRegion.India,
                city = "Pune",
                state = "Maharashtra",
                language = language,
            )
            assertEquals(preferences, preferences.forIndiaEdition())
        }
    }
    @Test
    fun englishLaunchProjectionPreservesReaderPreferencesAndStoredChoice() {
        val saved = UserNewsPreferences(language = AppLanguage.Hindi, city = "Pune",
            favoriteTopics = setOf("Technology"), learnedStreakDays = 7)
        val projected = saved.forEnglishLaunch()
        assertEquals(saved.copy(language = AppLanguage.English), projected)
        assertEquals(AppLanguage.Hindi, saved.language)
        assertEquals(projected, projected.forEnglishLaunch())
    }
}

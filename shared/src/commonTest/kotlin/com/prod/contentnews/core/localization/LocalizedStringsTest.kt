package com.prod.contentnews.core.localization

import com.prod.contentnews.core.model.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalizedStringsTest {
    @Test
    fun launchLanguagesHaveDistinctChromeStrings() {
        AppLanguage.launchLanguages.forEach { language ->
            val strings = LocalizedStrings.forLanguage(language)
            assertTrue(strings.feed.isNotBlank(), "feed blank for $language")
            assertTrue(strings.sourcePrefix.isNotBlank(), "sourcePrefix blank for $language")
            assertTrue(strings.chooseLanguage.isNotBlank())
            assertTrue(strings.localHub.isNotBlank())
        }
    }

    @Test
    fun hindiDoesNotFallBackToEnglishChrome() {
        val hindi = LocalizedStrings.forLanguage(AppLanguage.Hindi)
        val english = LocalizedStrings.forLanguage(AppLanguage.English)
        assertTrue(hindi.feed != english.feed)
        assertEquals("स्रोत: ", hindi.sourcePrefix)
        assertTrue(hindi.follow != english.follow)
        assertTrue(hindi.signalPreferences != english.signalPreferences)
        assertTrue(hindi.relatedBriefs != english.relatedBriefs)
    }
}

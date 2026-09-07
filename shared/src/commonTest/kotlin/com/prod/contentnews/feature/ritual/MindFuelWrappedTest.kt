package com.prod.contentnews.feature.ritual

import com.prod.contentnews.core.model.UserNewsPreferences
import kotlin.test.Test
import kotlin.test.assertTrue

class MindFuelWrappedTest {
    @Test
    fun wrappedCaptionIncludesBrandAndLink() {
        val wrapped = buildMindFuelWrapped(
            UserNewsPreferences(
                learnedStreakDays = 3,
                learnedCountToday = 4,
            ),
        )
        assertTrue(wrapped.weekKey.contains("-W"))
        assertTrue(wrapped.shareCaption.contains("Mind Fuel"))
        assertTrue(wrapped.shareCaption.contains("toobrief.com"))
        assertTrue(wrapped.cardsLearnedApprox >= 4)
    }
}

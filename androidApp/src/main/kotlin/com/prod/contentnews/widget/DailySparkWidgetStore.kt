package com.prod.contentnews.widget

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Reads the same preferences DataStore as [com.prod.contentnews.core.datastore.DataStoreUserPreferencesRepository]
 * so the home widget stays in sync with Mind Fuel progress.
 */
object DailySparkWidgetStore {
    data class Snapshot(
        val learnedToday: Int = 0,
        val streakDays: Int = 0,
    )

    private val learnedCountToday = intPreferencesKey("learned_count_today")
    private val lastLearnedDay = stringPreferencesKey("last_learned_day")
    private val learnedStreakDays = intPreferencesKey("learned_streak_days")
    private val learnedArticleIdsToday = stringSetPreferencesKey("learned_article_ids_today")

    // Keep in sync with DataStoreUserPreferencesRepository file name ("news_preferences").
    private const val DATA_STORE_NAME = "news_preferences"

    suspend fun read(context: Context): Snapshot {
        val store = PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile(DATA_STORE_NAME)
        }
        val prefs = store.data.first()
        val today = LocalDate.now().toString()
        val lastDay = prefs[lastLearnedDay]
        val sameDay = lastDay == today
        val learned = if (sameDay) {
            prefs[learnedCountToday]
                ?: prefs[learnedArticleIdsToday].orEmpty().size
        } else {
            0
        }
        return Snapshot(
            learnedToday = learned,
            streakDays = prefs[learnedStreakDays] ?: 0,
        )
    }
}

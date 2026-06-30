package com.prod.contentnews.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.newsPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "news_preferences",
)

class DataStoreUserPreferencesRepository(
    context: Context,
) : UserPreferencesRepository {
    private val dataStore = context.newsPreferencesDataStore

    override val preferences: Flow<UserNewsPreferences> =
        dataStore.data.map { preferences ->
            UserNewsPreferences(
                hiddenCategories = preferences[PreferenceKeys.hiddenCategories]
                    .orEmpty()
                    .mapNotNull { stored -> stored.toCategoryOrNull() }
                    .toSet(),
                blockedPublisherIds = preferences[PreferenceKeys.blockedPublisherIds].orEmpty(),
                blockedKeywords = preferences[PreferenceKeys.blockedKeywords].orEmpty(),
                favoriteTopics = preferences[PreferenceKeys.favoriteTopics].orEmpty(),
                dailyDigestEnabled = preferences[PreferenceKeys.dailyDigestEnabled] ?: false,
            )
        }

    override suspend fun setCategoryHidden(category: NewsCategory, hidden: Boolean) {
        updateSet(PreferenceKeys.hiddenCategories, category.name, hidden)
    }

    override suspend fun setPublisherBlocked(publisherId: String, blocked: Boolean) {
        updateSet(PreferenceKeys.blockedPublisherIds, publisherId, blocked)
    }

    override suspend fun setKeywordBlocked(keyword: String, blocked: Boolean) {
        val normalized = keyword.trim().lowercase()
        if (normalized.isNotEmpty()) {
            updateSet(PreferenceKeys.blockedKeywords, normalized, blocked)
        }
    }

    override suspend fun setFavoriteTopic(topic: String, favorite: Boolean) {
        val normalized = topic.trim()
        if (normalized.isNotEmpty()) {
            updateSet(PreferenceKeys.favoriteTopics, normalized, favorite)
        }
    }

    override suspend fun setDailyDigestEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.dailyDigestEnabled] = enabled
        }
    }

    private suspend fun updateSet(key: Preferences.Key<Set<String>>, value: String, enabled: Boolean) {
        dataStore.edit { preferences ->
            val current = preferences[key].orEmpty()
            preferences[key] = if (enabled) current + value else current - value
        }
    }
}

private object PreferenceKeys {
    val hiddenCategories = stringSetPreferencesKey("hidden_categories")
    val blockedPublisherIds = stringSetPreferencesKey("blocked_publisher_ids")
    val blockedKeywords = stringSetPreferencesKey("blocked_keywords")
    val favoriteTopics = stringSetPreferencesKey("favorite_topics")
    val dailyDigestEnabled = booleanPreferencesKey("daily_digest_enabled")
}

private fun String.toCategoryOrNull(): NewsCategory? =
    runCatching { NewsCategory.valueOf(this) }.getOrNull()

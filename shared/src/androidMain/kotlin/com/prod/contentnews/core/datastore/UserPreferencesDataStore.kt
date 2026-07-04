package com.prod.contentnews.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.newsPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "news_preferences",
)

class DataStoreUserPreferencesRepository(
    context: Context,
) : UserPreferencesRepository {
    private val dataStore = context.newsPreferencesDataStore

    override val preferences: Flow<UserNewsPreferences> =
        dataStore.data
            .catch { throwable ->
                if (throwable is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw throwable
                }
            }
            .map { preferences ->
            UserNewsPreferences(
                hiddenCategories = preferences[PreferenceKeys.hiddenCategories]
                    .orEmpty()
                    .mapNotNull { stored -> stored.toCategoryOrNull() }
                    .toSet(),
                blockedPublisherIds = preferences[PreferenceKeys.blockedPublisherIds].orEmpty(),
                blockedKeywords = preferences[PreferenceKeys.blockedKeywords].orEmpty(),
                favoriteTopics = preferences[PreferenceKeys.favoriteTopics].orEmpty(),
                language = preferences[PreferenceKeys.language].toEnumOrDefault(AppLanguage.English),
                themeMode = preferences[PreferenceKeys.themeMode].toEnumOrDefault(AppThemeMode.System),
                textSize = preferences[PreferenceKeys.textSize].toEnumOrDefault(TextSizePreference.Default),
                isSignedIn = preferences[PreferenceKeys.isSignedIn] ?: false,
                displayName = preferences[PreferenceKeys.displayName].takeIf { it.isNotEmpty() },
                email = preferences[PreferenceKeys.email].takeIf { it.isNotEmpty() },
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

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.language] = language.name
        }
    }

    override suspend fun setThemeMode(themeMode: AppThemeMode) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.themeMode] = themeMode.name
        }
    }

    override suspend fun setTextSize(textSize: TextSizePreference) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.textSize] = textSize.name
        }
    }

    override suspend fun setSignInState(isSignedIn: Boolean, displayName: String?, email: String?) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.isSignedIn] = isSignedIn
            preferences[PreferenceKeys.displayName] = displayName ?: ""
            preferences[PreferenceKeys.email] = email ?: ""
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
    val language = stringPreferencesKey("language")
    val themeMode = stringPreferencesKey("theme_mode")
    val textSize = stringPreferencesKey("text_size")
    val isSignedIn = booleanPreferencesKey("is_signed_in")
    val displayName = stringPreferencesKey("display_name")
    val email = stringPreferencesKey("email")
}

private fun String.toCategoryOrNull(): NewsCategory? =
    runCatching { NewsCategory.valueOf(this) }.getOrNull()

private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
    this?.let { stored -> runCatching { enumValueOf<T>(stored) }.getOrNull() } ?: default

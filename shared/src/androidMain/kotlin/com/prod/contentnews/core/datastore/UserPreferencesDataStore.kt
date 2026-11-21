package com.prod.contentnews.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.PERSONALIZE_FEED_VIEW_INTERVAL
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.model.encodeFavoritePublisherLabel
import com.prod.contentnews.core.model.forIndiaEdition
import com.prod.contentnews.core.model.parseFavoritePublisherNames
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.newsPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "news_preferences",
    produceMigrations = {
        listOf(object : DataMigration<Preferences> {
            override suspend fun shouldMigrate(currentData: Preferences): Boolean =
                currentData[PreferenceKeys.region]?.let { it != NewsRegion.India.name } == true

            override suspend fun migrate(currentData: Preferences): Preferences =
                currentData.toMutablePreferences().apply {
                    this[PreferenceKeys.region] = NewsRegion.India.name
                    remove(PreferenceKeys.city)
                    remove(PreferenceKeys.state)
                }

            override suspend fun cleanUp() = Unit
        })
    },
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
                val today = LocalDate.now().toString()
                val lastLearnedDay = preferences[PreferenceKeys.lastLearnedDay]
                val sameDay = lastLearnedDay == today
                UserNewsPreferences(
                    hiddenCategories = preferences[PreferenceKeys.hiddenCategories]
                        .orEmpty()
                        .mapNotNull { stored -> stored.toCategoryOrNull() }
                        .toSet(),
                    blockedPublisherIds = preferences[PreferenceKeys.blockedPublisherIds].orEmpty(),
                    blockedKeywords = preferences[PreferenceKeys.blockedKeywords].orEmpty(),
                    favoriteTopics = preferences[PreferenceKeys.favoriteTopics].orEmpty(),
                    favoritePublisherIds = preferences[PreferenceKeys.favoritePublisherIds].orEmpty(),
                    favoritePublisherNames = parseFavoritePublisherNames(
                        preferences[PreferenceKeys.favoritePublisherLabels].orEmpty(),
                    ),
                    language = preferences[PreferenceKeys.language]
                        .toEnumOrDefault(AppLanguage.English)
                        .let { stored ->
                            if (stored in AppLanguage.launchLanguages) stored else AppLanguage.English
                        },
                    themeMode = preferences[PreferenceKeys.themeMode].toEnumOrDefault(AppThemeMode.System),
                    textSize = preferences[PreferenceKeys.textSize].toEnumOrDefault(TextSizePreference.Default),
                    videoWifiOnly = preferences[PreferenceKeys.videoWifiOnly] ?: false,
                    hasCompletedOnboarding = preferences[PreferenceKeys.hasCompletedOnboarding] ?: false,
                    region = preferences[PreferenceKeys.region].toEnumOrDefault(NewsRegion.India),
                    city = preferences[PreferenceKeys.city]?.trim()?.takeIf { it.isNotEmpty() },
                    state = preferences[PreferenceKeys.state]?.trim()?.takeIf { it.isNotEmpty() },
                    notificationsEnabled = preferences[PreferenceKeys.notificationsEnabled] ?: true,
                    notificationTopics = preferences[PreferenceKeys.notificationTopics].orEmpty(),
                    recentSearches = preferences[PreferenceKeys.recentSearches]
                        ?.split("|")
                        ?.filter { term -> term.isNotBlank() }
                        .orEmpty(),
                    learnedStreakDays = preferences[PreferenceKeys.learnedStreakDays] ?: 0,
                    learnedCountToday = if (sameDay) {
                        preferences[PreferenceKeys.learnedCountToday] ?: 0
                    } else {
                        0
                    },
                    lastLearnedDay = lastLearnedDay,
                    learnedArticleIdsToday = if (sameDay) {
                        preferences[PreferenceKeys.learnedArticleIdsToday].orEmpty()
                    } else {
                        emptySet()
                    },
                    hasCompletedRitualOnboarding =
                        preferences[PreferenceKeys.hasCompletedRitualOnboarding] ?: false,
                    ritualGoalReason = preferences[PreferenceKeys.ritualGoalReason],
                    ritualCompletedDays = preferences[PreferenceKeys.ritualCompletedDays].orEmpty(),
                    pendingReferrerUserId = preferences[PreferenceKeys.pendingReferrerUserId]
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() },
                    hasMindFuelForTwoBadge =
                        preferences[PreferenceKeys.hasMindFuelForTwoBadge] ?: false,
                    promptShareAfterLearn =
                        preferences[PreferenceKeys.promptShareAfterLearn] ?: false,
                    lastWrappedWeekKey = preferences[PreferenceKeys.lastWrappedWeekKey]
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() },
                    ratePromptCompleted =
                        preferences[PreferenceKeys.ratePromptCompleted] ?: false,
                    ratePromptSnoozeUntilEpochMs =
                        preferences[PreferenceKeys.ratePromptSnoozeUntilEpochMs] ?: 0L,
                    ratePromptSnoozeCount =
                        preferences[PreferenceKeys.ratePromptSnoozeCount] ?: 0,
                    interestPromptStoriesSince =
                        preferences[PreferenceKeys.interestPromptStoriesSince] ?: 0,
                    interestPromptNextAt =
                        preferences[PreferenceKeys.interestPromptNextAt]
                            ?.coerceAtLeast(PERSONALIZE_FEED_VIEW_INTERVAL)
                            ?: PERSONALIZE_FEED_VIEW_INTERVAL,
                    lastInterestPromptEpochMs =
                        preferences[PreferenceKeys.lastInterestPromptEpochMs] ?: 0L,
                    locationPromptDismissed =
                        preferences[PreferenceKeys.locationPromptDismissed] ?: false,
                    locationPromptLastShownEpochMs =
                        preferences[PreferenceKeys.locationPromptLastShownEpochMs] ?: 0L,
                ).forIndiaEdition()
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

    override suspend fun setPublisherFollowed(
        publisherId: String,
        followed: Boolean,
        displayName: String?,
    ) {
        val normalized = publisherId.trim()
        if (normalized.isEmpty()) return
        dataStore.edit { preferences ->
            val ids = preferences[PreferenceKeys.favoritePublisherIds].orEmpty()
            preferences[PreferenceKeys.favoritePublisherIds] =
                if (followed) ids + normalized else ids - normalized

            val labels = preferences[PreferenceKeys.favoritePublisherLabels].orEmpty()
                .filterNot { it.startsWith("$normalized||") }
                .toMutableSet()
            if (followed) {
                val name = displayName?.trim().orEmpty()
                if (name.isNotEmpty()) {
                    labels += encodeFavoritePublisherLabel(normalized, name)
                }
            }
            preferences[PreferenceKeys.favoritePublisherLabels] = labels
        }
    }

    override suspend fun setFavoriteTopics(topics: Set<String>) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.favoriteTopics] = topics
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        val allowed = if (language in AppLanguage.launchLanguages) language else AppLanguage.English
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.language] = allowed.name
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

    override suspend fun setVideoWifiOnly(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.videoWifiOnly] = enabled
        }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.hasCompletedOnboarding] = completed
        }
    }

    override suspend fun setRegion(region: NewsRegion) {
        dataStore.edit { preferences ->
            val storedRegion = preferences[PreferenceKeys.region].toEnumOrDefault(NewsRegion.India)
            if (storedRegion != NewsRegion.India) {
                preferences.remove(PreferenceKeys.city)
                preferences.remove(PreferenceKeys.state)
            }
            preferences[PreferenceKeys.region] = NewsRegion.India.name
        }
    }

    override suspend fun setCity(city: String?) {
        dataStore.edit { preferences ->
            val (resolvedCity, resolvedState) = IndiaCityCatalog.resolveCityAndState(
                city,
                preferences[PreferenceKeys.state],
            )
            if (resolvedCity == null) {
                preferences.remove(PreferenceKeys.city)
            } else {
                preferences[PreferenceKeys.city] = resolvedCity
                if (!resolvedState.isNullOrBlank()) {
                    preferences[PreferenceKeys.state] = resolvedState.take(80)
                }
            }
        }
    }

    override suspend fun setState(state: String?) {
        dataStore.edit { preferences ->
            val normalized = state?.trim().orEmpty()
            if (normalized.isEmpty()) {
                preferences.remove(PreferenceKeys.state)
            } else {
                preferences[PreferenceKeys.state] = normalized.take(80)
            }
        }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.notificationsEnabled] = enabled
        }
    }

    override suspend fun setNotificationTopic(topic: String, enabled: Boolean) {
        val normalized = topic.trim()
        if (normalized.isNotEmpty()) {
            updateSet(PreferenceKeys.notificationTopics, normalized, enabled)
        }
    }

    override suspend fun addRecentSearch(query: String) {
        val normalized = query.trim()
        if (normalized.isBlank()) return
        dataStore.edit { preferences ->
            val current = preferences[PreferenceKeys.recentSearches]
                ?.split("|")
                ?.filter { term -> term.isNotBlank() }
                .orEmpty()
            val updated = listOf(normalized) + current.filter { term -> term != normalized }
            preferences[PreferenceKeys.recentSearches] = updated.take(10).joinToString("|")
        }
    }

    override suspend fun clearRecentSearches() {
        dataStore.edit { preferences ->
            preferences.remove(PreferenceKeys.recentSearches)
        }
    }

    override suspend fun completeRitualOnboarding(goalReason: String) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.hasCompletedRitualOnboarding] = true
            preferences[PreferenceKeys.ritualGoalReason] = goalReason.trim().take(120)
        }
    }

    override suspend fun setPendingReferrerUserId(referrerUserId: String?) {
        dataStore.edit { preferences ->
            val value = referrerUserId?.trim().orEmpty()
            if (value.isEmpty()) {
                preferences.remove(PreferenceKeys.pendingReferrerUserId)
            } else {
                preferences[PreferenceKeys.pendingReferrerUserId] = value.take(128)
            }
        }
    }

    override suspend fun setMindFuelForTwoBadge(unlocked: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.hasMindFuelForTwoBadge] = unlocked
        }
    }

    override suspend fun setPromptShareAfterLearn(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.promptShareAfterLearn] = enabled
        }
    }

    override suspend fun setLastWrappedWeekKey(weekKey: String?) {
        dataStore.edit { preferences ->
            val value = weekKey?.trim().orEmpty()
            if (value.isEmpty()) {
                preferences.remove(PreferenceKeys.lastWrappedWeekKey)
            } else {
                preferences[PreferenceKeys.lastWrappedWeekKey] = value.take(32)
            }
        }
    }

    override suspend fun setRatePromptCompleted(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.ratePromptCompleted] = completed
            if (completed) {
                preferences.remove(PreferenceKeys.ratePromptSnoozeUntilEpochMs)
            }
        }
    }

    override suspend fun snoozeRatePrompt(days: Int) {
        val until = System.currentTimeMillis() + days.coerceIn(1, 90) * 86_400_000L
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.ratePromptSnoozeUntilEpochMs] = until
            val snoozeCount = (preferences[PreferenceKeys.ratePromptSnoozeCount] ?: 0) + 1
            preferences[PreferenceKeys.ratePromptSnoozeCount] = snoozeCount
            // After two Laters, stop asking forever.
            if (snoozeCount >= 2) {
                preferences[PreferenceKeys.ratePromptCompleted] = true
            }
        }
    }

    override suspend fun mergeSyncedSignalState(
        favoritePublisherIds: Set<String>,
        ratePromptCompleted: Boolean,
        ratePromptSnoozeUntilEpochMs: Long,
        ratePromptSnoozeCount: Int,
        favoriteTopics: Set<String>,
        hiddenCategoryNames: Set<String>,
        blockedPublisherIds: Set<String>,
        blockedKeywords: Set<String>,
    ) {
        dataStore.edit { preferences ->
            val localPublishers = preferences[PreferenceKeys.favoritePublisherIds].orEmpty()
            preferences[PreferenceKeys.favoritePublisherIds] =
                localPublishers + favoritePublisherIds.map { it.trim() }.filter { it.isNotEmpty() }
            if (favoriteTopics.isNotEmpty()) {
                preferences[PreferenceKeys.favoriteTopics] =
                    preferences[PreferenceKeys.favoriteTopics].orEmpty() +
                        favoriteTopics.map { it.trim() }.filter { it.isNotEmpty() }
            }
            if (hiddenCategoryNames.isNotEmpty()) {
                preferences[PreferenceKeys.hiddenCategories] =
                    preferences[PreferenceKeys.hiddenCategories].orEmpty() +
                        hiddenCategoryNames.map { it.trim() }.filter { it.isNotEmpty() }
            }
            if (blockedPublisherIds.isNotEmpty()) {
                preferences[PreferenceKeys.blockedPublisherIds] =
                    preferences[PreferenceKeys.blockedPublisherIds].orEmpty() +
                        blockedPublisherIds.map { it.trim() }.filter { it.isNotEmpty() }
            }
            if (blockedKeywords.isNotEmpty()) {
                preferences[PreferenceKeys.blockedKeywords] =
                    preferences[PreferenceKeys.blockedKeywords].orEmpty() +
                        blockedKeywords.map { it.trim() }.filter { it.isNotEmpty() }
            }
            val completed =
                ratePromptCompleted || (preferences[PreferenceKeys.ratePromptCompleted] ?: false)
            preferences[PreferenceKeys.ratePromptCompleted] = completed
            val localSnooze = preferences[PreferenceKeys.ratePromptSnoozeUntilEpochMs] ?: 0L
            preferences[PreferenceKeys.ratePromptSnoozeUntilEpochMs] =
                maxOf(localSnooze, ratePromptSnoozeUntilEpochMs.coerceAtLeast(0L))
            val localCount = preferences[PreferenceKeys.ratePromptSnoozeCount] ?: 0
            preferences[PreferenceKeys.ratePromptSnoozeCount] =
                maxOf(localCount, ratePromptSnoozeCount.coerceAtLeast(0))
            if (completed) {
                preferences.remove(PreferenceKeys.ratePromptSnoozeUntilEpochMs)
            }
        }
    }

    override suspend fun bumpInterestPromptStoryCount(): Int {
        var next = 0
        dataStore.edit { preferences ->
            next = (preferences[PreferenceKeys.interestPromptStoriesSince] ?: 0) + 1
            preferences[PreferenceKeys.interestPromptStoriesSince] = next
            if (preferences[PreferenceKeys.interestPromptNextAt] == null) {
                preferences[PreferenceKeys.interestPromptNextAt] = PERSONALIZE_FEED_VIEW_INTERVAL
            }
        }
        return next
    }

    override suspend fun resetInterestPromptAfterShown(nextThreshold: Int) {
        val threshold = nextThreshold.coerceAtLeast(PERSONALIZE_FEED_VIEW_INTERVAL)
        val now = System.currentTimeMillis()
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.interestPromptStoriesSince] = 0
            preferences[PreferenceKeys.interestPromptNextAt] = threshold
            preferences[PreferenceKeys.lastInterestPromptEpochMs] = now
        }
    }

    override suspend fun setLocationPromptDismissed(dismissed: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.locationPromptDismissed] = dismissed
        }
    }

    override suspend fun setLocationPromptLastShown(epochMs: Long) {
        dataStore.edit { preferences ->
            preferences[PreferenceKeys.locationPromptLastShownEpochMs] = epochMs
        }
    }

    override suspend fun markArticleLearned(articleId: String): Boolean {
        val id = articleId.trim()
        if (id.isEmpty()) return false
        val today = LocalDate.now().toString()
        val yesterday = LocalDate.now().minusDays(1).toString()
        var ritualJustCompleted = false
        dataStore.edit { preferences ->
            val lastDay = preferences[PreferenceKeys.lastLearnedDay]
            val learnedToday = if (lastDay == today) {
                preferences[PreferenceKeys.learnedArticleIdsToday].orEmpty()
            } else {
                emptySet()
            }
            if (id in learnedToday) return@edit

            val newCount = learnedToday.size + 1
            preferences[PreferenceKeys.lastLearnedDay] = today
            preferences[PreferenceKeys.learnedArticleIdsToday] = learnedToday + id
            preferences[PreferenceKeys.learnedCountToday] = newCount

            val priorCompleted = preferences[PreferenceKeys.ritualCompletedDays].orEmpty()
            if (today !in priorCompleted && newCount >= DAILY_RITUAL_GOAL) {
                ritualJustCompleted = true
                val completedDays = priorCompleted.toMutableSet()
                completedDays.add(today)
                val pruneBefore = LocalDate.now().minusDays(60).toString()
                completedDays.removeAll { day -> day < pruneBefore }
                val previousStreak = preferences[PreferenceKeys.learnedStreakDays] ?: 0
                val newStreak = if (yesterday in priorCompleted) {
                    (previousStreak + 1).coerceAtLeast(1)
                } else {
                    1
                }
                preferences[PreferenceKeys.ritualCompletedDays] = completedDays
                preferences[PreferenceKeys.learnedStreakDays] = newStreak
            }
        }
        return ritualJustCompleted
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
    val favoritePublisherIds = stringSetPreferencesKey("favorite_publisher_ids")
    val favoritePublisherLabels = stringSetPreferencesKey("favorite_publisher_labels")
    val language = stringPreferencesKey("language")
    val themeMode = stringPreferencesKey("theme_mode")
    val textSize = stringPreferencesKey("text_size")
    val videoWifiOnly = booleanPreferencesKey("video_wifi_only")
    val hasCompletedOnboarding = booleanPreferencesKey("has_completed_onboarding")
    val region = stringPreferencesKey("region")
    val city = stringPreferencesKey("city")
    val state = stringPreferencesKey("state")
    val notificationsEnabled = booleanPreferencesKey("notifications_enabled")
    val notificationTopics = stringSetPreferencesKey("notification_topics")
    val recentSearches = stringPreferencesKey("recent_searches")
    val learnedStreakDays = intPreferencesKey("learned_streak_days")
    val learnedCountToday = intPreferencesKey("learned_count_today")
    val lastLearnedDay = stringPreferencesKey("last_learned_day")
    val learnedArticleIdsToday = stringSetPreferencesKey("learned_article_ids_today")
    val hasCompletedRitualOnboarding = booleanPreferencesKey("has_completed_ritual_onboarding")
    val ritualGoalReason = stringPreferencesKey("ritual_goal_reason")
    val ritualCompletedDays = stringSetPreferencesKey("ritual_completed_days")
    val pendingReferrerUserId = stringPreferencesKey("pending_referrer_user_id")
    val hasMindFuelForTwoBadge = booleanPreferencesKey("has_mind_fuel_for_two_badge")
    val promptShareAfterLearn = booleanPreferencesKey("prompt_share_after_learn")
    val lastWrappedWeekKey = stringPreferencesKey("last_wrapped_week_key")
    val ratePromptCompleted = booleanPreferencesKey("rate_prompt_completed")
    val ratePromptSnoozeUntilEpochMs = longPreferencesKey("rate_prompt_snooze_until_ms")
    val ratePromptSnoozeCount = intPreferencesKey("rate_prompt_snooze_count")
    val interestPromptStoriesSince = intPreferencesKey("interest_prompt_stories_since")
    val interestPromptNextAt = intPreferencesKey("interest_prompt_next_at")
    val lastInterestPromptEpochMs = longPreferencesKey("last_interest_prompt_epoch_ms")
    val locationPromptDismissed = booleanPreferencesKey("location_prompt_dismissed")
    val locationPromptLastShownEpochMs = longPreferencesKey("location_prompt_last_shown_ms")
}

private fun String.toCategoryOrNull(): NewsCategory? =
    runCatching { NewsCategory.valueOf(this) }.getOrNull()

private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
    this?.let { stored -> runCatching { enumValueOf<T>(stored) }.getOrNull() } ?: default

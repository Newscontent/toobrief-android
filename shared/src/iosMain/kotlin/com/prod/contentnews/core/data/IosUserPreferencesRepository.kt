package com.prod.contentnews.core.data

import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.PERSONALIZE_FEED_VIEW_INTERVAL
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.model.encodeFavoritePublisherLabel
import com.prod.contentnews.core.model.forIndiaEdition
import com.prod.contentnews.core.model.parseFavoritePublisherNames
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import platform.Foundation.NSUserDefaults
import kotlin.time.Clock

class IosUserPreferencesRepository : UserPreferencesRepository {
    private val defaults = NSUserDefaults.standardUserDefaults
    private val state = MutableStateFlow(load())

    override val preferences: Flow<UserNewsPreferences> = state

    override suspend fun setCategoryHidden(category: NewsCategory, hidden: Boolean) {
        update { current ->
            current.copy(
                hiddenCategories = if (hidden) {
                    current.hiddenCategories + category
                } else {
                    current.hiddenCategories - category
                },
            )
        }
    }

    override suspend fun setPublisherBlocked(publisherId: String, blocked: Boolean) {
        update { current ->
            current.copy(
                blockedPublisherIds = if (blocked) {
                    current.blockedPublisherIds + publisherId
                } else {
                    current.blockedPublisherIds - publisherId
                },
            )
        }
    }

    override suspend fun setKeywordBlocked(keyword: String, blocked: Boolean) {
        val normalized = keyword.trim().lowercase()
        if (normalized.isEmpty()) return
        update { current ->
            current.copy(
                blockedKeywords = if (blocked) {
                    current.blockedKeywords + normalized
                } else {
                    current.blockedKeywords - normalized
                },
            )
        }
    }

    override suspend fun setFavoriteTopic(topic: String, favorite: Boolean) {
        val normalized = topic.trim()
        if (normalized.isEmpty()) return
        update { current ->
            current.copy(
                favoriteTopics = if (favorite) {
                    current.favoriteTopics + normalized
                } else {
                    current.favoriteTopics - normalized
                },
            )
        }
    }

    override suspend fun setPublisherFollowed(
        publisherId: String,
        followed: Boolean,
        displayName: String?,
    ) {
        val normalized = publisherId.trim()
        if (normalized.isEmpty()) return
        update { current ->
            val names = current.favoritePublisherNames.toMutableMap()
            if (followed) {
                displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { names[normalized] = it }
            } else {
                names.remove(normalized)
            }
            current.copy(
                favoritePublisherIds = if (followed) {
                    current.favoritePublisherIds + normalized
                } else {
                    current.favoritePublisherIds - normalized
                },
                favoritePublisherNames = names,
            )
        }
    }

    override suspend fun setFavoriteTopics(topics: Set<String>) {
        update { current ->
            current.copy(
                favoriteTopics = topics.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            )
        }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        val allowed = if (language in AppLanguage.launchLanguages) language else AppLanguage.English
        update { current -> current.copy(language = allowed) }
    }

    override suspend fun setThemeMode(themeMode: AppThemeMode) {
        update { current -> current.copy(themeMode = themeMode) }
    }

    override suspend fun setTextSize(textSize: TextSizePreference) {
        update { current -> current.copy(textSize = textSize) }
    }

    override suspend fun setVideoWifiOnly(enabled: Boolean) {
        update { current -> current.copy(videoWifiOnly = enabled) }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        update { current -> current.copy(hasCompletedOnboarding = completed) }
    }

    override suspend fun setRegion(region: NewsRegion) {
        update { current -> current.forIndiaEdition() }
    }

    override suspend fun setCity(city: String?) {
        update { current ->
            val (resolvedCity, resolvedState) = IndiaCityCatalog.resolveCityAndState(
                city,
                current.state,
            )
            current.copy(
                city = resolvedCity,
                state = resolvedState ?: current.state,
            )
        }
    }

    override suspend fun setState(state: String?) {
        update { current ->
            current.copy(state = state?.trim()?.takeIf { it.isNotEmpty() }?.take(80))
        }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        update { current -> current.copy(notificationsEnabled = enabled) }
    }

    override suspend fun setNotificationTopic(topic: String, enabled: Boolean) {
        val normalized = topic.trim()
        if (normalized.isEmpty()) return
        update { current ->
            current.copy(
                notificationTopics = if (enabled) {
                    current.notificationTopics + normalized
                } else {
                    current.notificationTopics - normalized
                },
            )
        }
    }

    override suspend fun addRecentSearch(query: String) {
        val normalized = query.trim()
        if (normalized.isBlank()) return
        update { current ->
            current.copy(
                recentSearches = listOf(normalized) + current.recentSearches.filter { it != normalized }.take(9),
            )
        }
    }

    override suspend fun clearRecentSearches() {
        update { current -> current.copy(recentSearches = emptyList()) }
    }

    override suspend fun completeRitualOnboarding(goalReason: String) {
        update { current ->
            current.copy(
                hasCompletedRitualOnboarding = true,
                ritualGoalReason = goalReason.trim().take(120),
            )
        }
    }

    override suspend fun setPendingReferrerUserId(referrerUserId: String?) {
        update { current ->
            current.copy(
                pendingReferrerUserId = referrerUserId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            )
        }
    }

    override suspend fun setMindFuelForTwoBadge(unlocked: Boolean) {
        update { current -> current.copy(hasMindFuelForTwoBadge = unlocked) }
    }

    override suspend fun setPromptShareAfterLearn(enabled: Boolean) {
        update { current -> current.copy(promptShareAfterLearn = enabled) }
    }

    override suspend fun setLastWrappedWeekKey(weekKey: String?) {
        update { current ->
            current.copy(lastWrappedWeekKey = weekKey?.trim()?.takeIf { it.isNotEmpty() }?.take(32))
        }
    }

    override suspend fun setRatePromptCompleted(completed: Boolean) {
        update { current ->
            current.copy(
                ratePromptCompleted = completed,
                ratePromptSnoozeUntilEpochMs = if (completed) 0L else current.ratePromptSnoozeUntilEpochMs,
            )
        }
    }

    override suspend fun snoozeRatePrompt(days: Int) {
        val until = Clock.System.now().toEpochMilliseconds() +
            days.coerceIn(1, 90) * 86_400_000L
        update { current ->
            val count = current.ratePromptSnoozeCount + 1
            current.copy(
                ratePromptSnoozeUntilEpochMs = until,
                ratePromptSnoozeCount = count,
                ratePromptCompleted = count >= 2 || current.ratePromptCompleted,
            )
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
        update { current ->
            val completed = ratePromptCompleted || current.ratePromptCompleted
            val hidden = current.hiddenCategories + hiddenCategoryNames.mapNotNull { name ->
                runCatching { NewsCategory.valueOf(name.trim()) }.getOrNull()
            }
            current.copy(
                favoritePublisherIds = current.favoritePublisherIds +
                    favoritePublisherIds.map { it.trim() }.filter { it.isNotEmpty() },
                favoriteTopics = current.favoriteTopics +
                    favoriteTopics.map { it.trim() }.filter { it.isNotEmpty() },
                hiddenCategories = hidden,
                blockedPublisherIds = current.blockedPublisherIds +
                    blockedPublisherIds.map { it.trim() }.filter { it.isNotEmpty() },
                blockedKeywords = current.blockedKeywords +
                    blockedKeywords.map { it.trim() }.filter { it.isNotEmpty() },
                ratePromptCompleted = completed,
                ratePromptSnoozeUntilEpochMs = if (completed) {
                    0L
                } else {
                    maxOf(current.ratePromptSnoozeUntilEpochMs, ratePromptSnoozeUntilEpochMs.coerceAtLeast(0L))
                },
                ratePromptSnoozeCount = maxOf(
                    current.ratePromptSnoozeCount,
                    ratePromptSnoozeCount.coerceAtLeast(0),
                ),
            )
        }
    }

    override suspend fun bumpInterestPromptStoryCount(): Int {
        var next = 0
        update { current ->
            next = current.interestPromptStoriesSince + 1
            current.copy(interestPromptStoriesSince = next)
        }
        return next
    }

    override suspend fun resetInterestPromptAfterShown(nextThreshold: Int) {
        val threshold = nextThreshold.coerceAtLeast(PERSONALIZE_FEED_VIEW_INTERVAL)
        update { current ->
            current.copy(
                interestPromptStoriesSince = 0,
                interestPromptNextAt = threshold,
                lastInterestPromptEpochMs = Clock.System.now().toEpochMilliseconds(),
            )
        }
    }

    override suspend fun setLocationPromptDismissed(dismissed: Boolean) {
        update { it.copy(locationPromptDismissed = dismissed) }
    }

    override suspend fun setLocationPromptLastShown(epochMs: Long) {
        update { it.copy(locationPromptLastShownEpochMs = epochMs) }
    }

    override suspend fun markArticleLearned(articleId: String): Boolean {
        val id = articleId.trim()
        if (id.isEmpty()) return false
        val today = todayIso()
        val yesterday = yesterdayIso()
        var ritualJustCompleted = false
        update { current ->
            val sameDay = current.lastLearnedDay == today
            val learnedToday = if (sameDay) current.learnedArticleIdsToday else emptySet()
            if (id in learnedToday) return@update current
            val newCount = learnedToday.size + 1
            var streak = current.learnedStreakDays
            var completedDays = current.ritualCompletedDays
            if (today !in completedDays && newCount >= DAILY_RITUAL_GOAL) {
                ritualJustCompleted = true
                completedDays = (completedDays + today).toMutableSet()
                val pruneBefore = Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds())
                    .toLocalDateTime(TimeZone.currentSystemDefault())
                    .date
                    .minus(60, DateTimeUnit.DAY)
                    .toString()
                completedDays.removeAll { day -> day < pruneBefore }
                streak = if (yesterday in current.ritualCompletedDays) {
                    (current.learnedStreakDays + 1).coerceAtLeast(1)
                } else {
                    1
                }
            }
            current.copy(
                learnedStreakDays = streak,
                learnedCountToday = newCount,
                lastLearnedDay = today,
                learnedArticleIdsToday = learnedToday + id,
                ritualCompletedDays = completedDays,
            )
        }
        return ritualJustCompleted
    }

    private fun update(transform: (UserNewsPreferences) -> UserNewsPreferences) {
        val next = transform(state.value)
        state.value = next
        persist(next)
    }

    private fun persist(prefs: UserNewsPreferences) {
        runCatching {
            val encoded = json.encodeToString(IosPrefsSnapshot.serializer(), prefs.toSnapshot())
            defaults.setObject(encoded, PREFS_KEY)
        }
    }

    private fun load(): UserNewsPreferences {
        val raw = defaults.stringForKey(PREFS_KEY)
            ?: defaults.stringForKey(LEGACY_PREFS_KEY)?.also {
                defaults.setObject(it, PREFS_KEY)
                defaults.removeObjectForKey(LEGACY_PREFS_KEY)
            }
            ?: return UserNewsPreferences()
        val snapshot = runCatching {
            json.decodeFromString(IosPrefsSnapshot.serializer(), raw)
        }.getOrNull() ?: return UserNewsPreferences()
        val today = todayIso()
        val sameDay = snapshot.lastLearnedDay == today
        return snapshot.toPreferences(sameDay).forIndiaEdition().also { persist(it) }
    }

    private companion object {
        const val PREFS_KEY = "toobrief_user_preferences_json"
        const val LEGACY_PREFS_KEY = "eyenewz_user_preferences_json"
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun todayIso(): String =
            Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds())
                .toLocalDateTime(TimeZone.currentSystemDefault())
                .date
                .toString()

        fun yesterdayIso(): String =
            Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds())
                .toLocalDateTime(TimeZone.currentSystemDefault())
                .date
                .minus(1, DateTimeUnit.DAY)
                .toString()
    }
}

@Serializable
private data class IosPrefsSnapshot(
    val hiddenCategories: List<String> = emptyList(),
    val blockedPublisherIds: List<String> = emptyList(),
    val blockedKeywords: List<String> = emptyList(),
    val favoriteTopics: List<String> = emptyList(),
    val favoritePublisherIds: List<String> = emptyList(),
    val favoritePublisherLabels: List<String> = emptyList(),
    val language: String = AppLanguage.English.name,
    val themeMode: String = AppThemeMode.System.name,
    val textSize: String = TextSizePreference.Default.name,
    val videoWifiOnly: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val region: String = NewsRegion.India.name,
    val city: String? = null,
    val state: String? = null,
    val notificationsEnabled: Boolean = true,
    val notificationTopics: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val learnedStreakDays: Int = 0,
    val learnedCountToday: Int = 0,
    val lastLearnedDay: String? = null,
    val learnedArticleIdsToday: List<String> = emptyList(),
    val hasCompletedRitualOnboarding: Boolean = false,
    val ritualGoalReason: String? = null,
    val ritualCompletedDays: List<String> = emptyList(),
    val pendingReferrerUserId: String? = null,
    val hasMindFuelForTwoBadge: Boolean = false,
    val promptShareAfterLearn: Boolean = false,
    val lastWrappedWeekKey: String? = null,
    val ratePromptCompleted: Boolean = false,
    val ratePromptSnoozeUntilEpochMs: Long = 0L,
    val ratePromptSnoozeCount: Int = 0,
    val interestPromptStoriesSince: Int = 0,
    val interestPromptNextAt: Int = PERSONALIZE_FEED_VIEW_INTERVAL,
    val lastInterestPromptEpochMs: Long = 0L,
    val locationPromptDismissed: Boolean = false,
    val locationPromptLastShownEpochMs: Long = 0L,
)

private fun UserNewsPreferences.toSnapshot(): IosPrefsSnapshot = IosPrefsSnapshot(
    hiddenCategories = hiddenCategories.map { it.name },
    blockedPublisherIds = blockedPublisherIds.toList(),
    blockedKeywords = blockedKeywords.toList(),
    favoriteTopics = favoriteTopics.toList(),
    favoritePublisherIds = favoritePublisherIds.toList(),
    favoritePublisherLabels = favoritePublisherNames.map { (id, name) ->
        encodeFavoritePublisherLabel(id, name)
    },
    language = language.name,
    themeMode = themeMode.name,
    textSize = textSize.name,
    videoWifiOnly = videoWifiOnly,
    hasCompletedOnboarding = hasCompletedOnboarding,
    region = region.name,
    city = city,
    state = state,
    notificationsEnabled = notificationsEnabled,
    notificationTopics = notificationTopics.toList(),
    recentSearches = recentSearches,
    learnedStreakDays = learnedStreakDays,
    learnedCountToday = learnedCountToday,
    lastLearnedDay = lastLearnedDay,
    learnedArticleIdsToday = learnedArticleIdsToday.toList(),
    hasCompletedRitualOnboarding = hasCompletedRitualOnboarding,
    ritualGoalReason = ritualGoalReason,
    ritualCompletedDays = ritualCompletedDays.toList(),
    pendingReferrerUserId = pendingReferrerUserId,
    hasMindFuelForTwoBadge = hasMindFuelForTwoBadge,
    promptShareAfterLearn = promptShareAfterLearn,
    lastWrappedWeekKey = lastWrappedWeekKey,
    ratePromptCompleted = ratePromptCompleted,
    ratePromptSnoozeUntilEpochMs = ratePromptSnoozeUntilEpochMs,
    ratePromptSnoozeCount = ratePromptSnoozeCount,
    interestPromptStoriesSince = interestPromptStoriesSince,
    interestPromptNextAt = interestPromptNextAt.coerceAtLeast(PERSONALIZE_FEED_VIEW_INTERVAL),
    lastInterestPromptEpochMs = lastInterestPromptEpochMs,
    locationPromptDismissed = locationPromptDismissed,
    locationPromptLastShownEpochMs = locationPromptLastShownEpochMs,
)

private fun IosPrefsSnapshot.toPreferences(sameDay: Boolean): UserNewsPreferences = UserNewsPreferences(
    hiddenCategories = hiddenCategories.mapNotNull { runCatching { NewsCategory.valueOf(it) }.getOrNull() }.toSet(),
    blockedPublisherIds = blockedPublisherIds.toSet(),
    blockedKeywords = blockedKeywords.toSet(),
    favoriteTopics = favoriteTopics.toSet(),
    favoritePublisherIds = favoritePublisherIds.toSet(),
    favoritePublisherNames = parseFavoritePublisherNames(favoritePublisherLabels.toSet()),
    language = runCatching { AppLanguage.valueOf(language) }.getOrDefault(AppLanguage.English)
        .let { stored -> if (stored in AppLanguage.launchLanguages) stored else AppLanguage.English },
    themeMode = runCatching { AppThemeMode.valueOf(themeMode) }.getOrDefault(AppThemeMode.System),
    textSize = runCatching { TextSizePreference.valueOf(textSize) }.getOrDefault(TextSizePreference.Default),
    videoWifiOnly = videoWifiOnly,
    hasCompletedOnboarding = hasCompletedOnboarding,
    region = runCatching { NewsRegion.valueOf(region) }.getOrDefault(NewsRegion.India),
    city = city?.trim()?.takeIf { it.isNotEmpty() },
    state = state?.trim()?.takeIf { it.isNotEmpty() },
    notificationsEnabled = notificationsEnabled,
    notificationTopics = notificationTopics.toSet(),
    recentSearches = recentSearches.filter { it.isNotBlank() },
    learnedStreakDays = learnedStreakDays,
    learnedCountToday = if (sameDay) learnedCountToday else 0,
    lastLearnedDay = lastLearnedDay,
    learnedArticleIdsToday = if (sameDay) learnedArticleIdsToday.toSet() else emptySet(),
    hasCompletedRitualOnboarding = hasCompletedRitualOnboarding,
    ritualGoalReason = ritualGoalReason,
    ritualCompletedDays = ritualCompletedDays.toSet(),
    pendingReferrerUserId = pendingReferrerUserId,
    hasMindFuelForTwoBadge = hasMindFuelForTwoBadge,
    promptShareAfterLearn = promptShareAfterLearn,
    lastWrappedWeekKey = lastWrappedWeekKey,
    ratePromptCompleted = ratePromptCompleted,
    ratePromptSnoozeUntilEpochMs = ratePromptSnoozeUntilEpochMs,
    ratePromptSnoozeCount = ratePromptSnoozeCount,
    interestPromptStoriesSince = interestPromptStoriesSince,
    interestPromptNextAt = interestPromptNextAt.coerceAtLeast(PERSONALIZE_FEED_VIEW_INTERVAL),
    lastInterestPromptEpochMs = lastInterestPromptEpochMs,
    locationPromptDismissed = locationPromptDismissed,
    locationPromptLastShownEpochMs = locationPromptLastShownEpochMs,
)

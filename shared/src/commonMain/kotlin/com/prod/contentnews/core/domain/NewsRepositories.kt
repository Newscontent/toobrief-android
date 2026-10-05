package com.prod.contentnews.core.domain

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.coroutines.flow.Flow

interface ArticleRepository {
    fun feed(preferences: UserNewsPreferences): Flow<List<Article>>
    fun savedArticles(): Flow<List<Article>>
    fun search(query: String, preferences: UserNewsPreferences): Flow<List<Article>>
    fun article(id: String): Flow<Article?>
    /** Ensures [id] is in local cache (fetch from network if missing). */
    suspend fun ensureArticle(id: String): Article?
    /**
     * Keep [articleId] in local cache across feed replace/wipe (e.g. notification deep link).
     * Call [unprotectArticle] when the overlay closes.
     */
    fun protectArticle(articleId: String)
    fun unprotectArticle(articleId: String)
    suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery = FeedQuery(),
    ): FeedRefreshResult
    suspend fun loadMore(
        preferences: UserNewsPreferences,
        query: FeedQuery = FeedQuery(),
    ): FeedLoadMoreResult
    fun hasMoreFeed(): Boolean
    fun hasMoreFeed(query: FeedQuery): Boolean = hasMoreFeed()
    suspend fun setSaved(articleId: String, saved: Boolean)
    suspend fun markRead(articleId: String)
}

data class FeedLoadMoreResult(
    val appendedCount: Int,
    val hasMore: Boolean,
    /** @deprecated Wrap-to-start removed — always false. */
    val loopToStart: Boolean = false,
    /** True when this hub has no further unseen pages from the API. */
    val exhausted: Boolean = false,
)

interface UserPreferencesRepository {
    val preferences: Flow<UserNewsPreferences>

    suspend fun setCategoryHidden(category: NewsCategory, hidden: Boolean)
    suspend fun setPublisherBlocked(publisherId: String, blocked: Boolean)
    suspend fun setKeywordBlocked(keyword: String, blocked: Boolean)
    suspend fun setFavoriteTopic(topic: String, favorite: Boolean)
    /** Follow / unfollow a publisher for Mix boost. [displayName] is stored for Profile. */
    suspend fun setPublisherFollowed(
        publisherId: String,
        followed: Boolean,
        displayName: String? = null,
    )
    /** Replace the full favoriteTopics set (InterestCard expand + sync). */
    suspend fun setFavoriteTopics(topics: Set<String>)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setThemeMode(themeMode: AppThemeMode)
    suspend fun setTextSize(textSize: TextSizePreference)
    suspend fun setVideoWifiOnly(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean = true)
    suspend fun setRegion(region: NewsRegion)
    suspend fun setCity(city: String?)
    suspend fun setState(state: String?)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun setNotificationTopic(topic: String, enabled: Boolean)
    suspend fun addRecentSearch(query: String)
    suspend fun clearRecentSearches()
    suspend fun markArticleLearned(articleId: String): Boolean
    suspend fun completeRitualOnboarding(goalReason: String)
    suspend fun setPendingReferrerUserId(referrerUserId: String?)
    suspend fun setMindFuelForTwoBadge(unlocked: Boolean)
    suspend fun setPromptShareAfterLearn(enabled: Boolean)
    suspend fun setLastWrappedWeekKey(weekKey: String?)
    suspend fun setRatePromptCompleted(completed: Boolean = true)
    suspend fun snoozeRatePrompt(days: Int = 14)
    /** Merge Follow + rate-prompt (+ optional account) state echoed from `/v1/sync`. */
    suspend fun mergeSyncedSignalState(
        favoritePublisherIds: Set<String>,
        ratePromptCompleted: Boolean,
        ratePromptSnoozeUntilEpochMs: Long,
        ratePromptSnoozeCount: Int,
        favoriteTopics: Set<String> = emptySet(),
        hiddenCategoryNames: Set<String> = emptySet(),
        blockedPublisherIds: Set<String> = emptySet(),
        blockedKeywords: Set<String> = emptySet(),
    )

    suspend fun bumpInterestPromptStoryCount(): Int

    suspend fun resetInterestPromptAfterShown(nextThreshold: Int)

    suspend fun setLocationPromptDismissed(dismissed: Boolean)

    suspend fun setLocationPromptLastShown(epochMs: Long)
}

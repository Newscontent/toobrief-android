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
    suspend fun setSaved(articleId: String, saved: Boolean)
    suspend fun markRead(articleId: String)
}

data class FeedLoadMoreResult(
    val appendedCount: Int,
    val hasMore: Boolean,
    /** When true, UI should loop the pager to the first story (endless feed). */
    val loopToStart: Boolean = false,
)

interface UserPreferencesRepository {
    val preferences: Flow<UserNewsPreferences>

    suspend fun setCategoryHidden(category: NewsCategory, hidden: Boolean)
    suspend fun setPublisherBlocked(publisherId: String, blocked: Boolean)
    suspend fun setKeywordBlocked(keyword: String, blocked: Boolean)
    suspend fun setFavoriteTopic(topic: String, favorite: Boolean)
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
}

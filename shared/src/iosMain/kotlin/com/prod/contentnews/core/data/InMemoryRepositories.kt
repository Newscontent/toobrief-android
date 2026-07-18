package com.prod.contentnews.core.data

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedLoadMoreResult
import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.FakeNewsRemoteDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InMemoryArticleRepository(
    private val remoteDataSource: FakeNewsRemoteDataSource = FakeNewsRemoteDataSource(),
) : ArticleRepository {
    private val mutex = Mutex()
    private val articles = MutableStateFlow<List<Article>>(emptyList())

    private var hasMoreFeed = false

    suspend fun ensureLoaded() {
        if (articles.value.isEmpty()) {
            refresh(UserNewsPreferences())
        }
    }

    override fun feed(preferences: UserNewsPreferences): Flow<List<Article>> = articles

    override fun savedArticles(): Flow<List<Article>> =
        articles.map { list -> list.filter { it.isSaved } }

    override fun search(query: String, preferences: UserNewsPreferences): Flow<List<Article>> {
        val normalized = query.trim().lowercase()
        return articles.map { list ->
            if (normalized.isEmpty()) {
                list
            } else {
                list.filter { article ->
                    article.headline.lowercase().contains(normalized) ||
                        article.summary.lowercase().contains(normalized) ||
                        article.publisher.name.lowercase().contains(normalized)
                }
            }
        }
    }

    override fun article(id: String): Flow<Article?> =
        articles.map { list -> list.firstOrNull { it.id == id } }

    override fun hasMoreFeed(): Boolean = hasMoreFeed

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        mutex.withLock {
            val existingIds = articles.value.map { it.id }.toSet()
            val page = remoteDataSource.fetchFeedPage(
                cursor = null,
                preferences = preferences,
                deviceId = "ios",
                pageSize = 20,
                categories = query.categories,
                contentType = query.contentType,
            )
            hasMoreFeed = !page.nextCursor.isNullOrBlank()
            val remote = page.articles
            val existingById = articles.value.associateBy { it.id }
            articles.value = remote.map { article ->
                val existing = existingById[article.id]
                article.copy(
                    isSaved = existing?.isSaved ?: false,
                    isRead = existing?.isRead ?: false,
                )
            }
            return FeedRefreshResult(
                newArticleCount = remote.count { article -> article.id !in existingIds },
                totalSynced = remote.size,
            )
        }
    }

    override suspend fun loadMore(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedLoadMoreResult {
        return FeedLoadMoreResult(appendedCount = 0, hasMore = false)
    }

    override suspend fun setSaved(articleId: String, saved: Boolean) {
        mutex.withLock {
            articles.value = articles.value.map { article ->
                if (article.id == articleId) article.copy(isSaved = saved) else article
            }
        }
    }

    override suspend fun markRead(articleId: String) {
        mutex.withLock {
            articles.value = articles.value.map { article ->
                if (article.id == articleId) article.copy(isRead = true) else article
            }
        }
    }
}

class InMemoryUserPreferencesRepository : UserPreferencesRepository {
    private val mutablePreferences = MutableStateFlow(UserNewsPreferences())
    override val preferences: Flow<UserNewsPreferences> = mutablePreferences

    override suspend fun setCategoryHidden(category: NewsCategory, hidden: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(
            hiddenCategories = if (hidden) {
                mutablePreferences.value.hiddenCategories + category
            } else {
                mutablePreferences.value.hiddenCategories - category
            },
        )
    }

    override suspend fun setPublisherBlocked(publisherId: String, blocked: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(
            blockedPublisherIds = if (blocked) {
                mutablePreferences.value.blockedPublisherIds + publisherId
            } else {
                mutablePreferences.value.blockedPublisherIds - publisherId
            },
        )
    }

    override suspend fun setKeywordBlocked(keyword: String, blocked: Boolean) {
        val normalized = keyword.trim().lowercase()
        if (normalized.isEmpty()) return
        mutablePreferences.value = mutablePreferences.value.copy(
            blockedKeywords = if (blocked) {
                mutablePreferences.value.blockedKeywords + normalized
            } else {
                mutablePreferences.value.blockedKeywords - normalized
            },
        )
    }

    override suspend fun setFavoriteTopic(topic: String, favorite: Boolean) {
        val normalized = topic.trim()
        if (normalized.isEmpty()) return
        mutablePreferences.value = mutablePreferences.value.copy(
            favoriteTopics = if (favorite) {
                mutablePreferences.value.favoriteTopics + normalized
            } else {
                mutablePreferences.value.favoriteTopics - normalized
            },
        )
    }

    override suspend fun setLanguage(language: AppLanguage) {
        mutablePreferences.value = mutablePreferences.value.copy(language = language)
    }

    override suspend fun setThemeMode(themeMode: AppThemeMode) {
        mutablePreferences.value = mutablePreferences.value.copy(themeMode = themeMode)
    }

    override suspend fun setTextSize(textSize: TextSizePreference) {
        mutablePreferences.value = mutablePreferences.value.copy(textSize = textSize)
    }

    override suspend fun setVideoWifiOnly(enabled: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(videoWifiOnly = enabled)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(hasCompletedOnboarding = completed)
    }

    override suspend fun setRegion(region: NewsRegion) {
        mutablePreferences.value = mutablePreferences.value.copy(region = region)
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(notificationsEnabled = enabled)
    }

    override suspend fun setNotificationTopic(topic: String, enabled: Boolean) {
        val normalized = topic.trim()
        if (normalized.isEmpty()) return
        mutablePreferences.value = mutablePreferences.value.copy(
            notificationTopics = if (enabled) {
                mutablePreferences.value.notificationTopics + normalized
            } else {
                mutablePreferences.value.notificationTopics - normalized
            },
        )
    }

    override suspend fun addRecentSearch(query: String) {
        val normalized = query.trim()
        if (normalized.isBlank()) return
        val current = mutablePreferences.value.recentSearches.filter { it != normalized }
        mutablePreferences.value = mutablePreferences.value.copy(
            recentSearches = listOf(normalized) + current.take(9),
        )
    }

    override suspend fun clearRecentSearches() {
        mutablePreferences.value = mutablePreferences.value.copy(recentSearches = emptyList())
    }

    override suspend fun markArticleLearned(articleId: String) {
        val id = articleId.trim()
        if (id.isEmpty()) return
        val current = mutablePreferences.value
        if (id in current.learnedArticleIdsToday) return
        val newCount = current.learnedCountToday + 1
        var streak = current.learnedStreakDays
        var completedDays = current.ritualCompletedDays
        if (newCount >= DAILY_RITUAL_GOAL && "today" !in completedDays) {
            completedDays = completedDays + "today"
            streak = (streak + 1).coerceAtLeast(1)
        }
        mutablePreferences.value = current.copy(
            learnedStreakDays = streak,
            learnedCountToday = newCount,
            lastLearnedDay = "today",
            learnedArticleIdsToday = current.learnedArticleIdsToday + id,
            ritualCompletedDays = completedDays,
        )
    }

    override suspend fun completeRitualOnboarding(goalReason: String) {
        mutablePreferences.value = mutablePreferences.value.copy(
            hasCompletedRitualOnboarding = true,
            ritualGoalReason = goalReason.trim().take(120),
        )
    }
}

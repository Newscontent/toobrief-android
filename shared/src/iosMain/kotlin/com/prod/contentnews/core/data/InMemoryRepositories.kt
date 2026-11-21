package com.prod.contentnews.core.data

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedLoadMoreResult
import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.domain.NotificationInboxRepository
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.InboxNotification
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.PERSONALIZE_FEED_VIEW_INTERVAL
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
    private val durableReadIds = linkedSetOf<String>()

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

    override suspend fun ensureArticle(id: String): Article? {
        articles.value.firstOrNull { it.id == id }?.let { return it }
        val remote = remoteDataSource.fetchArticle(id) ?: return null
        mutex.withLock {
            val existing = articles.value.associateBy { it.id }
            val merged = remote.copy(
                isSaved = existing[remote.id]?.isSaved ?: false,
                isRead = existing[remote.id]?.isRead == true || remote.id in durableReadIds,
            )
            articles.value = listOf(merged) + articles.value.filter { it.id != merged.id }
            return merged
        }
    }

    override fun protectArticle(articleId: String) = Unit

    override fun unprotectArticle(articleId: String) = Unit

    override fun hasMoreFeed(): Boolean = hasMoreFeed

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        mutex.withLock {
            val existingIds = articles.value.map { it.id }.toSet()
            articles.value.filter { it.isRead }.forEach { durableReadIds.add(it.id) }
            val readIds = durableReadIds.toSet()
            val unseen = ArrayList<Article>()
            val collectedIds = HashSet<String>()
            var cursor: String? = null
            var pagesFetched = 0
            while (unseen.size < 20 && pagesFetched < 5) {
                val page = remoteDataSource.fetchFeedPage(
                    cursor = cursor,
                    preferences = preferences,
                    deviceId = "ios",
                    pageSize = 20,
                    categories = query.categories,
                    contentType = query.contentType,
                )
                pagesFetched++
                hasMoreFeed = !page.nextCursor.isNullOrBlank()
                for (article in page.articles) {
                    if (article.id in readIds) continue
                    if (!collectedIds.add(article.id)) continue
                    unseen.add(article)
                    if (unseen.size >= 20) break
                }
                cursor = page.nextCursor
                if (cursor.isNullOrBlank()) break
            }
            val existingById = articles.value.associateBy { it.id }
            val unreadQueue = unseen.map { article ->
                val existing = existingById[article.id]
                article.copy(
                    isSaved = existing?.isSaved ?: false,
                    isRead = article.id in durableReadIds,
                )
            }
            val queueIds = unreadQueue.map { it.id }.toSet()
            val savedKept = articles.value.filter { it.isSaved && it.id !in queueIds }
            val next = unreadQueue + savedKept
            if (next.isNotEmpty()) {
                articles.value = next
            }
            return FeedRefreshResult(
                newArticleCount = unseen.count { article -> article.id !in existingIds },
                totalSynced = unseen.size,
            )
        }
    }

    override suspend fun loadMore(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedLoadMoreResult {
        return FeedLoadMoreResult(appendedCount = 0, hasMore = false, exhausted = true)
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
            durableReadIds.add(articleId)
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

    override suspend fun setPublisherFollowed(
        publisherId: String,
        followed: Boolean,
        displayName: String?,
    ) {
        val normalized = publisherId.trim()
        if (normalized.isEmpty()) return
        val names = mutablePreferences.value.favoritePublisherNames.toMutableMap()
        if (followed) {
            displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { names[normalized] = it }
        } else {
            names.remove(normalized)
        }
        mutablePreferences.value = mutablePreferences.value.copy(
            favoritePublisherIds = if (followed) {
                mutablePreferences.value.favoritePublisherIds + normalized
            } else {
                mutablePreferences.value.favoritePublisherIds - normalized
            },
            favoritePublisherNames = names,
        )
    }

    override suspend fun setFavoriteTopics(topics: Set<String>) {
        mutablePreferences.value = mutablePreferences.value.copy(
            favoriteTopics = topics.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
        )
    }

    override suspend fun setLanguage(language: AppLanguage) {
        val allowed = if (language in AppLanguage.launchLanguages) language else AppLanguage.English
        mutablePreferences.value = mutablePreferences.value.copy(language = allowed)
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
        mutablePreferences.value = mutablePreferences.value.copy(region = NewsRegion.India)
    }

    override suspend fun setCity(city: String?) {
        val current = mutablePreferences.value
        val (resolvedCity, resolvedState) = IndiaCityCatalog.resolveCityAndState(city, current.state)
        mutablePreferences.value = current.copy(
            city = resolvedCity,
            state = resolvedState ?: current.state,
        )
    }

    override suspend fun setState(state: String?) {
        mutablePreferences.value = mutablePreferences.value.copy(
            state = state?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
        )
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

    override suspend fun markArticleLearned(articleId: String): Boolean {
        val id = articleId.trim()
        if (id.isEmpty()) return false
        val current = mutablePreferences.value
        if (id in current.learnedArticleIdsToday) return false
        val newCount = current.learnedCountToday + 1
        var streak = current.learnedStreakDays
        var completedDays = current.ritualCompletedDays
        var ritualJustCompleted = false
        if (newCount >= DAILY_RITUAL_GOAL && "today" !in completedDays) {
            completedDays = completedDays + "today"
            streak = (streak + 1).coerceAtLeast(1)
            ritualJustCompleted = true
        }
        mutablePreferences.value = current.copy(
            learnedStreakDays = streak,
            learnedCountToday = newCount,
            lastLearnedDay = "today",
            learnedArticleIdsToday = current.learnedArticleIdsToday + id,
            ritualCompletedDays = completedDays,
        )
        return ritualJustCompleted
    }

    override suspend fun completeRitualOnboarding(goalReason: String) {
        mutablePreferences.value = mutablePreferences.value.copy(
            hasCompletedRitualOnboarding = true,
            ritualGoalReason = goalReason.trim().take(120),
        )
    }

    override suspend fun setPendingReferrerUserId(referrerUserId: String?) {
        mutablePreferences.value = mutablePreferences.value.copy(
            pendingReferrerUserId = referrerUserId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        )
    }

    override suspend fun setMindFuelForTwoBadge(unlocked: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(hasMindFuelForTwoBadge = unlocked)
    }

    override suspend fun setPromptShareAfterLearn(enabled: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(promptShareAfterLearn = enabled)
    }

    override suspend fun setLastWrappedWeekKey(weekKey: String?) {
        mutablePreferences.value = mutablePreferences.value.copy(
            lastWrappedWeekKey = weekKey?.trim()?.takeIf { it.isNotEmpty() }?.take(32),
        )
    }

    override suspend fun setRatePromptCompleted(completed: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(
            ratePromptCompleted = completed,
            ratePromptSnoozeUntilEpochMs = if (completed) 0L else mutablePreferences.value.ratePromptSnoozeUntilEpochMs,
        )
    }

    override suspend fun snoozeRatePrompt(days: Int) {
        val until = kotlin.time.Clock.System.now().toEpochMilliseconds() +
            days.coerceIn(1, 90) * 86_400_000L
        val current = mutablePreferences.value
        val count = current.ratePromptSnoozeCount + 1
        mutablePreferences.value = current.copy(
            ratePromptSnoozeUntilEpochMs = until,
            ratePromptSnoozeCount = count,
            ratePromptCompleted = count >= 2 || current.ratePromptCompleted,
        )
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
        val current = mutablePreferences.value
        val completed = ratePromptCompleted || current.ratePromptCompleted
        val hidden = current.hiddenCategories + hiddenCategoryNames.mapNotNull { name ->
            runCatching { NewsCategory.valueOf(name.trim()) }.getOrNull()
        }
        mutablePreferences.value = current.copy(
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

    override suspend fun bumpInterestPromptStoryCount(): Int {
        val next = mutablePreferences.value.interestPromptStoriesSince + 1
        mutablePreferences.value = mutablePreferences.value.copy(interestPromptStoriesSince = next)
        return next
    }

    override suspend fun resetInterestPromptAfterShown(nextThreshold: Int) {
        val threshold = nextThreshold.coerceAtLeast(PERSONALIZE_FEED_VIEW_INTERVAL)
        mutablePreferences.value = mutablePreferences.value.copy(
            interestPromptStoriesSince = 0,
            interestPromptNextAt = threshold,
            lastInterestPromptEpochMs = kotlin.time.Clock.System.now().toEpochMilliseconds(),
        )
    }

    override suspend fun setLocationPromptDismissed(dismissed: Boolean) {
        mutablePreferences.value = mutablePreferences.value.copy(locationPromptDismissed = dismissed)
    }

    override suspend fun setLocationPromptLastShown(epochMs: Long) {
        mutablePreferences.value = mutablePreferences.value.copy(locationPromptLastShownEpochMs = epochMs)
    }
}

class InMemoryNotificationInboxRepository : NotificationInboxRepository {
    private val items = MutableStateFlow<List<InboxNotification>>(emptyList())

    override val notifications: Flow<List<InboxNotification>> = items

    override suspend fun add(notification: InboxNotification) {
        val withoutDup = items.value.filterNot { it.id == notification.id }
        items.value = (listOf(notification) + withoutDup).take(100)
    }

    override suspend fun markRead(id: String) {
        items.value = items.value.map { item ->
            if (item.id == id) item.copy(isRead = true) else item
        }
    }

    override suspend fun clearAll() {
        items.value = emptyList()
    }
}

package com.prod.contentnews.core.domain

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchArticlesUseCaseTest {
    @Test
    fun blockedKeywordsAreExcludedFromResults() = runBlocking {
        val preferencesRepository = FakePreferencesRepository(
            UserNewsPreferences(blockedKeywords = setOf("rumor")),
        )
        val useCase = SearchArticlesUseCase(
            articleRepository = FakeArticleRepository(
                articles = listOf(
                    article(id = "trusted", headline = "Android releases stable tooling"),
                    article(id = "blocked", headline = "Unverified rumor spreads online"),
                ),
            ),
            preferencesRepository = preferencesRepository,
        )

        val results = useCase("android").first()

        assertEquals(listOf("trusted"), results.map { it.id })
    }
}

private class FakeArticleRepository(
    private val articles: List<Article>,
) : ArticleRepository {
    override fun feed(preferences: UserNewsPreferences): Flow<List<Article>> = flowOf(articles)

    override fun savedArticles(): Flow<List<Article>> = flowOf(emptyList())

    override fun search(query: String, preferences: UserNewsPreferences): Flow<List<Article>> =
        flowOf(articles)

    override fun article(id: String): Flow<Article?> = flowOf(articles.firstOrNull { it.id == id })

    override suspend fun ensureArticle(id: String): Article? = articles.firstOrNull { it.id == id }

    override fun protectArticle(articleId: String) = Unit

    override fun unprotectArticle(articleId: String) = Unit

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: com.prod.contentnews.core.domain.FeedQuery,
    ): FeedRefreshResult = FeedRefreshResult(0, 0)

    override suspend fun loadMore(
        preferences: UserNewsPreferences,
        query: com.prod.contentnews.core.domain.FeedQuery,
    ): FeedLoadMoreResult = FeedLoadMoreResult(0, false)

    override fun hasMoreFeed(): Boolean = false

    override suspend fun setSaved(articleId: String, saved: Boolean) = Unit

    override suspend fun markRead(articleId: String) = Unit
}

private class FakePreferencesRepository(
    initialPreferences: UserNewsPreferences,
) : UserPreferencesRepository {
    private val mutablePreferences = MutableStateFlow(initialPreferences)
    override val preferences: Flow<UserNewsPreferences> = mutablePreferences

    override suspend fun setCategoryHidden(category: NewsCategory, hidden: Boolean) = Unit
    override suspend fun setPublisherBlocked(publisherId: String, blocked: Boolean) = Unit
    override suspend fun setKeywordBlocked(keyword: String, blocked: Boolean) = Unit
    override suspend fun setFavoriteTopic(topic: String, favorite: Boolean) = Unit
    override suspend fun setPublisherFollowed(
        publisherId: String,
        followed: Boolean,
        displayName: String?,
    ) = Unit
    override suspend fun setFavoriteTopics(topics: Set<String>) = Unit
    override suspend fun setLanguage(language: AppLanguage) = Unit
    override suspend fun setThemeMode(themeMode: AppThemeMode) = Unit
    override suspend fun setTextSize(textSize: TextSizePreference) = Unit
    override suspend fun setVideoWifiOnly(enabled: Boolean) = Unit
    override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
    override suspend fun setRegion(region: com.prod.contentnews.core.model.NewsRegion) = Unit
    override suspend fun setCity(city: String?) = Unit
    override suspend fun setState(state: String?) = Unit
    override suspend fun setNotificationsEnabled(enabled: Boolean) = Unit
    override suspend fun setNotificationTopic(topic: String, enabled: Boolean) = Unit
    override suspend fun addRecentSearch(query: String) = Unit
    override suspend fun clearRecentSearches() = Unit
    override suspend fun markArticleLearned(articleId: String): Boolean = false
    override suspend fun completeRitualOnboarding(goalReason: String) = Unit
    override suspend fun setPendingReferrerUserId(referrerUserId: String?) = Unit
    override suspend fun setMindFuelForTwoBadge(unlocked: Boolean) = Unit
    override suspend fun setPromptShareAfterLearn(enabled: Boolean) = Unit
    override suspend fun setLastWrappedWeekKey(weekKey: String?) = Unit
    override suspend fun setRatePromptCompleted(completed: Boolean) = Unit
    override suspend fun snoozeRatePrompt(days: Int) = Unit
    override suspend fun bumpInterestPromptStoryCount(): Int = 0
    override suspend fun resetInterestPromptAfterShown(nextThreshold: Int) = Unit
    override suspend fun setLocationPromptDismissed(dismissed: Boolean) = Unit
    override suspend fun setLocationPromptLastShown(epochMs: Long) = Unit
    override suspend fun mergeSyncedSignalState(
        favoritePublisherIds: Set<String>,
        ratePromptCompleted: Boolean,
        ratePromptSnoozeUntilEpochMs: Long,
        ratePromptSnoozeCount: Int,
        favoriteTopics: Set<String>,
        hiddenCategoryNames: Set<String>,
        blockedPublisherIds: Set<String>,
        blockedKeywords: Set<String>,
    ) = Unit
}

private fun article(
    id: String,
    headline: String,
): Article =
    Article(
        id = id,
        headline = headline,
        summary = "A concise factual summary for a trustworthy product test.",
        originalUrl = "https://example.com/$id",
        publisher = Publisher(
            id = "example",
            name = "Example News",
            homeUrl = "https://example.com",
        ),
        publishedAtEpochMillis = 1_798_480_000_000,
        category = NewsCategory.Android,
        readingTimeMinutes = 1,
    )

package com.prod.contentnews.core.domain

import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.util.looksLikeEnglishContent
import com.prod.contentnews.util.requiresEnglishBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class ObserveTrustedFeedUseCase(
    private val articleRepository: ArticleRepository,
    private val preferencesRepository: UserPreferencesRepository,
) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<List<Article>> =
        preferencesRepository.preferences
            .flatMapLatest { preferences ->
                articleRepository.feed(preferences)
                    .map { articles ->
                        articles.filter { article -> article.matchesUserControls(preferences) }
                    }
            }
}

class ObserveSavedArticlesUseCase(
    private val articleRepository: ArticleRepository,
) {
    operator fun invoke(): Flow<List<Article>> = articleRepository.savedArticles()
}

class SearchArticlesUseCase(
    private val articleRepository: ArticleRepository,
    private val preferencesRepository: UserPreferencesRepository,
) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    operator fun invoke(query: String): Flow<List<Article>> =
        preferencesRepository.preferences
            .flatMapLatest { preferences ->
                articleRepository.search(query, preferences)
                    .map { articles ->
                        articles
                            .filter { article -> article.matchesUserControls(preferences) }
                            .sortedForPreferences(preferences)
                    }
            }
}

class ObserveArticleUseCase(
    private val articleRepository: ArticleRepository,
) {
    operator fun invoke(articleId: String): Flow<Article?> = articleRepository.article(articleId)
}

class MarkArticleReadUseCase(
    private val articleRepository: ArticleRepository,
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
) {
    suspend operator fun invoke(articleId: String) {
        articleRepository.markRead(articleId)
        newsAnalytics.recordView(articleId)
    }
}

class SaveArticleUseCase(
    private val articleRepository: ArticleRepository,
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
) {
    suspend operator fun invoke(articleId: String, saved: Boolean) {
        articleRepository.setSaved(articleId, saved)
        newsAnalytics.recordBookmark(articleId, saved)
    }
}

class RefreshNewsUseCase(
    private val articleRepository: ArticleRepository,
    private val preferencesRepository: UserPreferencesRepository,
) {
    suspend operator fun invoke(query: FeedQuery = FeedQuery(replaceLocalFeed = true)): FeedRefreshResult {
        val preferences = preferencesRepository.preferences.first()
        return articleRepository.refresh(preferences, query)
    }
}

class LoadMoreFeedUseCase(
    private val articleRepository: ArticleRepository,
    private val preferencesRepository: UserPreferencesRepository,
) {
    suspend operator fun invoke(query: FeedQuery = FeedQuery()): FeedLoadMoreResult {
        val preferences = preferencesRepository.preferences.first()
        return articleRepository.loadMore(preferences, query)
    }

    fun hasMore(): Boolean = articleRepository.hasMoreFeed()
}

private fun Article.matchesUserControls(preferences: UserNewsPreferences): Boolean {
    if (category in preferences.hiddenCategories) return false
    if (publisher.id in preferences.blockedPublisherIds) return false
    if (preferences.language.requiresEnglishBody() &&
        !looksLikeEnglishContent(headline, summary)
    ) {
        return false
    }
    if (preferences.blockedKeywords.isEmpty()) return true
    val searchableText = "$headline $summary".lowercase()
    return preferences.blockedKeywords.none { keyword ->
        searchableText.contains(keyword.lowercase())
    }
}

internal fun List<Article>.sortedByLatestFirst(): List<Article> =
    sortedWith(
        compareByDescending<Article> { it.publishedAtEpochMillis }
            .thenByDescending { it.id },
    )

private fun List<Article>.sortedForPreferences(preferences: UserNewsPreferences): List<Article> {
    if (preferences.favoriteTopics.isEmpty()) return sortedByLatestFirst()
    return sortedWith(
        compareByDescending<Article> { article -> article.preferenceScore(preferences) }
            .thenByDescending { it.publishedAtEpochMillis }
            .thenByDescending { it.id },
    )
}

private fun Article.preferenceScore(preferences: UserNewsPreferences): Int {
    val favoriteTopics = preferences.favoriteTopics.map { it.lowercase() }
    if (favoriteTopics.isEmpty()) return 0
    val searchableText = "${category.displayName} ${publisher.name} $headline $summary".lowercase()
    return favoriteTopics.count { topic -> searchableText.contains(topic) }
}

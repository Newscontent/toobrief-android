package com.prod.contentnews.core.domain

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.util.looksLikeEnglishContent
import com.prod.contentnews.util.looksLikeHindiContent
import com.prod.contentnews.util.matchesPreferredLanguage
import com.prod.contentnews.util.hasFeedVisual
import com.prod.contentnews.util.requiresEnglishBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.Dispatchers

class ObserveTrustedFeedUseCase(
    private val articleRepository: ArticleRepository,
    private val preferencesRepository: UserPreferencesRepository,
) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<List<Article>> =
        preferencesRepository.preferences
            .distinctUntilChangedBy { listOf(it.language, it.region, it.city, it.state,
                it.favoriteTopics, it.hiddenCategories, it.blockedPublisherIds, it.blockedKeywords) }
            .flatMapLatest { preferences ->
                articleRepository.feed(preferences)
                    .map { articles ->
                        // Keep the full session queue while scrolling (including already-seen).
                        // Refresh rebuilds from unread IDs only — see RoomArticleRepository.refresh.
                        articles.filter { article ->
                            article.matchesUserControls(preferences) && article.hasFeedVisual()
                        }.let { filtered ->
                            if (preferences.language.usesLatinTypography) {
                                // Double-check Latin/English sessions never keep cached Indic rows.
                                filtered.filter { article ->
                                    looksLikeEnglishContent(article.headline, article.summary)
                                }
                            } else {
                                filtered.filter { article ->
                                    article.matchesPreferredLanguage(preferences.language)
                                }
                            }
                        }
                    }
            }.flowOn(Dispatchers.Default)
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

class EnsureArticleUseCase(
    private val articleRepository: ArticleRepository,
) {
    suspend operator fun invoke(articleId: String): Article? {
        articleRepository.protectArticle(articleId)
        return articleRepository.ensureArticle(articleId)
    }

    fun releaseProtection(articleId: String) {
        articleRepository.unprotectArticle(articleId)
    }
}

class MarkArticleReadUseCase(
    private val articleRepository: ArticleRepository,
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
) {
    /** Remember actual display locally without creating an extra analytics view. */
    suspend fun rememberDisplayed(articleId: String) {
        articleRepository.markRead(articleId)
    }

    suspend operator fun invoke(articleId: String, durationMs: Long = 0) {
        articleRepository.markRead(articleId)
        newsAnalytics.recordView(articleId, durationMs)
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
    suspend operator fun invoke(query: FeedQuery = FeedQuery()): FeedRefreshResult {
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
    fun hasMore(query: FeedQuery): Boolean = articleRepository.hasMoreFeed(query)
}

private fun Article.matchesUserControls(preferences: UserNewsPreferences): Boolean {
    if (category in preferences.hiddenCategories) return false
    if (publisher.id in preferences.blockedPublisherIds) return false
    if (preferences.blockedPublisherIds.any { blocked ->
            blocked.equals(publisher.name, ignoreCase = true)
        }
    ) {
        return false
    }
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
    return sortedWith(
        compareByDescending<Article> { article -> article.preferenceScore(preferences) }
            .thenByDescending { it.publishedAtEpochMillis }
            .thenByDescending { it.id },
    )
}

private fun Article.preferenceScore(preferences: UserNewsPreferences): Int {
    var score = 0
    val favoriteTopics = preferences.favoriteTopics.map { it.lowercase() }
    if (favoriteTopics.isNotEmpty()) {
        val searchableText = "${category.displayName} ${publisher.name} $headline $summary".lowercase()
        score += favoriteTopics.count { topic -> searchableText.contains(topic) } * 10
    }
    if (id in preferences.learnedArticleIdsToday) score += 4
    if (isRead) score -= 2
    // Prefer Hindi-script briefs when the user chose Hindi.
    if (preferences.language == AppLanguage.Hindi || preferences.language == AppLanguage.Marathi) {
        score += if (looksLikeHindiContent(headline, summary)) 12 else 0
    } else if (!preferences.language.usesLatinTypography &&
        matchesPreferredLanguage(preferences.language)
    ) {
        score += 12
    }
    return score
}

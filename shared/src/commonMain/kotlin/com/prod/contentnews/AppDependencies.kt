package com.prod.contentnews

import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.ObserveArticleUseCase
import com.prod.contentnews.core.domain.ObserveSavedArticlesUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.auth.AuthRepository

data class AppDependencies(
    val apiBaseUrl: String,
    val observeTrustedFeed: ObserveTrustedFeedUseCase,
    val observeSavedArticles: ObserveSavedArticlesUseCase,
    val observeArticle: ObserveArticleUseCase,
    val searchArticles: SearchArticlesUseCase,
    val saveArticle: SaveArticleUseCase,
    val markArticleRead: MarkArticleReadUseCase,
    val refreshNews: RefreshNewsUseCase,
    val preferencesRepository: UserPreferencesRepository,
    val authRepository: AuthRepository,
    val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
)

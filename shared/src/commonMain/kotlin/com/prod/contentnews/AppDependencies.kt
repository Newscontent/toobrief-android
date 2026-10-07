package com.prod.contentnews

import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.domain.EnsureArticleUseCase
import com.prod.contentnews.core.domain.LoadMoreFeedUseCase
import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.NotificationInboxRepository
import com.prod.contentnews.core.domain.ObserveArticleUseCase
import com.prod.contentnews.core.domain.ObserveSavedArticlesUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NewsRemoteDataSource
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.feature.feedback.FeedbackRepository
import com.prod.contentnews.platform.ArticleSpeechReader
import com.prod.contentnews.platform.NoOpArticleSpeechReader

data class AppDependencies(
    val apiBaseUrl: String,
    val observeTrustedFeed: ObserveTrustedFeedUseCase,
    val observeSavedArticles: ObserveSavedArticlesUseCase,
    val observeArticle: ObserveArticleUseCase,
    val ensureArticle: EnsureArticleUseCase,
    val searchArticles: SearchArticlesUseCase,
    val saveArticle: SaveArticleUseCase,
    val markArticleRead: MarkArticleReadUseCase,
    val refreshNews: RefreshNewsUseCase,
    val loadMoreFeed: LoadMoreFeedUseCase,
    val preferencesRepository: UserPreferencesRepository,
    val authRepository: AuthRepository,
    val notificationInbox: NotificationInboxRepository,
    val feedbackRepository: FeedbackRepository,
    val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
    val remoteDataSource: NewsRemoteDataSource? = null,
    val articleSpeechReader: ArticleSpeechReader = NoOpArticleSpeechReader(),
    val deviceIdProvider: suspend () -> String = { "" },
    val protectReadingArticle: (String?) -> Unit = {},
)

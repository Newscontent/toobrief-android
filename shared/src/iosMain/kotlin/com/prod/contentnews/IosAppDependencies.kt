package com.prod.contentnews

import com.prod.contentnews.core.auth.IosAuthRepository
import com.prod.contentnews.core.data.IosArticleRepository
import com.prod.contentnews.core.data.IosNotificationInboxRepository
import com.prod.contentnews.core.data.IosUserPreferencesRepository
import com.prod.contentnews.core.device.DeviceIdProvider
import com.prod.contentnews.core.domain.EnsureArticleUseCase
import com.prod.contentnews.core.domain.LoadMoreFeedUseCase
import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.ObserveArticleUseCase
import com.prod.contentnews.core.domain.ObserveSavedArticlesUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.network.FakeNewsRemoteDataSource
import com.prod.contentnews.core.network.KtorNewsAnalytics
import com.prod.contentnews.core.network.KtorNewsRemoteDataSource
import com.prod.contentnews.core.network.NewsRemoteDataSource
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.feature.feedback.IosFeedbackRepository
import com.prod.contentnews.platform.createArticleSpeechReader

fun createIosAppDependencies(): AppDependencies {
    val apiBaseUrl = IosBuildConfig.NEWS_API_BASE_URL.trimEnd('/')
    val apiKey = IosBuildConfig.NEWS_API_KEY
    val useFakeRemote = IosBuildConfig.USE_FAKE_NEWS
    val deviceIdProvider = DeviceIdProvider()
    val authRepository = IosAuthRepository()
    val newsAnalytics = if (useFakeRemote) {
        NoOpNewsAnalytics
    } else {
        KtorNewsAnalytics(
            baseUrl = apiBaseUrl,
            apiKey = apiKey,
            deviceIdProvider = { deviceIdProvider.deviceId() },
            idTokenProvider = { authRepository.getIdToken() },
        )
    }
    val remoteDataSource: NewsRemoteDataSource = if (useFakeRemote) {
        FakeNewsRemoteDataSource()
    } else {
        KtorNewsRemoteDataSource(
            baseUrl = apiBaseUrl,
            apiKey = apiKey,
            allowFakeFallback = false,
        )
    }
    val preferencesRepository = IosUserPreferencesRepository()
    val inboxRepository = IosNotificationInboxRepository()
    val feedbackRepository = IosFeedbackRepository()
    val articleRepository = IosArticleRepository(
        remoteFeedPage = { cursor, preferences, deviceId, pageSize, categories, contentType, skipRss ->
            remoteDataSource.fetchFeedPage(
                cursor = cursor,
                preferences = preferences,
                deviceId = deviceId,
                pageSize = pageSize,
                categories = categories,
                contentType = contentType,
                skipRssOverlay = skipRss,
            )
        },
        remoteSearch = { query, preferences, deviceId ->
            remoteDataSource.searchArticles(query, preferences, deviceId)
        },
        remoteArticle = { articleId ->
            remoteDataSource.fetchArticle(articleId)
        },
        remoteSync = { deviceId, preferences ->
            val token = runCatching { authRepository.getIdToken(forceRefresh = false) }.getOrNull()
            val echoed = remoteDataSource.syncUserState(
                deviceId = deviceId,
                preferences = preferences,
                firebaseIdToken = token,
            )
            if (echoed != null && echoed.accepted) {
                preferencesRepository.mergeSyncedSignalState(
                    favoritePublisherIds = echoed.favoritePublisherIds.toSet(),
                    ratePromptCompleted = echoed.ratePromptCompleted,
                    ratePromptSnoozeUntilEpochMs = echoed.ratePromptSnoozeUntilEpochMs,
                    ratePromptSnoozeCount = echoed.ratePromptSnoozeCount,
                    favoriteTopics = echoed.favoriteTopics.toSet(),
                    hiddenCategoryNames = echoed.hiddenCategories.toSet(),
                    blockedPublisherIds = echoed.blockedPublisherIds.toSet(),
                    blockedKeywords = echoed.blockedKeywords.toSet(),
                )
            }
        },
        deviceIdProvider = { deviceIdProvider.deviceId() },
    )

    return AppDependencies(
        apiBaseUrl = apiBaseUrl,
        observeTrustedFeed = ObserveTrustedFeedUseCase(
            articleRepository = articleRepository,
            preferencesRepository = preferencesRepository,
        ),
        observeSavedArticles = ObserveSavedArticlesUseCase(articleRepository),
        observeArticle = ObserveArticleUseCase(articleRepository),
        ensureArticle = EnsureArticleUseCase(articleRepository),
        searchArticles = SearchArticlesUseCase(
            articleRepository = articleRepository,
            preferencesRepository = preferencesRepository,
        ),
        saveArticle = SaveArticleUseCase(articleRepository, newsAnalytics),
        markArticleRead = MarkArticleReadUseCase(articleRepository, newsAnalytics),
        refreshNews = RefreshNewsUseCase(articleRepository, preferencesRepository),
        loadMoreFeed = LoadMoreFeedUseCase(articleRepository, preferencesRepository),
        preferencesRepository = preferencesRepository,
        authRepository = authRepository,
        notificationInbox = inboxRepository,
        feedbackRepository = feedbackRepository,
        newsAnalytics = newsAnalytics,
        remoteDataSource = remoteDataSource,
        articleSpeechReader = createArticleSpeechReader(),
    )
}

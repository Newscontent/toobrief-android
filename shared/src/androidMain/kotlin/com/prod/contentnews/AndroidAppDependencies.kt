package com.prod.contentnews

import android.content.Context
import androidx.room.Room
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.prod.contentnews.core.domain.EnsureArticleUseCase
import com.prod.contentnews.core.auth.AndroidAuthRepository
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.UnavailableAuthRepository
import com.prod.contentnews.core.database.ContentDatabase
import com.prod.contentnews.core.database.RoomArticleRepository
import com.prod.contentnews.core.datastore.DataStoreFeedbackRepository
import com.prod.contentnews.core.datastore.DataStoreNotificationInboxRepository
import com.prod.contentnews.core.datastore.DataStoreUserPreferencesRepository
import com.prod.contentnews.feature.feedback.FeedbackRepository
import com.prod.contentnews.core.domain.LoadMoreFeedUseCase
import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.ObserveArticleUseCase
import com.prod.contentnews.core.domain.ObserveSavedArticlesUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.network.FakeNewsRemoteDataSource
import com.prod.contentnews.core.device.DeviceIdProvider
import com.prod.contentnews.core.network.KtorNewsAnalytics
import com.prod.contentnews.core.network.KtorNewsRemoteDataSource
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.core.network.NewsRemoteDataSource
import com.prod.contentnews.platform.createArticleSpeechReader

object AndroidDependencyGraph {
    @Volatile
    private var dependencies: AppDependencies? = null

    @Volatile
    private var database: ContentDatabase? = null

    @Volatile
    private var notificationInbox: DataStoreNotificationInboxRepository? = null

    fun getNotificationInbox(context: Context): DataStoreNotificationInboxRepository {
        val appContext = context.applicationContext
        return notificationInbox ?: synchronized(this) {
            notificationInbox ?: DataStoreNotificationInboxRepository(appContext).also {
                notificationInbox = it
            }
        }
    }

    fun getDependencies(
        context: Context,
        apiBaseUrl: String,
        useFakeRemote: Boolean,
        apiKey: String = "",
    ): AppDependencies {
        val appContext = context.applicationContext
        com.prod.contentnews.platform.AndroidAppContext.application = appContext
        return dependencies ?: synchronized(this) {
            dependencies ?: buildDependencies(appContext, apiBaseUrl, useFakeRemote, apiKey).also {
                dependencies = it
            }
        }
    }

    fun getDatabase(context: Context): ContentDatabase {
        val appContext = context.applicationContext
        return database ?: synchronized(this) {
            database ?: Room.databaseBuilder(
                appContext,
                ContentDatabase::class.java,
                "trusted-news.db",
            )
                // Intentional until AutoMigrations cover Room v7 ClearTake fields.
                // Schema bumps wipe local cache (saved/read); remote feed rehydrates on refresh.
                .fallbackToDestructiveMigration(true)
                .build()
                .also { database = it }
        }
    }

    private fun buildDependencies(
        appContext: Context,
        apiBaseUrl: String,
        useFakeRemote: Boolean,
        apiKey: String,
    ): AppDependencies {
        val deviceIdProvider = DeviceIdProvider(appContext)
        val authRepository = createAuthRepository(appContext, deviceIdProvider)
        val newsAnalytics = if (useFakeRemote) {
            NoOpNewsAnalytics
        } else {
            KtorNewsAnalytics(
                baseUrl = apiBaseUrl,
                apiKey = apiKey,
                deviceIdProvider = suspend { deviceIdProvider.deviceId() },
                idTokenProvider = { authRepository.getIdToken() },
            )
        }
        val remoteDataSource: NewsRemoteDataSource = if (useFakeRemote) {
            FakeNewsRemoteDataSource()
        } else {
            KtorNewsRemoteDataSource(
                baseUrl = apiBaseUrl,
                apiKey = apiKey,
                // Never silently swap in the tiny sample deck — that looks like
                // "only 2 news" with no load-more. Use USE_FAKE_NEWS=true for samples.
                allowFakeFallback = false,
            )
        }
        val db = getDatabase(appContext)
        val preferencesRepository = DataStoreUserPreferencesRepository(appContext)
        val inboxRepository = getNotificationInbox(appContext)
        val feedbackRepository = DataStoreFeedbackRepository(
            context = appContext,
            deviceIdProvider = suspend { deviceIdProvider.deviceId() },
            remoteSubmit = { deviceId, type, body, attachmentUri ->
                remoteDataSource.submitFeedback(
                    deviceId = deviceId,
                    type = type,
                    body = body,
                    attachmentUri = attachmentUri,
                    platform = "android",
                )
            },
        )
        val articleRepository = RoomArticleRepository(
            articleDao = db.articleDao(),
            readArticleIdDao = db.readArticleIdDao(),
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
            deviceIdProvider = suspend { deviceIdProvider.deviceId() },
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
            deviceIdProvider = { deviceIdProvider.deviceId() },
            protectReadingArticle = articleRepository::protectReadingArticle,
        )
    }

    private fun createAuthRepository(context: Context, deviceIdProvider: DeviceIdProvider): AuthRepository {
        return if (FirebaseApp.getApps(context).isNotEmpty()) {
            AndroidAuthRepository(FirebaseAuth.getInstance(), onSignedOut = { deviceIdProvider.rotateIdentity() })
        } else {
            UnavailableAuthRepository()
        }
    }
}

fun createAndroidAppDependencies(
    context: Context,
    apiBaseUrl: String,
    useFakeRemote: Boolean,
    apiKey: String = "",
): AppDependencies = AndroidDependencyGraph.getDependencies(context, apiBaseUrl, useFakeRemote, apiKey)

package com.prod.contentnews

import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.IosAuthRepository
import com.prod.contentnews.core.data.InMemoryArticleRepository
import com.prod.contentnews.core.data.InMemoryUserPreferencesRepository
import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.ObserveArticleUseCase
import com.prod.contentnews.core.domain.ObserveSavedArticlesUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.LoadMoreFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.coroutines.runBlocking

fun createIosAppDependencies(): AppDependencies {
    val articleRepository = InMemoryArticleRepository()
    val preferencesRepository = InMemoryUserPreferencesRepository()
    val authRepository: AuthRepository = IosAuthRepository()

    runBlocking {
        articleRepository.refresh(UserNewsPreferences())
    }

    return AppDependencies(
        apiBaseUrl = "",
        observeTrustedFeed = ObserveTrustedFeedUseCase(
            articleRepository = articleRepository,
            preferencesRepository = preferencesRepository,
        ),
        observeSavedArticles = ObserveSavedArticlesUseCase(articleRepository),
        observeArticle = ObserveArticleUseCase(articleRepository),
        searchArticles = SearchArticlesUseCase(
            articleRepository = articleRepository,
            preferencesRepository = preferencesRepository,
        ),
        saveArticle = SaveArticleUseCase(articleRepository),
        markArticleRead = MarkArticleReadUseCase(articleRepository),
        refreshNews = RefreshNewsUseCase(articleRepository, preferencesRepository),
        loadMoreFeed = LoadMoreFeedUseCase(articleRepository, preferencesRepository),
        preferencesRepository = preferencesRepository,
        authRepository = authRepository,
    )
}

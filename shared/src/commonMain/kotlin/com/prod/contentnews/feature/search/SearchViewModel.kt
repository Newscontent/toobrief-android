package com.prod.contentnews.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.DiscoverCategory
import com.prod.contentnews.core.network.NewsRemoteDataSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SearchViewModel(
    private val searchArticles: SearchArticlesUseCase,
    private val saveArticle: SaveArticleUseCase,
    private val preferencesRepository: UserPreferencesRepository,
    private val remoteDataSource: NewsRemoteDataSource? = null,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val selectedDiscover = MutableStateFlow<DiscoverCategory?>(null)
    private val discoverArticles = MutableStateFlow<List<Article>>(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<Article>> =
        combine(query, selectedDiscover, discoverArticles) { currentQuery, discover, fetched ->
            Triple(currentQuery, discover, fetched)
        }.flatMapLatest { (currentQuery, discover, fetched) ->
            if (discover != null) {
                flowOf(fetched)
            } else {
                searchArticles(currentQuery)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val currentQuery: StateFlow<String> = query
    val selectedDiscoverCategory: StateFlow<DiscoverCategory?> = selectedDiscover
    val preferences = preferencesRepository.preferences

    fun setQuery(value: String) {
        selectedDiscover.value = null
        discoverArticles.value = emptyList()
        query.value = value
    }

    fun selectDiscover(category: DiscoverCategory?) {
        if (category == null || selectedDiscover.value == category) {
            selectedDiscover.value = null
            discoverArticles.value = emptyList()
            return
        }
        query.value = ""
        selectedDiscover.value = category
        viewModelScope.launch {
            val remote = remoteDataSource
            if (remote == null) {
                discoverArticles.value = emptyList()
                return@launch
            }
            val prefs = preferencesRepository.preferences.first()
            val page = runCatching {
                remote.fetchFeedPage(
                    cursor = null,
                    preferences = prefs,
                    categories = category.feedCategoryParam,
                    contentType = "image",
                )
            }.getOrNull()
            discoverArticles.value = page?.articles.orEmpty()
        }
    }

    fun commitRecentSearch(value: String = query.value) {
        val trimmed = value.trim()
        if (trimmed.isNotBlank()) {
            viewModelScope.launch {
                preferencesRepository.addRecentSearch(trimmed)
            }
        }
    }

    fun setSaved(articleId: String, saved: Boolean) {
        viewModelScope.launch {
            saveArticle(articleId, saved)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesRepository.clearRecentSearches()
        }
    }
}

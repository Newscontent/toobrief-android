package com.prod.contentnews.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.DiscoverCategory
import com.prod.contentnews.core.network.NewsRemoteDataSource
import com.prod.contentnews.util.hasFeedReadyBrief
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    private val trendingArticles = MutableStateFlow<List<Article>>(emptyList())
    private val searchResults = MutableStateFlow<List<Article>>(emptyList())
    private val _isDiscoverLoading = MutableStateFlow(false)
    val isDiscoverLoading: StateFlow<Boolean> = _isDiscoverLoading.asStateFlow()
    private val _isTrendingLoading = MutableStateFlow(false)
    val isTrendingLoading: StateFlow<Boolean> = _isTrendingLoading.asStateFlow()

    private var discoverGeneration = 0
    private var discoverFetchJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<Article>> =
        combine(query, selectedDiscover, discoverArticles, searchResults, trendingArticles) { currentQuery, discover, fetched, search, trending ->
            Triple(currentQuery, discover, if (discover != null) fetched else if (currentQuery.isBlank()) trending else search)
        }.flatMapLatest { (currentQuery, discover, list) ->
            when {
                discover != null -> flowOf(list)
                currentQuery.isNotBlank() -> flowOf(list)
                else -> searchArticles("").map { cached ->
                    list.ifEmpty { cached.filter { article -> article.mediaType != "video" && article.hasFeedReadyBrief() } }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val currentQuery: StateFlow<String> = query
    val selectedDiscoverCategory: StateFlow<DiscoverCategory?> = selectedDiscover
    val preferences = preferencesRepository.preferences

    init {
        loadTrending()
        viewModelScope.launch {
            query
                .combine(selectedDiscover) { currentQuery, discover -> currentQuery to discover }
                .flatMapLatest { (currentQuery, discover) ->
                    if (discover != null || currentQuery.isBlank()) {
                        emptyFlow()
                    } else {
                        searchArticles(currentQuery)
                    }
                }
                .collect { searchResults.value = it }
        }
    }

    fun setQuery(value: String) {
        selectedDiscover.value = null
        discoverArticles.value = emptyList()
        _isDiscoverLoading.value = false
        query.value = value
        if (value.isBlank()) {
            searchResults.value = emptyList()
        }
    }

    fun selectDiscover(category: DiscoverCategory?) {
        if (category == null || selectedDiscover.value == category) {
            selectedDiscover.value = null
            discoverArticles.value = emptyList()
            _isDiscoverLoading.value = false
            loadTrending()
            return
        }
        query.value = ""
        searchResults.value = emptyList()
        selectedDiscover.value = category
        discoverArticles.value = emptyList()
        val gen = ++discoverGeneration
        discoverFetchJob?.cancel()
        _isDiscoverLoading.value = true
        discoverFetchJob = viewModelScope.launch {
            try {
                val remote = remoteDataSource
                if (remote == null) {
                    if (gen == discoverGeneration) {
                        discoverArticles.value = emptyList()
                    }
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
                if (gen != discoverGeneration || selectedDiscover.value != category) return@launch
                discoverArticles.value = page?.articles.orEmpty()
            } finally {
                if (gen == discoverGeneration) {
                    _isDiscoverLoading.value = false
                }
            }
        }
    }

    private fun loadTrending() {
        val remote = remoteDataSource ?: return
        if (_isTrendingLoading.value) return
        _isTrendingLoading.value = true
        viewModelScope.launch {
            try {
                val prefs = preferencesRepository.preferences.first()
                val page = runCatching {
                    remote.fetchFeedPage(
                        cursor = null,
                        preferences = prefs,
                        contentType = "image",
                    )
                }.getOrNull()
                trendingArticles.value = page?.articles.orEmpty().filter { article ->
                    article.mediaType != "video" && article.hasFeedReadyBrief()
                }
            } finally {
                _isTrendingLoading.value = false
            }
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
            val patch: (Article) -> Article = { article ->
                if (article.id == articleId) article.copy(isSaved = saved) else article
            }
            discoverArticles.update { articles -> articles.map(patch) }
            trendingArticles.update { articles -> articles.map(patch) }
            searchResults.update { articles -> articles.map(patch) }
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesRepository.clearRecentSearches()
        }
    }
}

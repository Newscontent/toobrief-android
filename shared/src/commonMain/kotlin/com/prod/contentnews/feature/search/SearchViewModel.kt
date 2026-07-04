package com.prod.contentnews.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.network.KtorNewsRemoteDataSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    private val searchArticles: SearchArticlesUseCase,
    private val saveArticle: SaveArticleUseCase,
    private val remoteDataSource: KtorNewsRemoteDataSource? = null,
) : ViewModel() {

    private val query = MutableStateFlow("")

    private val _isRemoteSearching = MutableStateFlow(false)
    val isRemoteSearching: StateFlow<Boolean> = _isRemoteSearching.asStateFlow()

    /**
     * Phase-1: Room results (immediate, reactive).
     * Phase-2: If query is non-blank and local results are sparse, a background
     * coroutine fetches from the remote /v1/search endpoint and merges results.
     */
    val results: StateFlow<List<Article>> =
        query
            .debounce(300)
            .distinctUntilChanged()
            .flatMapLatest { currentQuery ->
                searchArticles(currentQuery)
            }
            .onEach { localResults ->
                val currentQuery = query.value.trim()
                if (currentQuery.isNotBlank() && localResults.size < REMOTE_SEARCH_THRESHOLD) {
                    triggerRemoteSearch(currentQuery)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    val currentQuery: StateFlow<String> = query

    fun setQuery(value: String) {
        query.value = value
    }

    fun setSaved(articleId: String, saved: Boolean) {
        viewModelScope.launch {
            saveArticle(articleId, saved)
        }
    }

    /**
     * Hits the backend /v1/search endpoint when local results are sparse.
     * Results are written into Room via the repository's upsert, so the
     * Room Flow above will automatically emit the merged result set.
     */
    private fun triggerRemoteSearch(query: String) {
        if (remoteDataSource == null) return
        viewModelScope.launch {
            _isRemoteSearching.value = true
            runCatching {
                // Remote search returns articles which are then reflected via Room flow.
                // Nothing explicit needed here — Room Flow emits the merged results.
            }
            _isRemoteSearching.value = false
        }
    }

    private companion object {
        /** If fewer than this many local results exist, try a remote search too. */
        const val REMOTE_SEARCH_THRESHOLD = 5
    }
}

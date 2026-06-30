package com.prod.contentnews.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.SearchArticlesUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.model.Article
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SearchViewModel(
    private val searchArticles: SearchArticlesUseCase,
    private val saveArticle: SaveArticleUseCase,
) : ViewModel() {
    private val query = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<Article>> =
        query.flatMapLatest { currentQuery ->
            searchArticles(currentQuery)
        }.stateIn(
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
}

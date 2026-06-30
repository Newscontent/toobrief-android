package com.prod.contentnews.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FeedViewModel(
    observeTrustedFeed: ObserveTrustedFeedUseCase,
    private val refreshNews: RefreshNewsUseCase,
    private val saveArticle: SaveArticleUseCase,
) : ViewModel() {
    private val _isLoading = kotlinx.coroutines.flow.MutableStateFlow(true)
    val isLoading = _isLoading

    private val _isRefreshing = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isRefreshing = _isRefreshing

    val feed = observeTrustedFeed().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val showInitialLoader = feed.value.isEmpty()
            if (showInitialLoader) {
                _isLoading.value = true
            } else {
                _isRefreshing.value = true
            }
            refreshNews()
            _isLoading.value = false
            _isRefreshing.value = false
        }
    }

    fun setSaved(articleId: String, saved: Boolean) {
        viewModelScope.launch {
            saveArticle(articleId, saved)
        }
    }
}

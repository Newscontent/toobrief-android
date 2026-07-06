package com.prod.contentnews.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.domain.LoadMoreFeedUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FeedViewModel(
    observeTrustedFeed: ObserveTrustedFeedUseCase,
    private val refreshNews: RefreshNewsUseCase,
    private val loadMoreFeed: LoadMoreFeedUseCase,
    private val saveArticle: SaveArticleUseCase,
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
) : ViewModel() {
    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore = _isLoadingMore.asStateFlow()

    private val _scrollToTopSignal = MutableStateFlow(0)
    val scrollToTopSignal = _scrollToTopSignal.asStateFlow()

    private val _loadError = MutableStateFlow(false)
    val loadError = _loadError.asStateFlow()

    private val _refreshMessage = MutableStateFlow<String?>(null)
    val refreshMessage = _refreshMessage.asStateFlow()

    private val _selectedTopic = MutableStateFlow("My Feed")
    val selectedTopic = _selectedTopic.asStateFlow()

    private val _activeVideoArticleId = MutableStateFlow<String?>(null)
    val activeVideoArticleId = _activeVideoArticleId.asStateFlow()

    private var lastRefreshEpochMillis = 0L
    private var viewTrackingJob: Job? = null
    private var lastTrackedArticleId: String? = null

    private val allArticles = observeTrustedFeed().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val feed = combine(allArticles, selectedTopic) { articles, topic ->
        filterArticlesByTopic(articles, topic)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val hasMoreFeed: Boolean
        get() = loadMoreFeed.hasMore()

    init {
        refresh()
    }

    fun selectTopic(topic: String) {
        if (_selectedTopic.value != topic) {
            _selectedTopic.value = topic
            _scrollToTopSignal.value += 1
        }
    }

    fun refreshIfStale(maxAgeMillis: Long = STALE_FEED_MILLIS) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        if (now - lastRefreshEpochMillis >= maxAgeMillis) {
            refresh()
        }
    }

    fun clearRefreshMessage() {
        _refreshMessage.value = null
    }

    fun refresh() {
        viewModelScope.launch {
            val showInitialLoader = allArticles.value.isEmpty()
            if (showInitialLoader) {
                _isLoading.value = true
            } else {
                _isRefreshing.value = true
            }
            val refreshResult = runCatching { refreshNews() }
            lastRefreshEpochMillis = kotlin.time.Clock.System.now().toEpochMilliseconds()
            val hasCachedArticles = allArticles.value.isNotEmpty()
            _loadError.value = refreshResult.isFailure && !hasCachedArticles
            when {
                refreshResult.isSuccess -> {
                    val result = refreshResult.getOrThrow()
                    _refreshMessage.value = when {
                        result.newArticleCount > 0 -> {
                            val label = if (result.newArticleCount == 1) "story" else "stories"
                            "${result.newArticleCount} new $label added"
                        }
                        else -> "You're up to date"
                    }
                    _scrollToTopSignal.value += 1
                }
                hasCachedArticles -> {
                    val detail = refreshResult.exceptionOrNull()?.message.orEmpty()
                    _refreshMessage.value = when {
                        detail.contains("401", ignoreCase = true) ||
                            detail.contains("API key", ignoreCase = true) -> detail
                        detail.contains("403") ->
                            "Server rejected this app (API key). Contact support or update the app."
                        else ->
                            "Couldn't reach the news server. Showing cached stories — pull down to retry."
                    }
                }
            }
            _isLoading.value = false
            _isRefreshing.value = false
        }
    }

    fun loadMoreIfNeeded(currentIndex: Int, totalCount: Int) {
        if (!hasMoreFeed || _isLoadingMore.value) return
        if (currentIndex < totalCount - 3) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            runCatching { loadMoreFeed() }
            _isLoadingMore.value = false
        }
    }

    fun onVisibleArticleChanged(articleId: String?) {
        _activeVideoArticleId.value = articleId
        if (articleId.isNullOrBlank() || articleId == lastTrackedArticleId) return
        viewTrackingJob?.cancel()
        val trackedId = articleId
        viewTrackingJob = viewModelScope.launch {
            delay(VIEW_DWELL_MS)
            if (_activeVideoArticleId.value == trackedId) {
                lastTrackedArticleId = trackedId
                newsAnalytics.recordView(trackedId, VIEW_DWELL_MS)
            }
        }
    }

    fun setSaved(articleId: String, saved: Boolean) {
        viewModelScope.launch {
            saveArticle(articleId, saved)
        }
    }

    fun recordShare(articleId: String) {
        viewModelScope.launch {
            newsAnalytics.recordShare(articleId)
        }
    }

    private companion object {
        const val STALE_FEED_MILLIS = 5L * 60L * 1_000L
        const val VIEW_DWELL_MS = 2_000L
    }
}

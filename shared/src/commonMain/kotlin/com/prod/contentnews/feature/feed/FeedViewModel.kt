package com.prod.contentnews.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.domain.LoadMoreFeedUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.FeedPage
import com.prod.contentnews.core.model.SharePostcard
import com.prod.contentnews.core.model.buildFeedPages
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NewsRemoteDataSource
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
    private val preferencesRepository: UserPreferencesRepository,
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
    private val authRepository: AuthRepository? = null,
    private val remoteDataSource: NewsRemoteDataSource? = null,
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

    private val _loadErrorMessage = MutableStateFlow<String?>(null)
    val loadErrorMessage = _loadErrorMessage.asStateFlow()

    private val _refreshMessage = MutableStateFlow<String?>(null)
    val refreshMessage = _refreshMessage.asStateFlow()

    private val _selectedTopic = MutableStateFlow(FeedHub.ALL_LABEL)
    val selectedTopic = _selectedTopic.asStateFlow()

    private val _ritualReadingActive = MutableStateFlow(false)
    val ritualReadingActive = _ritualReadingActive.asStateFlow()

    private val _activeVideoArticleId = MutableStateFlow<String?>(null)
    val activeVideoArticleId = _activeVideoArticleId.asStateFlow()

    val authUser = (authRepository?.getAuthState() ?: kotlinx.coroutines.flow.flowOf(null))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    private val _activePostcard = MutableStateFlow<SharePostcard?>(null)
    private val _hiddenHeroArticleIds = MutableStateFlow<Set<String>>(emptySet())

    private var lastRefreshEpochMillis = 0L
    private var viewTrackingJob: Job? = null
    private var lastTrackedArticleId: String? = null
    private var lastTrackedPostcardId: String? = null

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

    val feedPages = combine(feed, _activePostcard, _hiddenHeroArticleIds) { articles, postcard, hidden ->
        buildFeedPages(articles.filter { article -> article.id !in hidden }, postcard)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val hasMoreFeed: Boolean
        get() = loadMoreFeed.hasMore()

    init {
        // Initial refresh is triggered from FeedRoute on first composition.
    }

    fun hideArticleWithoutHero(articleId: String) {
        if (articleId.isBlank()) return
        _hiddenHeroArticleIds.value = _hiddenHeroArticleIds.value + articleId
    }

    fun selectTopic(topic: String) {
        if (_selectedTopic.value != topic) {
            if (topic != FeedHub.DailyRitual.displayName) {
                _ritualReadingActive.value = false
            }
            _selectedTopic.value = topic
            _scrollToTopSignal.value += 1
            refresh(scrollToTop = true)
        }
    }

    fun startRitualReading() {
        _ritualReadingActive.value = true
        if (_selectedTopic.value != FeedHub.DailyRitual.displayName) {
            _selectedTopic.value = FeedHub.DailyRitual.displayName
        }
        _scrollToTopSignal.value += 1
        refresh(scrollToTop = true)
    }

    fun exitRitualReading() {
        _ritualReadingActive.value = false
    }

    fun completeRitualOnboarding(goalReason: String) {
        viewModelScope.launch {
            preferencesRepository.completeRitualOnboarding(goalReason)
        }
    }

    fun refreshIfStale(maxAgeMillis: Long = STALE_FEED_MILLIS) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        if (now - lastRefreshEpochMillis >= maxAgeMillis) {
            // Stale resume should land on fresh top, not the previous learned card.
            refresh(scrollToTop = true)
        }
    }

    fun clearRefreshMessage() {
        _refreshMessage.value = null
    }

    fun refresh(scrollToTop: Boolean = true) {
        viewModelScope.launch {
            val showInitialLoader = allArticles.value.isEmpty()
            if (showInitialLoader) {
                _isLoading.value = true
            } else {
                _isRefreshing.value = true
            }
            refreshPostcards()
            // Keep previously hidden imageless cards hidden across refresh so
            // broken-URL rows cannot flicker back as "World News" placeholders.
            val feedQuery = feedQueryForTopic(_selectedTopic.value).copy(
                // Always replace unsaved cache so imageless / over-age Room rows
                // cannot stick after the server tightened feed quality.
                replaceLocalFeed = true,
            )
            val refreshResult = runCatching { refreshNews(feedQuery) }
            lastRefreshEpochMillis = kotlin.time.Clock.System.now().toEpochMilliseconds()
            val hasCachedArticles = allArticles.value.isNotEmpty()
            val failureDetail = refreshResult.exceptionOrNull()?.message.orEmpty()
            _loadError.value = refreshResult.isFailure && !hasCachedArticles
            _loadErrorMessage.value = if (refreshResult.isFailure && !hasCachedArticles) {
                formatFeedLoadError(failureDetail)
            } else {
                null
            }
            when {
                refreshResult.isSuccess -> {
                    val result = refreshResult.getOrThrow()
                    if (scrollToTop) {
                        _refreshMessage.value = when {
                            result.newArticleCount > 0 -> {
                                val label = if (result.newArticleCount == 1) "story" else "stories"
                                "${result.newArticleCount} new $label"
                            }
                            result.totalSynced > 0 -> "Showing latest for ${_selectedTopic.value}"
                            else -> "You're up to date"
                        }
                        _scrollToTopSignal.value += 1
                    }
                }
                hasCachedArticles && scrollToTop -> {
                    _refreshMessage.value = when {
                        failureDetail.contains("401", ignoreCase = true) ||
                            failureDetail.contains("API key", ignoreCase = true) -> failureDetail
                        failureDetail.contains("403") ->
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

    fun loadMoreIfNeeded(currentIndex: Int, storyCount: Int) {
        if (!hasMoreFeed || _isLoadingMore.value) return
        if (currentIndex < storyCount - 3) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            runCatching { loadMoreFeed(feedQueryForTopic(_selectedTopic.value)) }
            _isLoadingMore.value = false
        }
    }

    fun onVisiblePageChanged(page: FeedPage?) {
        when (page) {
            is FeedPage.Story -> {
                onVisibleArticleChanged(page.article.id)
            }
            is FeedPage.Postcard -> {
                _activeVideoArticleId.value = null
                val postcardId = page.postcard.id
                if (postcardId != lastTrackedPostcardId) {
                    lastTrackedPostcardId = postcardId
                    viewModelScope.launch {
                        newsAnalytics.recordPostcardView(postcardId)
                    }
                }
            }
            null -> onVisibleArticleChanged(null)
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
                preferencesRepository.markArticleLearned(trackedId)
                newsAnalytics.recordLearned(trackedId)
            }
        }
    }

    fun markLearned(articleId: String) {
        viewModelScope.launch {
            preferencesRepository.markArticleLearned(articleId)
            newsAnalytics.recordLearned(articleId)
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

    fun recordPostcardShare(postcardId: String) {
        viewModelScope.launch {
            newsAnalytics.recordPostcardShare(postcardId)
        }
    }

    fun recordAdImpression(placement: String) {
        viewModelScope.launch {
            newsAnalytics.recordAdImpression(placement)
        }
    }

    private suspend fun refreshPostcards() {
        val remote = remoteDataSource ?: return
        val cards = runCatching { remote.fetchActivePostcards() }.getOrDefault(emptyList())
        // One active creative at a time; rotate by API sort order.
        _activePostcard.value = cards.firstOrNull()
    }

    private companion object {
        const val STALE_FEED_MILLIS = 5 * 60 * 1_000L
        const val VIEW_DWELL_MS = 2_000L

        fun formatFeedLoadError(detail: String): String = when {
            detail.contains("Room cannot", ignoreCase = true) ||
                detail.contains("identity hash", ignoreCase = true) ->
                "Local news cache is out of date. Reinstall the app or clear its storage, then pull down to reload."
            detail.contains("401", ignoreCase = true) ||
                detail.contains("API key", ignoreCase = true) -> detail
            detail.contains("403", ignoreCase = true) ->
                "Server rejected this app (API key). Contact support or update the app."
            detail.contains("Cleartext", ignoreCase = true) ||
                detail.contains("CLEARTEXT", ignoreCase = true) ->
                "Blocked HTTP connection. Use HTTPS or enable local HTTP in a debug build."
            detail.isNotBlank() ->
                "Can't reach the news server. $detail"
            else ->
                "Can't reach the news server. Check your connection and pull down to retry."
        }
    }
}

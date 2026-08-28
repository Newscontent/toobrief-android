package com.prod.contentnews.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.domain.LoadMoreFeedUseCase
import com.prod.contentnews.core.domain.MarkArticleReadUseCase
import com.prod.contentnews.core.domain.ObserveTrustedFeedUseCase
import com.prod.contentnews.core.domain.RefreshNewsUseCase
import com.prod.contentnews.core.domain.SaveArticleUseCase
import com.prod.contentnews.core.domain.UserPreferencesRepository
import com.prod.contentnews.core.feed.SessionDwellBoosts
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.FeedPage
import com.prod.contentnews.core.model.SharePostcard
import com.prod.contentnews.core.model.buildFeedPages
import com.prod.contentnews.core.network.NewsAnalytics
import com.prod.contentnews.core.network.NewsRemoteDataSource
import com.prod.contentnews.core.network.NoOpNewsAnalytics
import com.prod.contentnews.platform.ArticleSpeechReader
import com.prod.contentnews.platform.NoOpArticleSpeechReader
import com.prod.contentnews.util.buildSpeakScript
import com.prod.contentnews.util.speechLanguageTag
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FeedViewModel(
    observeTrustedFeed: ObserveTrustedFeedUseCase,
    private val refreshNews: RefreshNewsUseCase,
    private val loadMoreFeed: LoadMoreFeedUseCase,
    private val saveArticle: SaveArticleUseCase,
    private val markArticleRead: MarkArticleReadUseCase,
    private val preferencesRepository: UserPreferencesRepository,
    private val newsAnalytics: NewsAnalytics = NoOpNewsAnalytics,
    private val authRepository: AuthRepository? = null,
    private val remoteDataSource: NewsRemoteDataSource? = null,
    private val articleSpeechReader: ArticleSpeechReader = NoOpArticleSpeechReader(),
) : ViewModel() {
    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore = _isLoadingMore.asStateFlow()

    private val _scrollToTopSignal = MutableStateFlow(0)
    val scrollToTopSignal = _scrollToTopSignal.asStateFlow()

    private val _loopToStartSignal = MutableStateFlow(0)
    val loopToStartSignal = _loopToStartSignal.asStateFlow()

    private val _loadError = MutableStateFlow(false)
    val loadError = _loadError.asStateFlow()

    private val _loadErrorMessage = MutableStateFlow<String?>(null)
    val loadErrorMessage = _loadErrorMessage.asStateFlow()

    private val _refreshMessage = MutableStateFlow<String?>(null)
    val refreshMessage = _refreshMessage.asStateFlow()

    private val _selectedTopic = MutableStateFlow(FeedHub.TRENDING_LABEL)
    val selectedTopic = _selectedTopic.asStateFlow()

    private val _ritualReadingActive = MutableStateFlow(false)
    val ritualReadingActive = _ritualReadingActive.asStateFlow()

    private val _sharePromptArticleId = MutableStateFlow<String?>(null)
    val sharePromptArticleId = _sharePromptArticleId.asStateFlow()

    fun consumeSharePrompt() {
        _sharePromptArticleId.value = null
    }

    private val _activeVideoArticleId = MutableStateFlow<String?>(null)
    val activeVideoArticleId = _activeVideoArticleId.asStateFlow()

    private val _speakingArticleId = MutableStateFlow<String?>(null)
    val speakingArticleId = _speakingArticleId.asStateFlow()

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
    private var speechWatchJob: Job? = null
    private var lastTrackedArticleId: String? = null
    private var lastTrackedPostcardId: String? = null
    private var visibleSinceMs: Long = 0L
    private var visiblePosition: Int = 0
    private var previousVisibleArticleId: String? = null

    private val allArticles = observeTrustedFeed().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val feed = combine(
        allArticles,
        selectedTopic,
        preferencesRepository.preferences,
    ) { articles, topic, prefs ->
        filterArticlesByTopic(articles, topic, prefs)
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
        viewModelScope.launch {
            var lastLanguage = preferencesRepository.preferences.first().language
            var lastCity = preferencesRepository.preferences.first().city
            var lastState = preferencesRepository.preferences.first().state
            preferencesRepository.preferences.collect { prefs ->
                if (prefs.language != lastLanguage || prefs.city != lastCity || prefs.state != lastState) {
                    lastLanguage = prefs.language
                    lastCity = prefs.city
                    lastState = prefs.state
                    _selectedTopic.value = FeedHub.TRENDING_LABEL
                    refresh(
                        scrollToTop = true,
                        showUserRefreshIndicator = false,
                        announceMessage = false,
                    )
                }
            }
        }
    }

    fun hideArticleWithoutHero(articleId: String) {
        if (articleId.isBlank()) return
        _hiddenHeroArticleIds.value = _hiddenHeroArticleIds.value + articleId
    }

    fun selectTopic(topic: String) {
        if (_selectedTopic.value != topic) {
            stopSpeaking()
            if (topic != FeedHub.DailyRitual.displayName) {
                _ritualReadingActive.value = false
            }
            _selectedTopic.value = topic
            _scrollToTopSignal.value += 1
            viewModelScope.launch {
                newsAnalytics.recordHubSwitch(topic)
            }
            if (topic == FeedHub.DailyRitual.displayName) {
                enterRitualReadingIfReady()
            } else {
                viewModelScope.launch {
                    val prefs = preferencesRepository.preferences.first()
                    val hasLocalForTopic = filterArticlesByTopic(allArticles.value, topic, prefs).isNotEmpty()
                    if (!hasLocalForTopic) {
                        _isLoading.value = true
                    } else if (allArticles.value.isNotEmpty()) {
                        _isLoading.value = false
                    }
                    refresh(
                        scrollToTop = true,
                        showUserRefreshIndicator = false,
                        announceMessage = false,
                        allowInitialSkeleton = !hasLocalForTopic && allArticles.value.isEmpty(),
                    )
                }
            }
        }
    }

    fun startRitualReading() {
        _ritualReadingActive.value = true
        if (_selectedTopic.value != FeedHub.DailyRitual.displayName) {
            _selectedTopic.value = FeedHub.DailyRitual.displayName
        }
        _scrollToTopSignal.value += 1
        refresh(scrollToTop = true, announceMessage = false)
    }

    fun exitRitualReading() {
        _ritualReadingActive.value = false
    }

    fun completeRitualOnboarding(goalReason: String) {
        viewModelScope.launch {
            preferencesRepository.completeRitualOnboarding(goalReason)
            startRitualReading()
        }
    }

    /** After Mind Fuel sign-in (or re-opening the hub) jump into streak posts when appropriate. */
    fun onRitualAuthReady() {
        if (_selectedTopic.value != FeedHub.DailyRitual.displayName) return
        enterRitualReadingIfReady()
    }

    private fun enterRitualReadingIfReady() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val signedIn = authUser.value != null ||
                authRepository?.getAuthState()?.first() != null
            if (signedIn &&
                prefs.hasCompletedRitualOnboarding &&
                prefs.learnedCountToday < DAILY_RITUAL_GOAL
            ) {
                startRitualReading()
            } else {
                refresh(scrollToTop = true, announceMessage = false)
            }
        }
    }

    fun refreshIfStale(maxAgeMillis: Long = STALE_FEED_MILLIS) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        if (now - lastRefreshEpochMillis >= maxAgeMillis) {
            // Rebuild unseen queue without yanking the pager mid-read.
            refresh(scrollToTop = false, showUserRefreshIndicator = false, announceMessage = false)
        }
    }

    fun clearRefreshMessage() {
        _refreshMessage.value = null
    }

    private var refreshGeneration = 0
    private val refreshGenMutex = Mutex()
    private var refreshJob: Job? = null

    /**
     * Rebuilds the feed from stories the user has not marked read yet.
     * @param scrollToTop Jump to the first unread card (PTR, cold start, topic).
     * @param showUserRefreshIndicator Pull-to-refresh spinner (never for hub swipe).
     * @param announceMessage Top banner toasts (disabled — kept for rare errors only).
     * @param allowInitialSkeleton Full-screen skeleton only when cache is empty.
     */
    fun refresh(
        scrollToTop: Boolean = true,
        showUserRefreshIndicator: Boolean = true,
        announceMessage: Boolean = false,
        allowInitialSkeleton: Boolean = true,
    ) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val gen = refreshGenMutex.withLock { ++refreshGeneration }
            val topicAtStart = _selectedTopic.value
            val showInitialLoader = allowInitialSkeleton && allArticles.value.isEmpty()
            if (showInitialLoader) {
                _isLoading.value = true
            } else if (showUserRefreshIndicator) {
                _isRefreshing.value = true
            }
            try {
                refreshPostcards()
                val feedQuery = feedQueryForTopic(topicAtStart).copy(
                    replaceLocalFeed = true,
                )
                val refreshResult = runCatching { refreshNews(feedQuery) }
                val hasCachedArticles = allArticles.value.isNotEmpty()
                val failureDetail = refreshResult.exceptionOrNull()?.message.orEmpty()
                val latestGen = refreshGenMutex.withLock { refreshGeneration }
                val stale = gen != latestGen || topicAtStart != _selectedTopic.value
                if (stale) return@launch
                _loadError.value = refreshResult.isFailure && !hasCachedArticles
                _loadErrorMessage.value = if (refreshResult.isFailure && !hasCachedArticles) {
                    formatFeedLoadError(failureDetail)
                } else {
                    null
                }
                when {
                    refreshResult.isSuccess -> {
                        lastRefreshEpochMillis = kotlin.time.Clock.System.now().toEpochMilliseconds()
                        if (scrollToTop) {
                            _scrollToTopSignal.value += 1
                        }
                    }
                    hasCachedArticles && announceMessage && scrollToTop -> {
                        _refreshMessage.value = formatFeedRefreshMessage(failureDetail)
                    }
                }
            } finally {
                val latestGen = refreshGenMutex.withLock { refreshGeneration }
                if (gen == latestGen) {
                    _isLoading.value = false
                    _isRefreshing.value = false
                }
            }
        }
    }

    fun loadMoreIfNeeded(currentIndex: Int, storyCount: Int) {
        if (_isLoadingMore.value) return
        if (storyCount <= 0) return
        if (currentIndex < storyCount - 3) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            val result = runCatching { loadMoreFeed(feedQueryForTopic(_selectedTopic.value)) }
            result.getOrNull()?.let { more ->
                if (more.loopToStart) {
                    _loopToStartSignal.value += 1
                }
            }
            _isLoadingMore.value = false
        }
    }

    fun onVisiblePageChanged(page: FeedPage?, position: Int = 0) {
        when (page) {
            is FeedPage.Story -> {
                onVisibleArticleChanged(page.article.id, position)
            }
            is FeedPage.Postcard -> {
                stopSpeaking()
                onVisibleArticleChanged(null, position)
                val postcardId = page.postcard.id
                if (postcardId != lastTrackedPostcardId) {
                    lastTrackedPostcardId = postcardId
                    viewModelScope.launch {
                        newsAnalytics.recordPostcardView(postcardId)
                    }
                }
            }
            null -> onVisibleArticleChanged(null, position)
        }
    }

    fun onVisibleArticleChanged(articleId: String?, position: Int = 0) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val previousId = previousVisibleArticleId
        if (!previousId.isNullOrBlank() && previousId != articleId && visibleSinceMs > 0L) {
            val dwell = (now - visibleSinceMs).coerceAtLeast(0L)
            allArticles.value.firstOrNull { it.id == previousId }?.let { previous ->
                SessionDwellBoosts.recordDwell(previous.category, dwell)
            }
            if (dwell < SKIP_DWELL_MS) {
                viewModelScope.launch {
                    newsAnalytics.recordSkip(previousId, dwell)
                    newsAnalytics.recordFeedImpression(
                        articleId = previousId,
                        position = visiblePosition,
                        dwellMs = dwell,
                    )
                }
            }
        }
        previousVisibleArticleId = articleId
        visibleSinceMs = if (articleId.isNullOrBlank()) 0L else now
        visiblePosition = position

        _activeVideoArticleId.value = articleId
        val speakingId = _speakingArticleId.value
        if (speakingId != null && speakingId != articleId) {
            stopSpeaking()
        }
        if (articleId.isNullOrBlank()) return
        viewModelScope.launch {
            newsAnalytics.recordFeedImpression(
                articleId = articleId,
                position = position,
                dwellMs = 0,
            )
        }
        if (articleId == lastTrackedArticleId) return
        viewTrackingJob?.cancel()
        val trackedId = articleId
        viewTrackingJob = viewModelScope.launch {
            delay(VIEW_DWELL_MS)
            if (_activeVideoArticleId.value == trackedId) {
                lastTrackedArticleId = trackedId
                markArticleRead(trackedId, VIEW_DWELL_MS)
                allArticles.value.firstOrNull { it.id == trackedId }?.let { article ->
                    SessionDwellBoosts.recordDwell(article.category, VIEW_DWELL_MS)
                }
                newsAnalytics.recordLearned(trackedId)
                newsAnalytics.recordFeedImpression(
                    articleId = trackedId,
                    position = position,
                    dwellMs = VIEW_DWELL_MS,
                )
                val countsForRitual = _ritualReadingActive.value ||
                    _selectedTopic.value == FeedHub.DailyRitual.displayName
                val ritualDone = if (countsForRitual) {
                    preferencesRepository.markArticleLearned(trackedId)
                } else {
                    false
                }
                if (countsForRitual) {
                    maybeCompleteReferralAndPromptShare(trackedId)
                }
                if (ritualDone) {
                    val prefs = preferencesRepository.preferences.first()
                    newsAnalytics.recordRitualComplete(
                        mapOf(
                            "streakDays" to prefs.learnedStreakDays.toString(),
                            "goal" to DAILY_RITUAL_GOAL.toString(),
                        ),
                    )
                }
            }
        }
    }

    fun toggleSpeak(article: Article) {
        if (_speakingArticleId.value == article.id) {
            stopSpeaking()
            return
        }
        val script = buildSpeakScript(article)
        if (script.isBlank()) return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val languageTag = speechLanguageTag(article, prefs.language)
            speechWatchJob?.cancel()
            speechWatchJob = null
            articleSpeechReader.stop()
            _speakingArticleId.value = article.id
            articleSpeechReader.speak(script, languageTag)
            watchSpeechCompletion(article.id)
        }
    }

    fun stopSpeaking() {
        speechWatchJob?.cancel()
        speechWatchJob = null
        articleSpeechReader.stop()
        _speakingArticleId.value = null
    }

    private fun watchSpeechCompletion(articleId: String) {
        speechWatchJob?.cancel()
        speechWatchJob = viewModelScope.launch {
            // If the engine never starts (ERROR / NoOp), clear stuck UI after a short wait.
            delay(750)
            if (!articleSpeechReader.isSpeaking.value && _speakingArticleId.value == articleId) {
                _speakingArticleId.value = null
                return@launch
            }
            var sawSpeaking = articleSpeechReader.isSpeaking.value
            articleSpeechReader.isSpeaking.collect { speaking ->
                if (speaking) {
                    sawSpeaking = true
                } else if (sawSpeaking && _speakingArticleId.value == articleId) {
                    _speakingArticleId.value = null
                }
            }
        }
    }

    override fun onCleared() {
        stopSpeaking()
        super.onCleared()
    }

    fun markLearned(articleId: String) {
        viewModelScope.launch {
            newsAnalytics.recordLearned(articleId)
            val ritualDone = preferencesRepository.markArticleLearned(articleId)
            maybeCompleteReferralAndPromptShare(articleId)
            if (ritualDone) {
                val prefs = preferencesRepository.preferences.first()
                newsAnalytics.recordRitualComplete(
                    mapOf(
                        "streakDays" to prefs.learnedStreakDays.toString(),
                        "goal" to DAILY_RITUAL_GOAL.toString(),
                        "source" to "explicit",
                    ),
                )
            }
        }
    }

    private suspend fun maybeCompleteReferralAndPromptShare(articleId: String) {
        val prefs = preferencesRepository.preferences.first()
        if (prefs.promptShareAfterLearn) {
            preferencesRepository.setPromptShareAfterLearn(false)
            _sharePromptArticleId.value = articleId
        }
        val referrer = prefs.pendingReferrerUserId?.trim().orEmpty()
        if (referrer.isNotEmpty()) {
            val result = newsAnalytics.completeReferral(articleId = articleId)
            if (result) {
                preferencesRepository.setPendingReferrerUserId(null)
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
        const val STALE_FEED_MILLIS = 2 * 60 * 1_000L
        const val VIEW_DWELL_MS = 2_000L
        const val SKIP_DWELL_MS = 800L

    }
}

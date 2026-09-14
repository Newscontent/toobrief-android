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
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.FeedPage
import com.prod.contentnews.core.model.InterestCard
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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

    /** Soft hub fetch in progress — empty hub shows a light message, not a full skeleton. */
    private val _isHubFetching = MutableStateFlow(false)
    val isHubFetching = _isHubFetching.asStateFlow()

    private val _scrollToTopSignal = MutableStateFlow(0)
    val scrollToTopSignal = _scrollToTopSignal.asStateFlow()

    private val _loopToStartSignal = MutableStateFlow(0)
    val loopToStartSignal = _loopToStartSignal.asStateFlow()
    private val _hubExhausted = MutableStateFlow(false)
    val hubExhausted = _hubExhausted.asStateFlow()
    private val sessionSeenIds = linkedSetOf<String>()
    private val _sessionSeenRevision = MutableStateFlow(0)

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

    private val _relatedArticles = MutableStateFlow<List<Article>>(emptyList())
    val relatedArticles = _relatedArticles.asStateFlow()

    private val _relatedLoading = MutableStateFlow(false)
    val relatedLoading = _relatedLoading.asStateFlow()

    private val _relatedForArticleId = MutableStateFlow<String?>(null)
    val relatedForArticleId = _relatedForArticleId.asStateFlow()

    private val _showRatePrompt = MutableStateFlow(false)
    val showRatePrompt = _showRatePrompt.asStateFlow()

    private val _tunePromptArticle = MutableStateFlow<Article?>(null)
    val tunePromptArticle = _tunePromptArticle.asStateFlow()

    private var sessionStoryViews = 0
    private val ratedArticleIdsThisSession = mutableSetOf<String>()
    private var tunePromptOfferedThisSession = false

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
        _sessionSeenRevision,
    ) { articles, topic, prefs, _ ->
        val pinned = previousVisibleArticleId
        filterArticlesByTopic(articles, topic, prefs)
            .distinctBy { article -> article.dedupeKey() }
            .filter { article ->
                // Always keep the card under the user's thumb; hide everything else
                // already watched this session or marked read (no repeats after refresh).
                article.id == pinned ||
                    (article.id !in sessionSeenIds && !article.isRead)
            }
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
                    val languageChanged = prefs.language != lastLanguage
                    lastLanguage = prefs.language
                    lastCity = prefs.city
                    lastState = prefs.state
                    _selectedTopic.value = FeedHub.TRENDING_LABEL
                    if (languageChanged) {
                        // Drop warm keys so every hub re-fetches in the new language.
                        warmedHubs.clear()
                        resetSessionForFreshFeed()
                    }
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
            _hubExhausted.value = false
            _scrollToTopSignal.value += 1
            viewModelScope.launch {
                newsAnalytics.recordHubSwitch(topic)
            }
            if (topic == FeedHub.DailyRitual.displayName) {
                enterRitualReadingIfReady()
            } else {
                viewModelScope.launch {
                    val prefs = preferencesRepository.preferences.first()
                    val localForTopic = filterArticlesByTopic(allArticles.value, topic, prefs)
                    val hasLocalForTopic = localForTopic.isNotEmpty()
                    // Never full-screen block on hub switch — paint cache or empty, fetch in background.
                    _isLoading.value = false
                    _isRefreshing.value = false
                    if (hasLocalForTopic) {
                        // Instant path: paint Room now; quiet background refresh without hub spinner.
                        delay(32)
                        viewModelScope.launch {
                            runCatching {
                                refreshNews(
                                    feedQueryForTopic(topic).copy(
                                        replaceLocalFeed = false,
                                        maxUnseenPages = 1,
                                        skipRemoteSync = true,
                                        skipRssOverlay = true,
                                    ),
                                )
                            }
                            warmAdjacentHubs(topic)
                        }
                        if (localForTopic.size in 1..11) {
                            loadMoreIfNeeded(currentIndex = 0, storyCount = localForTopic.size)
                        }
                    } else {
                        refresh(
                            scrollToTop = false,
                            showUserRefreshIndicator = false,
                            announceMessage = false,
                            allowInitialSkeleton = false,
                            softHubRefresh = true,
                        )
                    }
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

    /**
     * Clear pager pin so cold open / PTR can land on a fresh head card.
     * Queue the card currently on screen as seen so hard refresh does not repeat it.
     * Session-seen ids stay until [flushSessionSeenAsRead] so refresh never races
     * ahead of durable write and resurrects the same stories.
     */
    fun resetSessionForFreshFeed() {
        previousVisibleArticleId?.takeIf { it.isNotBlank() }?.let { sessionSeenIds.add(it) }
        previousVisibleArticleId = null
        lastTrackedArticleId = null
        lastTrackedPostcardId = null
    }

    /** Await durable marks for every swiped card before rebuilding unread inventory. */
    private suspend fun flushSessionSeenAsRead() {
        val watched = sessionSeenIds.toList()
        if (watched.isEmpty()) return
        watched.forEach { id ->
            runCatching { markArticleRead(id, 0L) }
        }
        sessionSeenIds.clear()
        _sessionSeenRevision.value += 1
    }

    private var refreshGeneration = 0
    private val refreshGenMutex = Mutex()
    private var refreshJob: Job? = null
    private var warmJob: Job? = null
    /** Hubs already soft-warmed this session — keyed by language so Indic/English stay separate. */
    private val warmedHubs = mutableSetOf<String>()

    private fun warmKey(hub: String, language: AppLanguage): String =
        "${language.languageTag}|$hub"

    /**
     * Quietly prefetch high-traffic hubs into Room so Technology / Jobs / Politics /
     * Entertainment / Videos paint instantly on first tap — for every language.
     */
    private fun warmAdjacentHubs(currentTopic: String) {
        warmJob?.cancel()
        warmJob = viewModelScope.launch {
            val language = preferencesRepository.preferences.first().language
            val index = FeedHub.primaryStripLabels.indexOfFirst {
                it.equals(currentTopic, ignoreCase = true)
            }
            val neighbors = listOfNotNull(
                FeedHub.primaryStripLabels.getOrNull(index - 1),
                FeedHub.primaryStripLabels.getOrNull(index + 1),
            ).filterNot {
                it.equals(currentTopic, ignoreCase = true) ||
                    it == FeedHub.DailyRitual.displayName
            }
            val priority = buildList {
                addAll(PRIORITY_WARM_HUBS)
                addAll(neighbors)
            }.distinct()
                .filterNot {
                    it.equals(currentTopic, ignoreCase = true) ||
                        it == FeedHub.DailyRitual.displayName
                }
                .filter { hub -> warmKey(hub, language) !in warmedHubs }
                .take(6)
            if (priority.isEmpty()) return@launch
            // Three at a time for the hot hubs; still gentler than warming the whole strip.
            priority.chunked(3).forEach { chunk ->
                ensureActive()
                coroutineScope {
                    chunk.map { topic ->
                        async {
                            val pages = if (isPriorityWarmHub(topic)) 2 else 1
                            val ok = runCatching {
                                refreshNews(
                                    feedQueryForTopic(topic).copy(
                                        replaceLocalFeed = false,
                                        maxUnseenPages = pages,
                                        skipRemoteSync = true,
                                        skipRssOverlay = true,
                                    ),
                                )
                            }.isSuccess
                            if (ok) warmedHubs += warmKey(topic, language)
                        }
                    }.awaitAll()
                }
            }
        }
    }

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
        softHubRefresh: Boolean = false,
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
                if (!softHubRefresh) {
                    refreshPostcards()
                    warmedHubs.clear()
                } else {
                    val prefs = preferencesRepository.preferences.first()
                    val emptyForTopic = filterArticlesByTopic(
                        allArticles.value,
                        topicAtStart,
                        prefs,
                    ).isEmpty()
                    // Only show "Loading…" when this hub has nothing cached yet.
                    if (emptyForTopic) {
                        _isHubFetching.value = true
                    }
                }
                val feedQuery = feedQueryForTopic(topicAtStart).copy(
                    replaceLocalFeed = !softHubRefresh,
                    maxUnseenPages = when {
                        softHubRefresh && isPriorityWarmHub(topicAtStart) -> 2
                        softHubRefresh -> 1
                        // Hard refresh / rebuild: walk deep so users always get fresh inventory.
                        else -> 40
                    },
                    skipRemoteSync = softHubRefresh,
                    skipRssOverlay = softHubRefresh,
                )
                if (!softHubRefresh) {
                    // Await durable marks so collectUnseen cannot re-serve swiped cards.
                    flushSessionSeenAsRead()
                }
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
                        val language = preferencesRepository.preferences.first().language
                        warmedHubs += warmKey(topicAtStart, language)
                        // Soft hub refresh must not mark hub exhausted — unlimited scroll continues.
                        if (!softHubRefresh) {
                            _hubExhausted.value = !loadMoreFeed.hasMore()
                            // If durable filters hid the whole page, keep paging until unread
                            // stories appear or the hub cursor ends.
                            fillUnreadInventoryIfNeeded(topicAtStart)
                        }
                        if (scrollToTop) {
                            _scrollToTopSignal.value += 1
                        }
                        warmAdjacentHubs(topicAtStart)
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
                    _isHubFetching.value = false
                }
            }
        }
    }

    fun loadMoreIfNeeded(currentIndex: Int, storyCount: Int) {
        if (_isLoadingMore.value) return
        if (_hubExhausted.value) return
        // Empty visible feed still pages — unlimited unread inventory after filters.
        val nearEnd = storyCount <= 0 || currentIndex >= storyCount - 3
        if (!nearEnd) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            val result = runCatching { loadMoreFeed(feedQueryForTopic(_selectedTopic.value)) }
            result.getOrNull()?.let { more ->
                if (more.exhausted || !more.hasMore) {
                    _hubExhausted.value = true
                }
                // loopToStart is deprecated — do not recycle the pager.
            }
            _isLoadingMore.value = false
        }
    }

    /**
     * After a hard refresh, Room may only hold already-read rows. Page forward until
     * at least one unread card is visible or the remote hub is exhausted.
     */
    private suspend fun fillUnreadInventoryIfNeeded(topic: String) {
        if (_hubExhausted.value) return
        if (!loadMoreFeed.hasMore()) {
            _hubExhausted.value = true
            return
        }
        val prefs = preferencesRepository.preferences.first()
        repeat(8) {
            val unreadVisible = filterArticlesByTopic(allArticles.value, topic, prefs)
                .any { article -> !article.isRead && article.id !in sessionSeenIds }
            if (unreadVisible) return
            if (!loadMoreFeed.hasMore()) {
                _hubExhausted.value = true
                return
            }
            val more = runCatching { loadMoreFeed(feedQueryForTopic(topic)) }.getOrNull() ?: return
            if (more.exhausted || !more.hasMore) {
                _hubExhausted.value = true
                return
            }
        }
    }

    fun onVisiblePageChanged(page: FeedPage?, position: Int = 0) {
        when (page) {
            is FeedPage.Story -> {
                onVisibleArticleChanged(page.article.id, position)
                onStoryEngaged(page.article)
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

    private fun onStoryEngaged(article: Article) {
        if (!ratedArticleIdsThisSession.add(article.id)) return
        sessionStoryViews += 1
        maybeOfferTunePrompt(article)
        maybeOfferRatePrompt()
    }

    private fun maybeOfferRatePrompt() {
        if (sessionStoryViews < RATE_PROMPT_AFTER_CARDS) return
        if (_tunePromptArticle.value != null) return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            if (prefs.ratePromptCompleted) return@launch
            val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
            if (prefs.ratePromptSnoozeUntilEpochMs > now) return@launch
            _showRatePrompt.value = true
            newsAnalytics.recordRatePrompt("shown")
        }
    }

    private fun maybeOfferTunePrompt(article: Article) {
        if (tunePromptOfferedThisSession) return
        if (sessionStoryViews < TUNE_PROMPT_AFTER_CARDS) return
        if (_showRatePrompt.value) return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val labels = InterestCard.selectedLabelsFromFavorites(prefs.favoriteTopics)
            val hasSignal =
                prefs.hiddenCategories.isNotEmpty() ||
                    labels.any { it != InterestCard.Trending.label }
            if (hasSignal) {
                tunePromptOfferedThisSession = true
                return@launch
            }
            if (_tunePromptArticle.value != null) return@launch
            tunePromptOfferedThisSession = true
            _tunePromptArticle.value = article
        }
    }

    fun openTuneTopics(article: Article) {
        _showRatePrompt.value = false
        _tunePromptArticle.value = article
    }

    fun dismissTuneTopics() {
        _tunePromptArticle.value = null
    }

    fun boostTuneTopic(option: TuneTopicOption, enable: Boolean) {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val labels = InterestCard.selectedLabelsFromFavorites(prefs.favoriteTopics).toMutableSet()
            option.categories.forEach { category ->
                preferencesRepository.setCategoryHidden(category, false)
            }
            if (enable) {
                labels += option.label
            } else {
                labels -= option.label
            }
            preferencesRepository.setFavoriteTopics(InterestCard.expandFavoriteLabels(labels))
            newsAnalytics.recordSignalPrefChange(
                action = if (enable) "boost" else "unboost",
                label = option.label,
            )
        }
    }

    fun muteTuneTopic(option: TuneTopicOption, enable: Boolean) {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val labels = InterestCard.selectedLabelsFromFavorites(prefs.favoriteTopics).toMutableSet()
            if (enable) {
                labels -= option.label
                preferencesRepository.setFavoriteTopics(InterestCard.expandFavoriteLabels(labels))
                option.categories.forEach { category ->
                    preferencesRepository.setCategoryHidden(category, true)
                }
            } else {
                option.categories.forEach { category ->
                    preferencesRepository.setCategoryHidden(category, false)
                }
            }
            newsAnalytics.recordSignalPrefChange(
                action = if (enable) "mute" else "unmute",
                label = option.label,
            )
        }
    }

    fun dismissRatePromptLater() {
        _showRatePrompt.value = false
        viewModelScope.launch {
            newsAnalytics.recordRatePrompt("later")
            preferencesRepository.snoozeRatePrompt(days = 14)
        }
    }

    fun completeRatePrompt() {
        _showRatePrompt.value = false
        viewModelScope.launch {
            newsAnalytics.recordRatePrompt("complete")
            preferencesRepository.setRatePromptCompleted(true)
        }
    }

    fun onVisibleArticleChanged(articleId: String?, position: Int = 0) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val previousId = previousVisibleArticleId
        if (!previousId.isNullOrBlank() && previousId != articleId && visibleSinceMs > 0L) {
            if (sessionSeenIds.add(previousId)) {
                _sessionSeenRevision.value += 1
            }
            // Mark watched as soon as the user leaves the card — rebuild/refresh must not
            // resurface the same story (even if dwell was under VIEW_DWELL_MS).
            viewModelScope.launch {
                runCatching { markArticleRead(previousId, (now - visibleSinceMs).coerceAtLeast(0L)) }
            }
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
                val article = allArticles.value.firstOrNull { it.id == trackedId }
                val onVideosHub =
                    _selectedTopic.value == FeedHub.VIDEOS_LABEL ||
                        _selectedTopic.value.equals("Videos", ignoreCase = true)
                if (onVideosHub || article?.mediaType == "video") {
                    newsAnalytics.recordVideoView(
                        trackedId,
                        metadata = mapOf(
                            "hub" to _selectedTopic.value,
                            "mediaType" to (article?.mediaType ?: "unknown"),
                        ),
                    )
                }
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

    fun setPublisherFollowed(
        publisherId: String,
        followed: Boolean,
        displayName: String? = null,
    ) {
        viewModelScope.launch {
            preferencesRepository.setPublisherFollowed(publisherId, followed, displayName)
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

    fun loadRelatedArticles(articleId: String) {
        val id = articleId.trim()
        if (id.isEmpty()) return
        if (_relatedForArticleId.value == id && _relatedArticles.value.isNotEmpty()) return
        viewModelScope.launch {
            _relatedForArticleId.value = id
            _relatedLoading.value = true
            val remote = remoteDataSource
            val related = if (remote != null) {
                runCatching { remote.fetchRelatedArticles(id, limit = 8) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            if (_relatedForArticleId.value == id) {
                _relatedArticles.value = related
            }
            _relatedLoading.value = false
        }
    }

    fun openRelatedDeck(articleId: String) {
        val id = articleId.trim()
        if (id.isEmpty()) return
        viewModelScope.launch {
            newsAnalytics.recordRelatedOpen(id)
        }
        loadRelatedArticles(id)
    }

    fun clearRelatedArticles() {
        _relatedForArticleId.value = null
        _relatedArticles.value = emptyList()
        _relatedLoading.value = false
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
        const val RATE_PROMPT_AFTER_CARDS = 8
        const val TUNE_PROMPT_AFTER_CARDS = 5

        /** Strip hubs users tap most — warm these first after Trending loads. */
        val PRIORITY_WARM_HUBS: List<String> = listOf(
            FeedHub.Technology.displayName,
            FeedHub.JobsAndCareers.displayName,
            FeedHub.PoliticsNews.displayName,
            FeedHub.EntertainmentNews.displayName,
            FeedHub.Sports.displayName,
            FeedHub.ExamAndCurrentAffairs.displayName,
            FeedHub.VIDEOS_LABEL,
        )

        fun isPriorityWarmHub(topic: String): Boolean =
            PRIORITY_WARM_HUBS.any { it.equals(topic, ignoreCase = true) }
    }
}

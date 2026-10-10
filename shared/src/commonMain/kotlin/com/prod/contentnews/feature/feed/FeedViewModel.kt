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
import com.prod.contentnews.util.matchesPreferredLanguage
import com.prod.contentnews.util.speechLanguageTag
import com.prod.contentnews.util.toFeedHeadlineDisplay
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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
    /** Ordered cards already visited this hub session — enables swipe-back. */
    private val sessionHistoryIds = linkedSetOf<String>()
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

    private val _stackArticles = MutableStateFlow<List<Article>>(emptyList())
    val stackArticles = _stackArticles.asStateFlow()

    private val _stackForArticleId = MutableStateFlow<String?>(null)
    val stackForArticleId = _stackForArticleId.asStateFlow()

    private val _stackDeckTitle = MutableStateFlow("")
    val stackDeckTitle = _stackDeckTitle.asStateFlow()

    private val _showPersonalizeFeed = MutableStateFlow(false)
    val showPersonalizeFeed = _showPersonalizeFeed.asStateFlow()

    private val _showLocationPrompt = MutableStateFlow(false)
    val showLocationPrompt = _showLocationPrompt.asStateFlow()

    private var interestPromptSkipsThisSession = 0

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

    /**
     * Unread-first runway, then older / already-read stories so the pager never
     * preserves swipe-back history. A caught-up card marks exhausted inventory.
     */
    private data class FeedLane(
        val articles: List<Article>,
        val exhausted: Boolean = false,
        val seenOnly: Boolean = false,
    )

    private val stableFeedOrder = StableFeedOrder()
    private val feedOrderGeneration = MutableStateFlow(0L)
    private val freshVisitExcludedIds = MutableStateFlow<Set<String>>(emptySet())
    /** Match product rule: short interruptions keep position; ~30s away starts unread. */
    private val visitPolicy = FeedVisitPolicy(minimumAwayMs = 30_000L)
    private var backgroundVisibleArticleId: String? = null
    private var backgroundVisiblePosition = 0
    private var readingSessionStarted = false

    fun startReadingSession() {
        if (readingSessionStarted) return
        readingSessionStarted = true
        feedOrderGeneration.value += 1
        _sessionSeenRevision.value += 1
        refresh(scrollToTop = false, showUserRefreshIndicator = false, announceMessage = false, softHubRefresh = true)
    }

    fun onAppBackground() {
        if (com.prod.contentnews.platform.isReadingScreenLocked()) visitPolicy.preserveNextReturn()
        backgroundVisibleArticleId = previousVisibleArticleId
        backgroundVisiblePosition = visiblePosition
        visitPolicy.background(kotlin.time.Clock.System.now().toEpochMilliseconds())
        onVisibleArticleChanged(null)
        viewTrackingJob?.cancel()
        stopSpeaking()
    }

    /** Ordinary returns start unread; locks, sharing and deferred deep links keep position. */
    fun onAppForeground(allowFreshFeed: Boolean = true) {
        val freshVisit = visitPolicy.foreground(kotlin.time.Clock.System.now().toEpochMilliseconds(), allowFreshFeed)
        val previous = backgroundVisibleArticleId
        backgroundVisibleArticleId = null
        if (freshVisit && readingSessionStarted) {
            resetSessionForFreshFeed()
            _scrollToTopSignal.value += 1
            refresh(scrollToTop = true, showUserRefreshIndicator = false,
                announceMessage = false, allowInitialSkeleton = false)
            return
        }
        previous?.let { onVisibleArticleChanged(it, backgroundVisiblePosition) }
    }

    fun preserveReadingOnNextReturn() { visitPolicy.preserveNextReturn() }

    private val feedLane = combine(
        allArticles,
        selectedTopic,
        preferencesRepository.preferences,
        _sessionSeenRevision,
        hubExhausted,
    ) { articles, topic, prefs, _, exhausted ->
        val topicArticles = filterArticlesByTopic(articles, topic, prefs)
            .distinctBy { it.dedupeKey() }
        val byId = topicArticles.associateBy { it.id }
        val initialOrder = topicArticles.map { it.id }
        val readIds = topicArticles.filter { it.isRead }.mapTo(hashSetOf()) { it.id } + freshVisitExcludedIds.value
        val stableIds = stableFeedOrder.reconcile("${prefs.language.languageTag}|$topic|${feedOrderGeneration.value}", initialOrder, readIds)
        val seenOnly = topicArticles.isNotEmpty() && stableIds.isEmpty()
        // Never leave Trending (etc.) as a blank wall when cache still has stories —
        // re-browse recent inventory with a soft caught-up marker while deeper fetch runs.
        val displayIds = if (seenOnly) initialOrder else stableIds
        FeedLane(
            articles = displayIds.mapNotNull { byId[it] },
            exhausted = exhausted || seenOnly,
            seenOnly = seenOnly,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FeedLane(emptyList()),
    )

    val feed = feedLane.map { lane -> lane.articles }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val seenOnlyInventory = feedLane.map { it.seenOnly }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), false,
    )

    val feedPages = combine(feedLane, _activePostcard, _hiddenHeroArticleIds, selectedTopic) { lane, postcard, hidden, topic ->
        val visible = lane.articles.filter { article -> article.id !in hidden }
        val caughtUpAt = when {
            visible.isEmpty() -> null
            // Re-browse recent cards immediately; soft end marker after the stack.
            lane.seenOnly || lane.exhausted -> visible.size
            else -> null
        }
        buildFeedPages(
            visible,
            if (topic.equals("Videos", ignoreCase = true)) null else postcard,
            caughtUpBeforeIndex = caughtUpAt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val hasMoreFeed: Boolean
        get() = loadMoreFeed.hasMore(feedQueryForTopic(_selectedTopic.value))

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
        val resolvedTopic =
            if (!FeedHub.VIDEOS_HUB_ENABLED &&
                (topic == FeedHub.VIDEOS_LABEL || topic.equals("Videos", ignoreCase = true))
            ) {
                FeedHub.TRENDING_LABEL
            } else {
                topic
            }
        if (_selectedTopic.value != resolvedTopic) {
            val switchStartedAt = kotlin.time.Clock.System.now().toEpochMilliseconds()
            stopSpeaking()
            if (resolvedTopic != FeedHub.DailyRitual.displayName) {
                _ritualReadingActive.value = false
            }
            _selectedTopic.value = resolvedTopic
            _hubExhausted.value = false
            clearSessionBackStack()
            _scrollToTopSignal.value += 1
            viewModelScope.launch {
                newsAnalytics.recordHubSwitch(resolvedTopic)
            }
            if (resolvedTopic == FeedHub.DailyRitual.displayName) {
                enterRitualReadingIfReady()
            } else {
                viewModelScope.launch {
                    val prefs = preferencesRepository.preferences.first()
                    val localForTopic = filterArticlesByTopic(allArticles.value, resolvedTopic, prefs)
                    val hasLocalForTopic = localForTopic.isNotEmpty()
                    // Never full-screen block on hub switch — paint cache or empty, fetch in background.
                    _isLoading.value = false
                    _isRefreshing.value = false
                    // Instant path: any local clip paints immediately (no hub spinner).
                    if (hasLocalForTopic) {
                        val paintMs = kotlin.time.Clock.System.now().toEpochMilliseconds() - switchStartedAt
                        println("feed.hub_switch topic=$resolvedTopic paint_ms=$paintMs local=${localForTopic.size}")
                        delay(32)
                        viewModelScope.launch {
                            if (warmKey(resolvedTopic, prefs.language) !in warmedHubs) runCatching {
                                refreshNews(
                                    feedQueryForTopic(resolvedTopic).copy(
                                        replaceLocalFeed = false,
                                        maxUnseenPages = 1,
                                        skipRemoteSync = true,
                                        skipRssOverlay = true,
                                    ),
                                )
                            }
                            if (filterArticlesByTopic(allArticles.value, resolvedTopic, prefs).isNotEmpty()) {
                                warmedHubs += warmKey(resolvedTopic, prefs.language)
                            }
                            // Defer neighbor warm so Videos first-clip bandwidth wins.
                            scheduleWarmAdjacentHubs(resolvedTopic)
                        }
                        if (localForTopic.size in 1..15) {
                            loadMoreIfNeeded(currentIndex = 0, storyCount = localForTopic.size)
                        }
                    } else {
                        println("feed.hub_switch topic=$resolvedTopic cold_fetch=true")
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
        // Do not silently rebuild the queue while the reader is mid-session —
        // unlocking the phone must land on the same story. Prefer pull-to-refresh.
        if (readingSessionStarted && previousVisibleArticleId != null) return
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        if (now - lastRefreshEpochMillis >= maxAgeMillis) {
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
        freshVisitExcludedIds.value = sessionSeenIds.toSet()
        feedOrderGeneration.value += 1
        previousVisibleArticleId = null
        lastTrackedArticleId = null
        lastTrackedPostcardId = null
        // Keep sessionSeenIds for flushSessionSeenAsRead; only drop swipe-back order.
        sessionHistoryIds.clear()
        _sessionSeenRevision.value += 1
    }

    /** Drop swipe-back history so hub switch / PTR starts a fresh forward queue. */
    private fun clearSessionBackStack() {
        freshVisitExcludedIds.value = freshVisitExcludedIds.value + sessionSeenIds + listOfNotNull(previousVisibleArticleId)
        feedOrderGeneration.value += 1
        sessionHistoryIds.clear()
        sessionSeenIds.clear()
        _sessionSeenRevision.value += 1
    }

    /** Await durable marks for every swiped card before rebuilding unread inventory. */
    private suspend fun flushSessionSeenAsRead() {
        val watched = sessionSeenIds.toList()
        if (watched.isEmpty()) return
        watched.forEach { id ->
            runCatching { markArticleRead(id, 0L) }
        }
        clearSessionBackStack()
    }

    private var refreshGeneration = 0
    private val refreshGenMutex = Mutex()
    private var refreshJob: Job? = null
    private var warmJob: Job? = null
    private var videosWarmJob: Job? = null
    private var softContinueJob: Job? = null
    private var lastSoftContinueEpochMs = 0L
    /** Hubs already soft-warmed this session — keyed by language so Indic/English stay separate. */
    private val warmedHubs = mutableSetOf<String>()

    private fun warmKey(hub: String, language: AppLanguage): String =
        "${language.languageTag}|$hub"

    /**
     * App-start / language-change: pull Videos into Room first so the hub is never cold.
     * Independent of the current strip topic.
     */
    private fun prewarmVideosHub(force: Boolean = false) {
        if (!FeedHub.VIDEOS_HUB_ENABLED) return
        videosWarmJob?.cancel()
        videosWarmJob = viewModelScope.launch {
            val language = preferencesRepository.preferences.first().language
            val key = warmKey(FeedHub.VIDEOS_LABEL, language)
            if (!force && key in warmedHubs) return@launch
            val startedAt = kotlin.time.Clock.System.now().toEpochMilliseconds()
            val ok = runCatching {
                refreshNews(
                    feedQueryForTopic(FeedHub.VIDEOS_LABEL).copy(
                        replaceLocalFeed = false,
                        maxUnseenPages = 1,
                        activateHub = false,
                        skipRemoteSync = true,
                        skipRssOverlay = true,
                    ),
                )
            }.getOrNull()?.totalSynced?.let { it > 0 } == true
            if (ok) {
                warmedHubs += key
                val elapsed = kotlin.time.Clock.System.now().toEpochMilliseconds() - startedAt
                println("feed.videos_prewarm ok=true elapsed_ms=$elapsed language=${language.languageTag}")
            } else {
                println("feed.videos_prewarm ok=false language=${language.languageTag}")
            }
        }
    }

    /**
     * After Videos (or any hub) paints, wait briefly before warming siblings so the
     * active first clip keeps network priority (Shorts-style).
     */
    private fun scheduleWarmAdjacentHubs(currentTopic: String) {
        warmJob?.cancel()
        warmJob = viewModelScope.launch {
            // Prefer finishing Videos Room fill before sibling hub bandwidth contention.
            // Text-category warming does not wait for video network requests.
            val deferMs = if (
                currentTopic.equals(FeedHub.VIDEOS_LABEL, ignoreCase = true) ||
                currentTopic.equals("Videos", ignoreCase = true)
            ) {
                VIDEOS_ADJACENT_WARM_DEFER_MS
            } else {
                0L
            }
            if (deferMs > 0L) delay(deferMs)
            warmAdjacentHubsInternal(currentTopic)
        }
    }

    /**
     * Quietly prefetch high-traffic hubs into Room so Technology / Jobs / Politics /
     * Entertainment / Videos paint instantly on first tap — for every language.
     */
    private suspend fun warmAdjacentHubsInternal(currentTopic: String) {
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
        // Videos first (when enabled) so the Shorts hub stays warm before strip neighbors.
        val priority = buildList {
            if (FeedHub.VIDEOS_HUB_ENABLED) add(FeedHub.VIDEOS_LABEL)
            addAll(PRIORITY_WARM_HUBS)
            addAll(neighbors)
            addAll(FeedHub.primaryStripLabels)
        }.distinct()
            .filterNot {
                it.equals(currentTopic, ignoreCase = true) ||
                    it == FeedHub.DailyRitual.displayName ||
                    (!FeedHub.VIDEOS_HUB_ENABLED &&
                        it.equals(FeedHub.VIDEOS_LABEL, ignoreCase = true))
            }
            .filter { hub -> warmKey(hub, language) !in warmedHubs }
            .take(FeedHub.primaryStripLabels.size)
        if (priority.isEmpty()) return
        // Videos alone first (2 pages), then other hubs three-at-a-time.
        val videosFirst = priority.filter {
            FeedHub.VIDEOS_HUB_ENABLED && it.equals(FeedHub.VIDEOS_LABEL, ignoreCase = true)
        }
        val rest = priority.filterNot {
            it.equals(FeedHub.VIDEOS_LABEL, ignoreCase = true)
        }
        suspend fun warmOne(topic: String, pages: Int) {
            val ok = runCatching {
                refreshNews(
                    feedQueryForTopic(topic).copy(
                        replaceLocalFeed = false,
                        maxUnseenPages = pages,
                        activateHub = false,
                        skipRemoteSync = true,
                        skipRssOverlay = true,
                    ),
                )
            }.getOrNull()?.totalSynced?.let { it > 0 } == true
            if (ok) warmedHubs += warmKey(topic, language)
        }
        rest.chunked(3).forEach { chunk ->
            coroutineContext.ensureActive()
            coroutineScope { chunk.map { topic -> async { warmOne(topic, pages = 1) } }.awaitAll() }
        }
        for (topic in videosFirst) {
            coroutineContext.ensureActive()
            warmOne(topic, pages = 1)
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
            _hubExhausted.value = false
            val showInitialLoader = allowInitialSkeleton && allArticles.value.isEmpty()
            if (showInitialLoader) {
                _isLoading.value = true
            } else if (showUserRefreshIndicator) {
                _isRefreshing.value = true
            }
            try {
                if (!softHubRefresh) {
                    viewModelScope.launch { runCatching { refreshPostcards() } }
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
                    replaceLocalFeed = false,
                    maxUnseenPages = when {
                        // Warm neighbor hubs lightly; active reading always pulls a deep stack.
                        softHubRefresh && isPriorityWarmHub(topicAtStart) -> 4
                        softHubRefresh -> HARD_REFRESH_MAX_UNSEEN_PAGES
                        else -> HARD_REFRESH_MAX_UNSEEN_PAGES
                    },
                    // Hard PTR / cold open must sync remote so new today's briefs appear.
                    skipRemoteSync = softHubRefresh,
                    skipRssOverlay = softHubRefresh,
                )
                if (!softHubRefresh) {
                    // Drop pager pin and await durable marks so refresh never repeats swiped cards.
                    resetSessionForFreshFeed()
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
                        if ((refreshResult.getOrNull()?.totalSynced ?: 0) > 0) {
                            warmedHubs += warmKey(topicAtStart, language)
                        }
                        // Never lock exhausted after hard refresh — soft-continue keeps scroll alive.
                        _isLoading.value = false
                        _isRefreshing.value = false
                        // Soft hub retry and hard PTR both need a deeper unread walk when
                        // the visible queue is all-read (blank "caught up" Trending).
                        viewModelScope.launch { fillUnreadInventoryIfNeeded(topicAtStart) }
                        if (scrollToTop) {
                            _scrollToTopSignal.value += 1
                        }
                        // Cold open / hard refresh: warm Videos first, then siblings.
                        prewarmVideosHub()
                        scheduleWarmAdjacentHubs(topicAtStart)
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
        // Prefetch early so the next swipe never waits on a spinner page.
        val nearEnd = storyCount <= 0 || currentIndex >= storyCount - LOAD_MORE_REMAINING_THRESHOLD
        val thinForward = storyCount in 1 until MIN_FORWARD_INVENTORY
        if (!nearEnd && !thinForward) return
        if (_hubExhausted.value) {
            // Soft marker only — retry via cursor reset instead of hard-stopping scroll.
            requestSoftFeedContinue()
            return
        }
        _isLoadingMore.value = true
        val topicAtStart = _selectedTopic.value
        viewModelScope.launch {
            try {
                val result = runCatching { loadMoreFeed(feedQueryForTopic(topicAtStart)) }
                if (topicAtStart != _selectedTopic.value) return@launch
                val more = result.getOrNull()
                _loadError.value = result.isFailure
                _loadErrorMessage.value = if (result.isFailure) "More stories couldn't load. Check your connection and retry." else null
                if (result.isFailure) _hubExhausted.value = true
                if (more != null && (more.exhausted || !more.hasMore)) {
                    _hubExhausted.value = true
                    requestSoftFeedContinue()
                }
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    /**
     * Hub cursor ended: soft-refresh from page 1 (clears cursor) so scroll never dies.
     * Sets [hubExhausted] only as a soft marker when the API still has no next page;
     * cleared on topic switch / PTR and retried after [SOFT_CONTINUE_COOLDOWN_MS].
     */
    private fun requestSoftFeedContinue() {
        if (softContinueJob?.isActive == true) return
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        if (now - lastSoftContinueEpochMs < SOFT_CONTINUE_COOLDOWN_MS) return
        lastSoftContinueEpochMs = now
        softContinueJob = viewModelScope.launch {
            val topic = _selectedTopic.value
            val ok = runCatching {
                refreshNews(
                    feedQueryForTopic(topic).copy(
                        replaceLocalFeed = false,
                        maxUnseenPages = 30,
                        activateHub = true,
                        skipRemoteSync = true,
                        skipRssOverlay = true,
                    ),
                )
            }.isSuccess
            if (topic != _selectedTopic.value) return@launch
            _loadError.value = !ok
            _loadErrorMessage.value = if (!ok) "More stories couldn't load. Check your connection and retry." else null
            // Soft marker for empty-state UI only — never a permanent end-of-feed lock.
            _hubExhausted.value = !ok || !loadMoreFeed.hasMore(feedQueryForTopic(_selectedTopic.value))
        }
    }

    /**
     * After a hard refresh, Room may only hold already-read rows. Page forward until
     * at least one unread card is visible; if the cursor ends, soft-continue instead
     * of locking the hub.
     */
    private suspend fun fillUnreadInventoryIfNeeded(topic: String) {
        if (!loadMoreFeed.hasMore(feedQueryForTopic(_selectedTopic.value))) {
            requestSoftFeedContinue()
            return
        }
        val prefs = preferencesRepository.preferences.first()
        repeat(FILL_UNREAD_MAX_ATTEMPTS) {
            val unreadVisible = filterArticlesByTopic(allArticles.value, topic, prefs)
                .any { article -> !article.isRead && article.id !in sessionSeenIds }
            if (unreadVisible) return
            if (!loadMoreFeed.hasMore(feedQueryForTopic(_selectedTopic.value))) {
                requestSoftFeedContinue()
                return
            }
            val more = runCatching { loadMoreFeed(feedQueryForTopic(topic)) }.getOrNull() ?: return
            if (more.exhausted || !more.hasMore) {
                requestSoftFeedContinue()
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
            is FeedPage.CaughtUp -> {
                stopSpeaking()
                onVisibleArticleChanged(null, position)
            }
            null -> onVisibleArticleChanged(null, position)
        }
    }

    private fun onStoryEngaged(article: Article) {
        if (!ratedArticleIdsThisSession.add(article.id)) return
        sessionStoryViews += 1
        maybeOfferInterestPrompt()
        maybeOfferLocationPrompt()
        maybeOfferTunePrompt(article)
        maybeOfferRatePrompt()
    }

    private fun maybeOfferInterestPrompt() {
        viewModelScope.launch {
            if (_showPersonalizeFeed.value) return@launch
            if (interestPromptSkipsThisSession >= 2) return@launch
            val prefs = preferencesRepository.preferences.first()
            val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
            val dayMs = 24L * 60 * 60 * 1000
            if (prefs.lastInterestPromptEpochMs > 0 && now - prefs.lastInterestPromptEpochMs < dayMs) {
                return@launch
            }
            val count = preferencesRepository.bumpInterestPromptStoryCount()
            if (count >= prefs.interestPromptNextAt.coerceIn(12, 18)) {
                _showPersonalizeFeed.value = true
            }
        }
    }

    private fun maybeOfferLocationPrompt() {
        viewModelScope.launch {
            if (_showLocationPrompt.value) return@launch
            val prefs = preferencesRepository.preferences.first()
            if (!prefs.hasCompletedOnboarding) return@launch
            if (!prefs.city.isNullOrBlank()) return@launch
            if (prefs.locationPromptDismissed) return@launch
            val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
            val monthMs = 30L * 24 * 60 * 60 * 1000
            if (prefs.locationPromptLastShownEpochMs > 0 &&
                now - prefs.locationPromptLastShownEpochMs < monthMs
            ) {
                return@launch
            }
            if (sessionStoryViews == 3 || sessionStoryViews == 12) {
                preferencesRepository.setLocationPromptLastShown(now)
                _showLocationPrompt.value = true
            }
        }
    }

    fun dismissPersonalizeFeed(skip: Boolean = true) {
        _showPersonalizeFeed.value = false
        viewModelScope.launch {
            val next = (12..18).random()
            preferencesRepository.resetInterestPromptAfterShown(next)
            if (skip) {
                interestPromptSkipsThisSession += 1
            }
        }
    }

    fun savePersonalizeFeed(interested: Set<String>, notInterested: Set<String>) {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val labels = InterestCard.selectedLabelsFromFavorites(prefs.favoriteTopics).toMutableSet()
            interested.forEach { label ->
                InterestCard.fromLabel(label)?.let { card ->
                    card.categories.forEach { category ->
                        preferencesRepository.setCategoryHidden(category, false)
                    }
                    labels += card.label
                }
            }
            notInterested.forEach { label ->
                InterestCard.fromLabel(label)?.let { card ->
                    labels -= card.label
                    card.categories.forEach { category ->
                        preferencesRepository.setCategoryHidden(category, true)
                    }
                }
            }
            if (labels.isEmpty()) {
                labels += InterestCard.Trending.label
            }
            preferencesRepository.setFavoriteTopics(InterestCard.expandFavoriteLabels(labels))
            dismissPersonalizeFeed(skip = false)
        }
    }

    fun dismissLocationPrompt(permanent: Boolean = false) {
        _showLocationPrompt.value = false
        viewModelScope.launch {
            if (permanent) {
                preferencesRepository.setLocationPromptDismissed(true)
            }
        }
    }

    fun applyResolvedCity(city: String?, state: String?) {
        viewModelScope.launch {
            city?.trim()?.takeIf { it.isNotEmpty() }?.let { preferencesRepository.setCity(it) }
            state?.trim()?.takeIf { it.isNotEmpty() }?.let { preferencesRepository.setState(it) }
            dismissLocationPrompt(permanent = false)
            refresh(scrollToTop = false, showUserRefreshIndicator = false)
        }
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
        if (previousVisibleArticleId == articleId) {
            visiblePosition = position
            return
        }
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val previousId = previousVisibleArticleId
        if (!previousId.isNullOrBlank() && previousId != articleId && visibleSinceMs > 0L) {
            if (sessionSeenIds.add(previousId)) {
                sessionHistoryIds.add(previousId)
                while (sessionHistoryIds.size > SESSION_BACK_STACK_CAP) {
                    val oldest = sessionHistoryIds.firstOrNull() ?: break
                    sessionHistoryIds.remove(oldest)
                }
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
            // Persist the displayed card before the dwell timer: a quick close
            // must not resurrect it on the next cold open. Never mark prefetches.
            runCatching { markArticleRead.rememberDisplayed(articleId) }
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
        preserveReadingOnNextReturn()
        viewModelScope.launch {
            newsAnalytics.recordShare(articleId)
        }
    }

    fun recordPostcardShare(postcardId: String) {
        preserveReadingOnNextReturn()
        viewModelScope.launch {
            newsAnalytics.recordPostcardShare(postcardId)
        }
    }

    private var relatedJob: Job? = null
    private val relatedCache = linkedMapOf<String, List<Article>>()
    private val _relatedByArticleId = MutableStateFlow<Map<String, List<Article>>>(emptyMap())
    val relatedByArticleId = _relatedByArticleId.asStateFlow()

    fun loadRelatedArticles(articleId: String, setVisible: Boolean = true) {
        val id = articleId.trim()
        if (id.isEmpty()) return
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val key = "$id:${prefs.language.languageTag}"
            relatedCache[key]?.let { cached ->
                _relatedByArticleId.value = _relatedByArticleId.value + (id to cached)
                if (setVisible) {
                    _relatedForArticleId.value = id
                    _relatedArticles.value = cached
                    _relatedLoading.value = false
                }
                return@launch
            }
            if (setVisible) {
                _relatedForArticleId.value = id
                // Keep previous related on screen until this article's fetch lands — no empty pop.
                _relatedLoading.value = _relatedByArticleId.value[id].isNullOrEmpty()
            }
            try {
                val related = (remoteDataSource?.fetchRelatedArticles(
                    id, limit = 8, languageTag = prefs.language.languageTag,
                ) ?: emptyList()).filter {
                    it.id != id && it.matchesPreferredLanguage(prefs.language)
                }.distinctBy { it.id }.also {
                    relatedCache[key] = it
                    while (relatedCache.size > 48) relatedCache.remove(relatedCache.keys.first())
                }
                _relatedByArticleId.value = _relatedByArticleId.value + (id to related)
                if (setVisible && _relatedForArticleId.value == id) {
                    _relatedArticles.value = related
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Optional recommendations must never interrupt reading.
            } finally {
                if (setVisible && _relatedForArticleId.value == id) _relatedLoading.value = false
            }
        }
    }

    /** Prefetch related for upcoming pager pages so the rail is ready before settle. */
    fun prefetchRelatedArticles(articleIds: List<String>) {
        articleIds.forEach { id ->
            val trimmed = id.trim()
            if (trimmed.isNotEmpty() && _relatedByArticleId.value[trimmed] == null) {
                loadRelatedArticles(trimmed, setVisible = false)
            }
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
        relatedJob?.cancel()
        relatedJob = null
        _relatedForArticleId.value = null
        _relatedArticles.value = emptyList()
        _relatedLoading.value = false
        // Keep relatedByArticleId cache warm across hub switches.
    }

    fun loadStoryStack(articleId: String) {
        val id = articleId.trim()
        if (id.isEmpty()) return
        if (_stackForArticleId.value == id && _stackArticles.value.isNotEmpty()) return
        viewModelScope.launch {
            _stackForArticleId.value = id
            _relatedForArticleId.value = null
            _relatedArticles.value = emptyList()
            val remote = remoteDataSource
            val stack = if (remote != null) {
                runCatching { remote.fetchStoryStack(id, limit = 8) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            if (_stackForArticleId.value == id) {
                _stackArticles.value = stack.distinctBy { article -> article.publisher.id }
            }
        }
    }

    fun openStackDeck(article: Article) {
        val id = article.id.trim()
        if (id.isEmpty()) return
        _stackDeckTitle.value = article.stackTitle?.trim().orEmpty().ifBlank {
            article.headline.toFeedHeadlineDisplay().take(80)
        }
        viewModelScope.launch {
            newsAnalytics.recordStackOpen(id)
        }
        loadStoryStack(id)
    }

    fun clearStackArticles() {
        _stackForArticleId.value = null
        _stackArticles.value = emptyList()
        _stackDeckTitle.value = ""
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
        const val SESSION_BACK_STACK_CAP = 40
        const val LOAD_MORE_REMAINING_THRESHOLD = 8
        const val MIN_FORWARD_INVENTORY = 40
        /** Cap hard PTR / rebuild remote walks — soft-continue fills deeper inventory. */
        /** Walk enough remote pages on PTR/open so unread inventory isn't capped at ~1 card. */
        const val HARD_REFRESH_MAX_UNSEEN_PAGES = 50
        const val FILL_UNREAD_MAX_ATTEMPTS = 2
        const val SOFT_CONTINUE_COOLDOWN_MS = 8_000L

        /** Strip hubs users tap most — warm these first for fast paint. */
        val PRIORITY_WARM_HUBS: List<String> = buildList {
            if (FeedHub.VIDEOS_HUB_ENABLED) add(FeedHub.VIDEOS_LABEL)
            add(FeedHub.TRENDING_AI_LABEL)
            add(FeedHub.Technology.displayName)
            add(FeedHub.JobsAndCareers.displayName)
            add(FeedHub.PoliticsNews.displayName)
            add(FeedHub.EntertainmentNews.displayName)
            add(FeedHub.Sports.displayName)
            add(FeedHub.ExamAndCurrentAffairs.displayName)
        }

        /** Let the first Videos clip claim bandwidth before sibling hub fetches. */
        const val VIDEOS_ADJACENT_WARM_DEFER_MS = 900L

        fun isPriorityWarmHub(topic: String): Boolean =
            PRIORITY_WARM_HUBS.any { it.equals(topic, ignoreCase = true) } ||
                topic.equals(FeedHub.VIDEOS_LABEL, ignoreCase = true)
    }
}

package com.prod.contentnews.feature.feed

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.FeedPage
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.SharePostcard
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.stableKey
import com.prod.contentnews.feature.ritual.RitualDashboardScreen
import com.prod.contentnews.feature.ritual.buildMindFuelWrapped
import com.prod.contentnews.feature.ritual.RitualGateScreen
import com.prod.contentnews.feature.ritual.RitualOnboardingScreen
import com.prod.contentnews.feature.ritual.ritualLast7DaySnapshot
import com.prod.contentnews.feature.ritual.ritualTodayIso
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.localization.localizedName
import com.prod.contentnews.core.localization.stripLabelLocalized
import com.prod.contentnews.ui.components.FeedCardSkeleton
import com.prod.contentnews.ui.components.TobMark
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.accentSoftColor
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.BriefSparkBurst
import com.prod.contentnews.ui.theme.SavePulseRing
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.LocalSparkReduceMotion
import com.prod.contentnews.ui.theme.emberProgressVisual
import com.prod.contentnews.ui.theme.sparkRewardColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.ui.theme.relativeLuminance
import com.prod.contentnews.util.buildCategoryImagePool
import com.prod.contentnews.util.FEED_SUMMARY_WORD_LIMIT
import com.prod.contentnews.util.feedAttributionLine
import com.prod.contentnews.util.feedBodyText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.isYouTubeVideoUrl
import com.prod.contentnews.util.LocalCategoryImagePool
import com.prod.contentnews.util.playbackVideoUrl
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.rememberHeroImageWidthPx
import com.prod.contentnews.util.rememberVideoAutoplayEnabled
import com.prod.contentnews.util.sanitizeNewsText
import com.prod.contentnews.util.toFeedHeadlineDisplay
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Show the Related briefs strip on every Nth story (not every card). */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false,
    deferColdStartRefresh: Boolean = false,
    openMindFuel: Boolean = false,
    onOpenMindFuelConsumed: () -> Unit = {},
) {
    val shareScope = rememberCoroutineScope()
    val viewModel: FeedViewModel = viewModel {
        FeedViewModel(
            observeTrustedFeed = dependencies.observeTrustedFeed,
            refreshNews = dependencies.refreshNews,
            loadMoreFeed = dependencies.loadMoreFeed,
            saveArticle = dependencies.saveArticle,
            markArticleRead = dependencies.markArticleRead,
            preferencesRepository = dependencies.preferencesRepository,
            newsAnalytics = dependencies.newsAnalytics,
            authRepository = dependencies.authRepository,
            remoteDataSource = dependencies.remoteDataSource,
            articleSpeechReader = dependencies.articleSpeechReader,
        )
    }
    val articles by viewModel.feed.collectAsState()
    val seenOnlyInventory by viewModel.seenOnlyInventory.collectAsState()
    val feedPages by viewModel.feedPages.collectAsState()
    val speakingArticleId by viewModel.speakingArticleId.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val isHubFetching by viewModel.isHubFetching.collectAsState()
    val scrollToTopSignal by viewModel.scrollToTopSignal.collectAsState()
    val loopToStartSignal by viewModel.loopToStartSignal.collectAsState()
    val hubExhausted by viewModel.hubExhausted.collectAsState()
    val loadError by viewModel.loadError.collectAsState()
    val loadErrorMessage by viewModel.loadErrorMessage.collectAsState()
    val refreshMessage by viewModel.refreshMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val selectedTopic by viewModel.selectedTopic.collectAsState()
    val videoSession = rememberFeedVideoSession(isVideosTopic(selectedTopic))
    val playbackArticles by rememberUpdatedState(articles)
    DisposableEffect(videoSession) {
        videoSession?.playbackReporter = { videoId, metadata ->
            playbackArticles.firstOrNull { it.videoUrl?.contains(videoId) == true }?.let { article ->
                shareScope.launch { dependencies.newsAnalytics.recordVideoPlayback(article.id, metadata) }
            }
        }
        onDispose { videoSession?.playbackReporter = null }
    }
    var videoSoundOn by remember(isVideosTopic(selectedTopic)) { mutableStateOf(false) }
    val ritualReadingActive by viewModel.ritualReadingActive.collectAsState()
    val authUser by viewModel.authUser.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val sharePromptArticleId by viewModel.sharePromptArticleId.collectAsState()
    val relatedArticles by viewModel.relatedArticles.collectAsState()
    val relatedForArticleId by viewModel.relatedForArticleId.collectAsState()
    val stackArticles by viewModel.stackArticles.collectAsState()
    val stackForArticleId by viewModel.stackForArticleId.collectAsState()
    val stackDeckTitle by viewModel.stackDeckTitle.collectAsState()
    val showPersonalizeFeed by viewModel.showPersonalizeFeed.collectAsState()
    val showLocationPrompt by viewModel.showLocationPrompt.collectAsState()
    val showRatePrompt by viewModel.showRatePrompt.collectAsState()
    val tunePromptArticle by viewModel.tunePromptArticle.collectAsState()
    val appStrings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    val videoAutoplayEnabled = rememberVideoAutoplayEnabled(preferences.videoWifiOnly)
    var showRegionSheet by remember { mutableStateOf(false) }
    var showRelatedDeck by remember { mutableStateOf(false) }
    var showStackDeck by remember { mutableStateOf(false) }
    // Match iOS: pull-to-refresh only on the first card so it never fights vertical paging.
    var pullToRefreshEnabled by remember { mutableStateOf(true) }
    val regionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val requestCoarseLocation = com.prod.contentnews.platform.rememberCoarseLocationRequester { city, state ->
        viewModel.applyResolvedCity(city, state)
    }

    LaunchedEffect(openMindFuel) {
        if (openMindFuel) {
            viewModel.selectTopic(FeedHub.DailyRitual.displayName)
            onOpenMindFuelConsumed()
        }
    }

    LaunchedEffect(refreshMessage) {
        val message = refreshMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearRefreshMessage()
    }

    LaunchedEffect(authUser?.uid) {
        val uid = authUser?.uid?.trim().orEmpty()
        if (uid.isEmpty()) return@LaunchedEffect
        val unlocked = dependencies.newsAnalytics.referralBadgeUnlocked(uid)
        if (unlocked) {
            dependencies.preferencesRepository.setMindFuelForTwoBadge(true)
        }
    }

    LaunchedEffect(sharePromptArticleId, articles) {
        val id = sharePromptArticleId ?: return@LaunchedEffect
        val article = articles.firstOrNull { it.id == id } ?: return@LaunchedEffect
        viewModel.consumeSharePrompt()
        viewModel.preserveReadingOnNextReturn()
        shareScope.launch {
            com.prod.contentnews.platform.shareArticleToWhatsApp(
                article = article,
                apiBaseUrl = dependencies.apiBaseUrl,
                referrerUserId = authUser?.uid,
            )
        }
    }
    val feedAccent = feedAccentColor()
    val feedTopics = remember(preferences.language, preferences.region) {
        buildFeedTopicLabels(
            favoriteTopics = preferences.favoriteTopics,
            showAllTopics = false,
            language = preferences.language,
            region = preferences.region,
        )
    }
    val navigableTopics = remember(feedTopics) { feedTopics }
    val topicScrollState = rememberScrollState()
    val density = LocalDensity.current
    val categorySwipeThresholdPx = with(density) { 56.dp.toPx() }
    val selectAdjacentCategory: (Int) -> Unit = remember(navigableTopics, selectedTopic) {
        { delta: Int ->
            val currentIndex = navigableTopics.indexOf(selectedTopic).let { index ->
                if (index >= 0) index else 0
            }
            val nextIndex = (currentIndex + delta).coerceIn(0, navigableTopics.lastIndex.coerceAtLeast(0))
            if (navigableTopics.isNotEmpty() && nextIndex != currentIndex) {
                viewModel.selectTopic(navigableTopics[nextIndex])
            }
        }
    }
    val onCategorySwipe by rememberUpdatedState(selectAdjacentCategory)
    val uriHandler = LocalUriHandler.current
    val feedCanvas = feedCanvasColor()
    val feedCardSurface = feedCardSurfaceColor()
    val feedCardInk = feedCardInkColor()

    LaunchedEffect(navigableTopics, selectedTopic) {
        if (navigableTopics.isNotEmpty() && selectedTopic !in navigableTopics) {
            viewModel.selectTopic(FeedHub.TRENDING_LABEL)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.startReadingSession()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val canStartFreshVisit by rememberUpdatedState(!deferColdStartRefresh)
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                Lifecycle.Event.ON_START -> viewModel.onAppForeground(canStartFreshVisit)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // After gate sign-in while already on Mind Fuel, enter streak posts once.
    LaunchedEffect(authUser?.uid) {
        if (selectedTopic == FeedHub.DailyRitual.displayName && authUser != null) {
            viewModel.onRitualAuthReady()
        }
    }

    // Topic strip uses BringIntoViewRequester so the full selected label stays on-screen.

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(feedCanvas),
    ) {
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        )
        PullToRefreshBox(
            // Keep PTR gesture; never show the Material spinner (Inshorts-style silent refresh).
            isRefreshing = false,
            onRefresh = {
                viewModel.resetSessionForFreshFeed()
                viewModel.refresh(
                    scrollToTop = true,
                    announceMessage = true,
                    showUserRefreshIndicator = false,
                )
            },
            enabled = pullToRefreshEnabled,
            indicator = {},
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                FeedTopicStrip(
                    topics = feedTopics,
                    selectedTopic = selectedTopic,
                    onTopicSelected = { topic -> viewModel.selectTopic(topic) },
                    scrollState = topicScrollState,
                    expandedLayout = expandedLayout,
                    language = preferences.language,
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(navigableTopics, selectedTopic, categorySwipeThresholdPx) {
                            if (!isVideosTopic(selectedTopic)) detectCategorySwipe(
                                thresholdPx = categorySwipeThresholdPx,
                                onSwipe = { delta -> onCategorySwipe(delta) },
                            )
                        },
                ) {
                    val onDailyRitual = selectedTopic == FeedHub.DailyRitual.displayName
                    when {
                    onDailyRitual && authUser == null -> {
                        RitualGateScreen(
                            authRepository = dependencies.authRepository,
                            feedCardSurface = feedCardSurface,
                            feedCardInk = feedCardInk,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    onDailyRitual && !preferences.hasCompletedRitualOnboarding -> {
                        RitualOnboardingScreen(
                            feedCardSurface = feedCardSurface,
                            feedCardInk = feedCardInk,
                            onComplete = viewModel::completeRitualOnboarding,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    onDailyRitual && !ritualReadingActive -> {
                        RitualDashboardScreen(
                            preferences = preferences,
                            feedCardSurface = feedCardSurface,
                            feedCardInk = feedCardInk,
                            onStartReading = viewModel::startRitualReading,
                            todayIso = ritualTodayIso(),
                            last7DayIsos = ritualLast7DaySnapshot(),
                            onShareWrapped = {
                                val wrapped = buildMindFuelWrapped(preferences)
                                shareScope.launch {
                                    dependencies.preferencesRepository.setLastWrappedWeekKey(wrapped.weekKey)
                                    com.prod.contentnews.platform.shareText(
                                        title = "Mind Fuel Wrapped",
                                        text = wrapped.shareCaption,
                                    )
                                }
                            },
                            onInviteFriends = {
                                val invite = buildString {
                                    append("Join me on TooBrief Mind Fuel — 10 crisp briefs a day.\n")
                                    append("Finish Day 1 with me and we both level up.\n")
                                    val ref = authUser?.uid?.trim().orEmpty()
                                    append("https://toobrief.com/?utm_source=toobrief_app&utm_medium=share&utm_campaign=invite")
                                    if (ref.isNotEmpty()) append("&ref=$ref")
                                }
                                com.prod.contentnews.platform.shareText(
                                    title = "Invite to TooBrief",
                                    text = invite,
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    isLoading && articles.isEmpty() -> {
                        FeedCardSkeleton(modifier = Modifier.fillMaxSize())
                    }
                    articles.isEmpty() -> {
                        LaunchedEffect(
                            selectedTopic,
                            hubExhausted,
                            isHubFetching,
                            loadError,
                            isLoadingMore,
                            articles.size,
                        ) {
                            if (
                                articles.isEmpty() &&
                                !hubExhausted &&
                                !isHubFetching &&
                                !loadError &&
                                !isLoadingMore
                            ) {
                                viewModel.loadMoreIfNeeded(currentIndex = 0, storyCount = 0)
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = if (loadError) {
                                    loadErrorMessage ?: "Couldn't connect. Your saved news is still available."
                                } else if (seenOnlyInventory) {
                                    "You're caught up on the available $selectedTopic stories. Try another category or check again for new briefs."
                                } else {
                                    "Fresh $selectedTopic briefs are being prepared."
                                },
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { viewModel.selectTopic(FeedHub.TRENDING_LABEL) }) {
                                Text("Read latest headlines")
                            }
                            TextButton(onClick = {
                                viewModel.refresh(scrollToTop = false, showUserRefreshIndicator = false,
                                    allowInitialSkeleton = false, softHubRefresh = true)
                            }) { Text("Try this category again") }
                        }
                    }
                    else -> {
                        val showRitualProgress = onDailyRitual && ritualReadingActive
                        val ritualProgressLabel = remember(
                            preferences.learnedCountToday,
                            showRitualProgress,
                        ) {
                            val n = preferences.learnedCountToday.coerceAtMost(DAILY_RITUAL_GOAL)
                            "$n/$DAILY_RITUAL_GOAL"
                        }
                        // Soft "caught up" is inlined in feedPages — keep paging stories after it.
                        val extraPages = 0
                        val pagerState = rememberPagerState(pageCount = { feedPages.size + extraPages })

                        LaunchedEffect(pagerState) {
                            snapshotFlow {
                                // First card at rest (or pulling down): allow refresh.
                                // Any upward page progress disables PTR so swipe-next stays free.
                                pagerState.currentPage == 0 &&
                                    pagerState.currentPageOffsetFraction >= -0.001f
                            }.collect { onFirstCard ->
                                pullToRefreshEnabled = onFirstCard
                            }
                        }
                        DisposableEffect(Unit) {
                            onDispose { pullToRefreshEnabled = true }
                        }

                        val visiblePageKey = feedPages.getOrNull(pagerState.settledPage)?.stableKey()
                        // Track visibility immediately; defer network-heavy related/stack until
                        // the pager is idle so swipe frames stay free of settle jank.
                        LaunchedEffect(pagerState.settledPage, visiblePageKey) {
                            val page = feedPages.getOrNull(pagerState.settledPage)
                            viewModel.onVisiblePageChanged(page, pagerState.settledPage)
                        }
                        LaunchedEffect(pagerState.settledPage, visiblePageKey, feedPages.size) {
                            snapshotFlow { pagerState.isScrollInProgress }
                                .collect { scrolling ->
                                    if (scrolling) return@collect
                                    val page = feedPages.getOrNull(pagerState.settledPage)
                                    val story = (page as? FeedPage.Story)?.article
                                    if (story != null) {
                                        if (story.isViralStack) {
                                            viewModel.loadStoryStack(story.id)
                                        } else {
                                            viewModel.clearStackArticles()
                                            viewModel.loadRelatedArticles(story.id)
                                        }
                                    }
                                    // Warm only the next story — current is loaded above.
                                    val nextStory = (feedPages.getOrNull(pagerState.settledPage + 1) as? FeedPage.Story)
                                        ?.article
                                        ?.takeIf { !it.isViralStack }
                                    if (nextStory != null) {
                                        viewModel.prefetchRelatedArticles(listOf(nextStory.id))
                                    }
                                }
                        }
                        LaunchedEffect(pagerState.settledPage, articles.size) {
                            if (pagerState.isScrollInProgress) return@LaunchedEffect
                            viewModel.loadMoreIfNeeded(pagerState.settledPage, articles.size)
                        }

                        val haptic = LocalHapticFeedback.current
                        var previousSettledPage by remember { mutableStateOf<Int?>(null) }
                        LaunchedEffect(pagerState.settledPage) {
                            val previous = previousSettledPage
                            previousSettledPage = pagerState.settledPage
                            if (previous != null && previous != pagerState.settledPage) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }

                        var readingPageKey by remember { mutableStateOf<String?>(null) }
                        DisposableEffect(Unit) {
                            onDispose { dependencies.protectReadingArticle(null) }
                        }
                        // When true, background Room sync may re-seek the current story.
                        // Disabled while an open/stale/pull refresh forces a fresh top.
                        var restoreReadingPosition by remember { mutableStateOf(true) }

                        // Soft end: hub inventory exhausted — no wrap / no duplicate loop.
                        LaunchedEffect(loopToStartSignal) {
                            // Deprecated — wrap-to-start disabled to avoid duplicate news.
                        }

                        LaunchedEffect(pagerState.settledPage) {
                            if (!restoreReadingPosition) return@LaunchedEffect
                            feedPages.getOrNull(pagerState.settledPage)?.stableKey()?.let { key ->
                                readingPageKey = key
                            }
                            dependencies.protectReadingArticle(
                                (feedPages.getOrNull(pagerState.settledPage) as? FeedPage.Story)?.article?.id,
                            )
                        }

                        // Pull-to-refresh / open / topic change — jump to first unseen story.
                        // Key only on scrollToTopSignal: learnedArticleIdsToday updates every ~2s
                        // of dwell and must not auto-advance the pager while the user is reading.
                        LaunchedEffect(scrollToTopSignal) {
                            if (scrollToTopSignal > 0 && feedPages.isNotEmpty()) {
                                restoreReadingPosition = false
                                val targetIndex = 0
                                readingPageKey = feedPages[targetIndex].stableKey()
                                dependencies.protectReadingArticle(
                                    (feedPages[targetIndex] as? FeedPage.Story)?.article?.id,
                                )
                                pagerState.scrollToPage(targetIndex)
                                restoreReadingPosition = true
                            }
                        }

                        // Keep the same story/postcard if the list changes (topic filters, refresh).
                        // Do not auto-advance when a card is marked read — queue stays stable while scrolling.
                        val pageKeys = remember(feedPages) { feedPages.joinToString(",") { it.stableKey() } }
                        LaunchedEffect(pageKeys) {
                            if (!restoreReadingPosition) return@LaunchedEffect
                            if (pagerState.isScrollInProgress) return@LaunchedEffect
                            if (feedPages.isEmpty()) return@LaunchedEffect
                            if (pagerState.currentPage > feedPages.lastIndex) {
                                pagerState.scrollToPage(feedPages.lastIndex.coerceAtLeast(0))
                                return@LaunchedEffect
                            }
                            val showingKey = feedPages.getOrNull(pagerState.currentPage)?.stableKey()
                            val targetKey = readingPageKey ?: showingKey ?: return@LaunchedEffect
                            if (readingPageKey == null) readingPageKey = targetKey
                            if (showingKey == targetKey) return@LaunchedEffect
                            val newIndex = feedPages.indexOfFirst { it.stableKey() == targetKey }
                            if (newIndex >= 0 && newIndex != pagerState.currentPage) {
                                pagerState.scrollToPage(newIndex)
                            } else if (newIndex < 0) {
                                // The old pin was read/removed in a new visit. Pin the new
                                // visible card rather than keeping a stale protected ID.
                                readingPageKey = showingKey
                                dependencies.protectReadingArticle(
                                    (feedPages.getOrNull(pagerState.currentPage) as? FeedPage.Story)?.article?.id,
                                )
                            }
                        }

                        val platformContext = LocalPlatformContext.current
                        val heroWidthPx = rememberHeroImageWidthPx()
                        val categoryImagePool = remember(articles) { buildCategoryImagePool(articles) }
                        LaunchedEffect(
                            pagerState.settledPage,
                            feedPages.size,
                            dependencies.apiBaseUrl,
                            heroWidthPx,
                            selectedTopic,
                        ) {
                            val imageLoader = SingletonImageLoader.get(platformContext)
                            val prefetchStart = pagerState.settledPage + 1
                            val prefetchEnd = (pagerState.settledPage + 2).coerceAtMost(feedPages.lastIndex)
                            val videoUrls = mutableListOf<String>()
                            for (index in prefetchStart..prefetchEnd) {
                                when (val feedPage = feedPages.getOrNull(index) ?: continue) {
                                    is FeedPage.Story -> {
                                        // Primary proxy URL only — avoids stampeding the image endpoint
                                        // with every fallback candidate during swipe prefetch.
                                        val primary = feedPage.article.heroImageModel(
                                            apiBaseUrl = dependencies.apiBaseUrl,
                                            widthPx = heroWidthPx,
                                        )
                                        if (primary != null) {
                                            imageLoader.enqueue(
                                                ImageRequest.Builder(platformContext)
                                                    .data(primary)
                                                    .size(Size(heroWidthPx, (heroWidthPx * 2) / 3))
                                                    .build(),
                                            )
                                        }
                                        if (isVideosTopic(selectedTopic)) {
                                            feedPage.article.playbackVideoUrl(dependencies.apiBaseUrl)
                                                ?.takeIf { url -> !url.isYouTubeVideoUrl() }
                                                ?.let { videoUrls += it }
                                        }
                                    }
                                    is FeedPage.Postcard -> {
                                        imageLoader.enqueue(
                                            ImageRequest.Builder(platformContext)
                                                .data(feedPage.postcard.imageUrl)
                                                .size(Size(heroWidthPx, (heroWidthPx * 16) / 9))
                                                .build(),
                                        )
                                    }
                                    is FeedPage.CaughtUp -> Unit
                                }
                            }
                            if (videoUrls.isNotEmpty()) {
                                prefetchFeedVideoUrls(platformContext, videoUrls.take(2))
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            CompositionLocalProvider(LocalCategoryImagePool provides categoryImagePool) {
                                VerticalPager(
                                    state = pagerState,
                                    // One neighbor each side — enough prefetch, less mid-swipe jank.
                                    beyondViewportPageCount = 1,
                                    pageSize = PageSize.Fill,
                                    pageSpacing = 0.dp,
                                    // No rubber-band overscroll — it fights Reels-style paging.
                                    overscrollEffect = null,
                                    flingBehavior = PagerDefaults.flingBehavior(
                                        state = pagerState,
                                        pagerSnapDistance = PagerSnapDistance.atMost(1),
                                        decayAnimationSpec = exponentialDecay(
                                            frictionMultiplier = FeedSwipeFlingFrictionMultiplier,
                                        ),
                                        snapAnimationSpec = FeedSwipeSnapSpec,
                                        snapPositionalThreshold = FeedSwipeSnapPositionalThreshold,
                                    ),
                                    key = { page ->
                                        feedPages.getOrNull(page)?.stableKey() ?: "tail-$page"
                                    },
                                    modifier = Modifier.fillMaxSize().padding(bottom = if (showRitualProgress) 56.dp else 0.dp),
                                ) { page ->
                                    val pageModifier = Modifier
                                        .fillMaxSize()
                                        .background(feedCanvas)
                                        .feedSwipeTransform(pagerState, page)
                                    when (val feedPage = feedPages.getOrNull(page)) {
                                                is FeedPage.CaughtUp -> {
                                                    Box(
                                                        modifier = pageModifier,
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier.padding(24.dp),
                                                        ) {
                                                            Text(
                                                                text = if (loadError) "You're offline or the feed is unavailable" else "You're caught up",
                                                                style = MaterialTheme.typography.titleLarge.copy(
                                                                    color = feedCardInkColor(),
                                                                    fontWeight = FontWeight.Bold,
                                                                ),
                                                                textAlign = TextAlign.Center,
                                                            )
                                                            Spacer(modifier = Modifier.height(8.dp))
                                                            Text(
                                                                text = if (loadError) "More stories couldn't load. Check your connection and retry."
                                                                    else "These are all the available stories in this category. Refresh for new briefs or explore another category.",
                                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                                    color = feedCardMutedColor(),
                                                                ),
                                                                textAlign = TextAlign.Center,
                                                            )
                                                            Spacer(modifier = Modifier.height(16.dp))
                                                            TextButton(onClick = { viewModel.refresh(scrollToTop = true) }) {
                                                                Text(
                                                                    "Refresh",
                                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = feedAccent,
                                                                    ),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                is FeedPage.Postcard -> {
                                                    if (feedPage.postcard.isUnfold) {
                                                        UnfoldFeedCard(
                                                            postcard = feedPage.postcard,
                                                            accent = feedAccent,
                                                            modifier = pageModifier.padding(
                                                                horizontal = 4.dp,
                                                                vertical = 4.dp,
                                                            ),
                                                        )
                                                    } else {
                                                    SharePostcardCard(
                                                        postcard = feedPage.postcard,
                                                        onShare = {
                                                            viewModel.recordPostcardShare(feedPage.postcard.id)
                                                            com.prod.contentnews.platform.shareText(
                                                                title = feedPage.postcard.ctaLabel,
                                                                text = buildString {
                                                                    append(feedPage.postcard.shareText.trim())
                                                                    append("\n\n")
                                                                    append(feedPage.postcard.shareUrl)
                                                                    append("\n\n— TooBrief · Lumen")
                                                                },
                                                            )
                                                        },
                                                        feedCardSurface = feedCardSurface,
                                                        modifier = pageModifier.padding(horizontal = Dimens.CardOuterMargin, vertical = 6.dp),
                                                    )
                                                    }
                                                }
                                                is FeedPage.Story, null -> {
                                                    val article = (feedPage as? FeedPage.Story)?.article
                                                        ?: articles.lastOrNull()
                                                        ?: return@VerticalPager
                                                    val openShare: () -> Unit = {
                                                        viewModel.recordShare(article.id)
                                                        shareScope.launch {
                                                            com.prod.contentnews.platform.shareArticleToWhatsApp(
                                                                article = article,
                                                                apiBaseUrl = dependencies.apiBaseUrl,
                                                                referrerUserId = authUser?.uid,
                                                            )
                                                        }
                                                        Unit
                                                    }
                                                    if (isVideosTopic(selectedTopic)) {
                                                        VideoFeedPost(
                                                            article = article,
                                                            imageModel = article.heroImageModel(
                                                                dependencies.apiBaseUrl,
                                                                widthPx = heroWidthPx,
                                                            ),
                                                            apiBaseUrl = dependencies.apiBaseUrl,
                                                            isActive = pagerState.settledPage == page && !pagerState.isScrollInProgress,
                                                            videoAutoplayEnabled = videoAutoplayEnabled,
                                                            soundOn = videoSoundOn,
                                                            onSoundChange = { videoSoundOn = it },
                                                            session = videoSession,
                                                            onNext = { shareScope.launch {
                                                                if (page < feedPages.lastIndex) {
                                                                    pagerState.animateScrollToPage(
                                                                        page + 1,
                                                                        animationSpec = FeedSwipeSnapSpec,
                                                                    )
                                                                } else {
                                                                    viewModel.loadMoreIfNeeded(page, articles.size)
                                                                }
                                                            } },
                                                            onOpen = {
                                                                videoSession?.pausePlayback?.invoke()
                                                                onOpenArticle(article.id)
                                                            },
                                                            onSavedChange = { saved ->
                                                                viewModel.setSaved(article.id, saved)
                                                            },
                                                            onShare = openShare,
                                                            modifier = pageModifier,
                                                        )
                                                    } else {
                                                        LumenBriefCard(
                                                            article = article,
                                                            imageModel = article.heroImageModel(
                                                                dependencies.apiBaseUrl,
                                                                widthPx = heroWidthPx,
                                                            ),
                                                            apiBaseUrl = dependencies.apiBaseUrl,
                                                            isActive = pagerState.settledPage == page,
                                                            videoAutoplayEnabled = videoAutoplayEnabled,
                                                            isLearned = article.id in preferences.learnedArticleIdsToday,
                                                            isSpeaking = speakingArticleId == article.id,
                                                            listenLabel = appStrings.listen,
                                                            stopListeningLabel = appStrings.stopListening,
                                                            onOpen = { onOpenArticle(article.id) },
                                                            onSavedChange = { saved ->
                                                                viewModel.setSaved(article.id, saved)
                                                            },
                                                            onToggleSpeak = { viewModel.toggleSpeak(article) },
                                                            onShare = openShare,
                                                            expandedLayout = expandedLayout,
                                                            feedCardSurface = feedCardSurface,
                                                            feedCardInk = feedCardInk,
                                                            relatedPreview = relatedArticles
                                                                .takeIf { relatedForArticleId == article.id }
                                                                ?.firstOrNull(),
                                                            relatedThumbUrls = relatedArticles
                                                                .takeIf { relatedForArticleId == article.id }
                                                                ?.mapNotNull { related ->
                                                                    related.thumbnailUrl
                                                                        ?: related.imageUrl
                                                                        ?: related.posterUrl
                                                                }
                                                                .orEmpty()
                                                                .take(3),
                                                            viralStackTitle = article.stackTitle?.takeIf {
                                                                article.isViralStack
                                                            },
                                                            viralStackThumbUrls = if (article.isViralStack) {
                                                                article.stackThumbUrls.ifEmpty {
                                                                    stackArticles
                                                                        .takeIf { stackForArticleId == article.id }
                                                                        ?.mapNotNull { related ->
                                                                            related.thumbnailUrl
                                                                                ?: related.imageUrl
                                                                                ?: related.posterUrl
                                                                        }
                                                                        .orEmpty()
                                                                        .take(3)
                                                                }
                                                            } else {
                                                                emptyList()
                                                            },
                                                            onViralStackOpen = if (article.isViralStack) {
                                                                {
                                                                    viewModel.openStackDeck(article)
                                                                    showStackDeck = true
                                                                }
                                                            } else {
                                                                null
                                                            },
                                                            onRelatedOpen = if (
                                                                !article.isViralStack &&
                                                                relatedForArticleId == article.id &&
                                                                relatedArticles.isNotEmpty()
                                                            ) {
                                                                {
                                                                    viewModel.openRelatedDeck(article.id)
                                                                    showRelatedDeck = true
                                                                }
                                                            } else {
                                                                null
                                                            },
                                                            isFollowingPublisher = article.publisher.id in preferences.favoritePublisherIds,
                                                            onFollowPublisherChange = { followed ->
                                                                viewModel.setPublisherFollowed(
                                                                    article.publisher.id,
                                                                    followed,
                                                                    article.publisher.name,
                                                                )
                                                            },
                                                            onTuneTopics = { viewModel.openTuneTopics(article) },
                                                            followLabel = appStrings.follow,
                                                            followingLabel = appStrings.following,
                                                            relatedBriefsLabel = appStrings.relatedBriefs,
                                                            relatedBriefsSubtitle = appStrings.relatedBriefsSubtitle,
                                                            modifier = pageModifier,
                                                        )
                                                    }
                                                }
                                            }
                                }
                            }
                            if (showRitualProgress) {
                                val learnedN = preferences.learnedCountToday.coerceIn(0, DAILY_RITUAL_GOAL)
                                val ritualDone = learnedN >= DAILY_RITUAL_GOAL
                                val emberRaw = learnedN.toFloat() / DAILY_RITUAL_GOAL
                                val emberVisual = emberProgressVisual(emberRaw)
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    // Ember Progress — goal-gradient fill under Mind Fuel chrome
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(feedCardSurface.copy(alpha = 0.55f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(emberVisual.coerceIn(0.02f, 1f))
                                                .height(3.dp)
                                                .background(
                                                    if (ritualDone) sparkRewardColor() else feedAccent,
                                                    RoundedCornerShape(2.dp),
                                                ),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Mind Fuel",
                                            modifier = Modifier
                                                .clickable(onClick = viewModel::exitRitualReading)
                                                .background(
                                                    color = feedCardSurface.copy(alpha = 0.92f),
                                                    shape = RoundedCornerShape(Dimens.ChipRadius),
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = feedAccent,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        )
                                        Text(
                                            text = if (ritualDone) "Charged" else ritualProgressLabel,
                                            modifier = Modifier
                                                .background(
                                                    color = if (ritualDone) sparkRewardColor() else feedAccent,
                                                    shape = RoundedCornerShape(Dimens.ChipRadius),
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = if (ritualDone) {
                                                    feedCardInk
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimary
                                                },
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        if (showRegionSheet) {
            ModalBottomSheet(
                onDismissRequest = { showRegionSheet = false },
                sheetState = regionSheetState,
                containerColor = feedCardSurface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .padding(bottom = 28.dp),
                ) {
                    Text(
                        text = "Region",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = feedCardInk,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Shapes local packs on Discover and optional hub filters.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = feedCardMutedColor()),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    NewsRegion.entries.forEach { region ->
                        val selected = region == preferences.region
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.HubRailMinHeight)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    shareScope.launch {
                                        dependencies.preferencesRepository.setRegion(region)
                                    }
                                    showRegionSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = region.localizedName(preferences.language),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) feedAccent else feedCardInk,
                                ),
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .height(2.dp)
                                        .width(28.dp)
                                        .background(feedAccent, RoundedCornerShape(1.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showRelatedDeck && relatedArticles.isNotEmpty()) {
            RelatedStoriesDeck(
                articles = relatedArticles,
                apiBaseUrl = dependencies.apiBaseUrl,
                onDismiss = { showRelatedDeck = false },
                onOpenBrief = { articleId ->
                    showRelatedDeck = false
                    onOpenArticle(articleId)
                },
                accent = feedAccent,
            )
        }

        if (showStackDeck && stackArticles.isNotEmpty()) {
            RelatedStoriesDeck(
                articles = stackArticles,
                apiBaseUrl = dependencies.apiBaseUrl,
                deckTitle = stackDeckTitle.ifBlank { "Trending story" },
                onDismiss = {
                    showStackDeck = false
                    viewModel.clearStackArticles()
                },
                onOpenBrief = { articleId ->
                    showStackDeck = false
                    onOpenArticle(articleId)
                },
                accent = feedAccent,
            )
        }

        val selectedSignalLabels = remember(preferences.favoriteTopics) {
            InterestCard.selectedLabelsFromFavorites(preferences.favoriteTopics)
        }

        PersonalizeFeedSheet(
            visible = showPersonalizeFeed,
            initialInterested = selectedSignalLabels,
            initialNotInterested = remember(preferences.hiddenCategories) {
                InterestCard.onboardingCards
                    .filter { card ->
                        card != InterestCard.Trending &&
                            card.categories.isNotEmpty() &&
                            card.categories.all { it in preferences.hiddenCategories }
                    }
                    .map { it.label }
                    .toSet()
            },
            onDismiss = { viewModel.dismissPersonalizeFeed(skip = true) },
            onSkip = { viewModel.dismissPersonalizeFeed(skip = true) },
            onSave = { interested, notInterested ->
                viewModel.savePersonalizeFeed(interested, notInterested)
            },
            showSignInHint = authUser == null,
            onSignInHint = null,
        )

        LocationAccessSheet(
            visible = showLocationPrompt,
            onAllow = {
                requestCoarseLocation()
            },
            onNotNow = { viewModel.dismissLocationPrompt(permanent = false) },
            onDismiss = { viewModel.dismissLocationPrompt(permanent = false) },
        )

        if (showRatePrompt) {
            RateAppPromptDialog(
                accent = feedAccent,
                onLater = { viewModel.dismissRatePromptLater() },
                onRateNow = {
                    viewModel.completeRatePrompt()
                    com.prod.contentnews.platform.requestAppReview()
                },
                title = appStrings.ratePromptTitle,
                body = appStrings.ratePromptBody,
                rateNowLabel = appStrings.rateNow,
                laterLabel = appStrings.rateLater,
            )
        }

        tunePromptArticle?.let { article ->
            TuneBriefTopicsSheet(
                article = article,
                selectedLabels = selectedSignalLabels,
                hiddenCategories = preferences.hiddenCategories,
                accent = feedAccent,
                onBoost = { option, enable -> viewModel.boostTuneTopic(option, enable) },
                onMute = { option, enable -> viewModel.muteTuneTopic(option, enable) },
                title = appStrings.tuneBriefTopics,
                body = appStrings.tuneBriefTopicsBody,
                onShareFeedback = {
                    viewModel.dismissTuneTopics()
                    shareScope.launch {
                        com.prod.contentnews.platform.shareText(
                            title = "TooBrief feedback",
                            text = buildString {
                                append("Feedback on TooBrief brief:\n")
                                append(article.headline)
                                append("\n")
                                append(article.originalUrl)
                            },
                        )
                    }
                },
                onDismiss = { viewModel.dismissTuneTopics() },
            )
        }
    }
}
private suspend fun PointerInputScope.detectCategorySwipe(
    thresholdPx: Float,
    onSwipe: (Int) -> Unit,
) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val pointerId = awaitFirstDown(requireUnconsumed = false).id
        var totalX = 0f
        var totalY = 0f
        var lockedHorizontal: Boolean? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
            if (change.isConsumed && lockedHorizontal != true) return@awaitEachGesture
            val dx = change.position.x - change.previousPosition.x
            val dy = change.position.y - change.previousPosition.y
            totalX += dx
            totalY += dy
            when (lockedHorizontal) {
                null -> {
                    if (abs(totalX) > touchSlop || abs(totalY) > touchSlop) {
                        lockedHorizontal = when {
                            hasHorizontalCategoryIntent(totalX, totalY, touchSlop) -> true
                            abs(totalY) >= abs(totalX) -> false
                            else -> null
                        }
                        if (lockedHorizontal == true) {
                            change.consume()
                        } else if (lockedHorizontal == false) {
                            return@awaitEachGesture
                        }
                    }
                }
                true -> change.consume()
                false -> return@awaitEachGesture
            }
            if (!change.pressed) break
        }
        if (lockedHorizontal == true) {
            when {
                totalX <= -thresholdPx -> onSwipe(+1)
                totalX >= thresholdPx -> onSwipe(-1)
            }
        }
    }
}


@Composable
private fun FeedTopicStrip(
    topics: List<String>,
    selectedTopic: String,
    onTopicSelected: (String) -> Unit,
    scrollState: androidx.compose.foundation.ScrollState,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false,
    language: com.prod.contentnews.core.model.AppLanguage = com.prod.contentnews.core.model.AppLanguage.English,
) {
    val accent = feedAccentColor()
    val soft = accentSoftColor()
    val muted = feedCardMutedColor()
    val ink = feedCardInkColor()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(feedCanvasColor())
            .horizontalScroll(scrollState)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        topics.forEach { topic ->
            key(topic) {
                val selected = topic == selectedTopic
                val bringIntoViewRequester = remember { BringIntoViewRequester() }
                LaunchedEffect(selectedTopic) {
                    if (topic == selectedTopic) {
                        bringIntoViewRequester.bringIntoView()
                    }
                }
                val isMindFuel = topic == FeedHub.DailyRitual.displayName
                val underlineWidth by animateDpAsState(
                    targetValue = if (selected) 28.dp else 0.dp,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
                    label = "hubUnderline",
                )
                val labelWeight by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = tween(160),
                    label = "hubLabelWeight",
                )
                Column(
                    modifier = Modifier
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .heightIn(min = Dimens.MinTouch)
                        .clip(RoundedCornerShape(Dimens.ChipRadius))
                        .background(if (selected) soft else Color.Transparent)
                        .clickable { onTopicSelected(topic) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (isMindFuel) "Mind Fuel" else stripLabelLocalized(topic, language),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accent else muted,
                            fontSize = if (expandedLayout) 14.sp else 13.sp,
                            letterSpacing = (0.1f + labelWeight * 0.12f).sp,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .height(3.dp)
                            .width(underlineWidth)
                            .background(if (selected) accent else Color.Transparent, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun SharePostcardCard(
    postcard: SharePostcard,
    onShare: () -> Unit,
    feedCardSurface: Color,
    modifier: Modifier = Modifier,
) {
    val postcardRequest = rememberHeroImageRequest(postcard.imageUrl)
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    val body = postcard.shareText.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .take(4)
        .joinToString(" ")
        .ifBlank { "Short news that teaches you something — share with a friend." }
    Card(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.CardOuterMargin, vertical = 6.dp),
        shape = RoundedCornerShape(Dimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        // No shadow while paging — elevation paints every frame and feels like hang.
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top hero — same visual weight as Inshorts story cards.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f),
            ) {
                AsyncImage(
                    model = postcardRequest ?: postcard.imageUrl,
                    contentDescription = postcard.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.58f)
                    .padding(horizontal = Dimens.CardPadding)
                    .padding(top = 12.dp, bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TobMark(size = 22.dp, cornerRadius = 6.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TooBrief",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = ink,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = postcard.ctaLabel.ifBlank { "Share" },
                            tint = ink,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = postcard.title.ifBlank { "TooBrief" },
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.15).sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = ink.copy(alpha = 0.68f),
                        fontWeight = FontWeight.Normal,
                        fontSize = 15.5.sp,
                        lineHeight = 23.sp,
                        letterSpacing = 0.1.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Share a brief that teaches something",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = muted.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onShare,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = postcard.ctaLabel.ifBlank { "Share on WhatsApp" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }
    }
}

private fun isVideosTopic(topic: String): Boolean =
    FeedHub.VIDEOS_HUB_ENABLED &&
        (topic == FeedHub.VIDEOS_LABEL || topic.equals("Videos", ignoreCase = true))

private fun isJobsTopic(topic: String): Boolean =
    topic.equals(FeedHub.JobsAndCareers.displayName, ignoreCase = true) ||
        topic.equals("Jobs & Careers", ignoreCase = true) ||
        topic.equals("Jobs", ignoreCase = true)

private fun isExamTopic(topic: String): Boolean =
    topic.equals(FeedHub.ExamAndCurrentAffairs.displayName, ignoreCase = true) ||
        topic.equals("Exam", ignoreCase = true)

@Composable
fun LumenBriefCard(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    onOpen: () -> Unit,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false,
    feedCardSurface: Color = feedCardSurfaceColor(),
    feedCardInk: Color = feedCardInkColor(),
    isLearned: Boolean = false,
    onHeroUnavailable: (() -> Unit)? = null,
    isSpeaking: Boolean = false,
    listenLabel: String = "Listen",
    stopListeningLabel: String = "Stop listening",
    onToggleSpeak: () -> Unit = {},
    relatedPreview: Article? = null,
    relatedThumbUrls: List<String> = emptyList(),
    onRelatedOpen: (() -> Unit)? = null,
    isFollowingPublisher: Boolean = false,
    onFollowPublisherChange: ((Boolean) -> Unit)? = null,
    onTuneTopics: (() -> Unit)? = null,
    followLabel: String = "Follow",
    followingLabel: String = "Following",
    relatedBriefsLabel: String = "Related briefs",
    relatedBriefsSubtitle: String = "Same story, other angles",
    viralStackTitle: String? = null,
    viralStackThumbUrls: List<String> = emptyList(),
    onViralStackOpen: (() -> Unit)? = null,
) {
    val accent = feedAccentColor()
    val muted = feedCardMutedColor()
    val reward = sparkRewardColor()
    val reduceMotion = LocalSparkReduceMotion.current
    val metaSize = if (expandedLayout) 12.sp else 11.sp
    val showViralStack = onViralStackOpen != null &&
        !viralStackTitle.isNullOrBlank()
    // No settle fade — alpha animation after snap makes swipe-up feel laggy.
    val showRelated = !showViralStack &&
        onRelatedOpen != null &&
        (relatedPreview != null || relatedThumbUrls.isNotEmpty())

    Card(
        onClick = onOpen,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.CardOuterMargin, vertical = 6.dp),
        shape = RoundedCornerShape(Dimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        // Flat during swipe — Material elevation shadows stall mid-fling on many OEMs.
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val textMeasurer = rememberTextMeasurer()
            val headline = remember(article.headline) { article.headline.toFeedHeadlineDisplay() }
            val brief = remember(article) { article.feedBodyText(wordLimit = FEED_SUMMARY_WORD_LIMIT) }
            val attribution = article.feedAttributionLine()
            val sans = MaterialTheme.typography.bodyLarge.fontFamily
            val headlineMaxLines = 3
            // Inshorts-like air between bold title and charcoal body.
            val titleBodyGap = 10.dp
            val headlineStyle = MaterialTheme.typography.titleLarge.copy(
                fontFamily = sans,
                fontWeight = FontWeight.Bold,
                fontSize = if (expandedLayout) 21.sp else 20.sp,
                lineHeight = if (expandedLayout) 27.sp else 25.sp,
                letterSpacing = (-0.15).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
            )
            val briefStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = sans,
                fontWeight = FontWeight.Normal,
                fontSize = if (expandedLayout) 16.sp else 15.5.sp,
                // ~1.5× leading — readable paragraph rhythm like Inshorts.
                lineHeight = if (expandedLayout) 24.sp else 23.sp,
                letterSpacing = 0.1.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
            )
            // Soft charcoal — high contrast title, easier long-read body.
            val briefColor = feedCardInk.copy(alpha = 0.68f)
            val attributionStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = sans,
                fontSize = metaSize,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.1.sp,
            )
            val textWidth = with(density) { (maxWidth - Dimens.CardPadding * 2).roundToPx().coerceAtLeast(1) }
            val textConstraints = Constraints(maxWidth = textWidth)
            val chromeHeight = 48.dp
            val stackHeight = if (showViralStack) 64.dp else 0.dp
            // Only subtract related height when the strip is actually shown.
            val relatedHeight = if (showRelated) 64.dp else 0.dp
            val footerHeight = 36.dp
            // Hero flexes with weight(1f) to eat leftover height (no empty white under footer).
            val heroMin = minOf(maxWidth * 0.40f, 148.dp)
            // Budget text assuming a mid-size hero so the brief still fits without scroll.
            val plannedHero = minOf(maxWidth * 2f / 3f, maxHeight * 0.40f, 300.dp)
            val bodyAvailableHeight = (
                maxHeight - plannedHero - chromeHeight - footerHeight - relatedHeight - stackHeight
                ).coerceAtLeast(0.dp)
            val textBlockPadding = 8.dp
            val briefMaxLines = remember(
                headline,
                headlineStyle,
                briefStyle,
                textWidth,
                bodyAvailableHeight,
                density,
                showRelated,
            ) {
                val headlineHeightPx = textMeasurer.measure(
                    text = headline,
                    style = headlineStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = headlineMaxLines,
                    constraints = textConstraints,
                ).size.height
                val gapPx = with(density) { (titleBodyGap + textBlockPadding).roundToPx() }
                val budgetPx = with(density) { bodyAvailableHeight.roundToPx() } - headlineHeightPx - gapPx
                val linePx = with(density) { briefStyle.lineHeight.roundToPx().coerceAtLeast(1) }
                (budgetPx / linePx).coerceIn(4, 16)
            }

            Column(modifier = Modifier.fillMaxSize()) {
                LumenHeroMedia(
                    article = article,
                    imageModel = imageModel,
                    apiBaseUrl = apiBaseUrl,
                    isActive = isActive,
                    videoAutoplayEnabled = videoAutoplayEnabled,
                    onHeroUnavailable = onHeroUnavailable,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = heroMin),
                )

                // Publisher + Follow + actions sit below the image (Inshorts chrome row).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = Dimens.CardPadding, end = 6.dp, top = 10.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = article.publisher.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = feedCardInk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (onFollowPublisherChange != null) {
                        Text(
                            text = if (isFollowingPublisher) followingLabel else followLabel,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isFollowingPublisher) accent else accent.copy(alpha = 0.12f),
                                )
                                .clickable { onFollowPublisherChange(!isFollowingPublisher) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isFollowingPublisher) Color.White else accent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            ),
                        )
                    }
                    if (isLearned) {
                        BriefSparkBurst(
                            active = isLearned,
                            color = reward,
                            reduceMotion = reduceMotion,
                        ) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = "Read",
                                tint = reward,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleSpeak,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Filled.VolumeUp else Icons.Outlined.VolumeUp,
                            contentDescription = if (isSpeaking) stopListeningLabel else listenLabel,
                            tint = if (isSpeaking) accent else feedCardInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    SavePulseRing(
                        saved = article.isSaved,
                        ringColor = accent,
                        reduceMotion = reduceMotion,
                    ) {
                        IconButton(
                            onClick = { onSavedChange(!article.isSaved) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (article.isSaved) "Saved" else "Save",
                                tint = if (article.isSaved) accent else feedCardInk,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share",
                            tint = feedCardInk,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Postcard body — bold title, charcoal brief, generous leading.
                key(article.id) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.CardPadding)
                            .padding(top = 6.dp, bottom = 8.dp),
                    ) {
                        Text(
                            text = headline,
                            style = headlineStyle,
                            color = feedCardInk,
                            maxLines = headlineMaxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(titleBodyGap))
                        Text(
                            text = brief,
                            style = briefStyle,
                            color = briefColor,
                            maxLines = briefMaxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (showViralStack && onViralStackOpen != null) {
                    ViralStackBanner(
                        title = viralStackTitle.orEmpty(),
                        thumbUrls = viralStackThumbUrls,
                        onOpen = onViralStackOpen,
                        modifier = Modifier.padding(horizontal = Dimens.CardPadding),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Related only when present — do not reserve empty height that steals brief space.
                if (showRelated && onRelatedOpen != null) {
                    RelatedBriefsStrip(
                        preview = relatedPreview,
                        thumbUrls = relatedThumbUrls,
                        onOpen = onRelatedOpen,
                        ink = feedCardInk,
                        accent = accent,
                        surface = Color.Black.copy(alpha = 0.28f),
                        title = relatedBriefsLabel,
                        fallbackSubtitle = relatedBriefsSubtitle,
                        modifier = Modifier.padding(horizontal = Dimens.CardPadding),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.CardPadding)
                        .padding(top = 2.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isJobCard = article.category == NewsCategory.Jobs ||
                        article.category == NewsCategory.Hiring ||
                        article.category == NewsCategory.Layoffs ||
                        article.category == NewsCategory.RemoteWork ||
                        article.category == NewsCategory.LocalJobs
                    Text(
                        text = when {
                            isJobCard && article.category == NewsCategory.Layoffs -> "LAYOFFS"
                            isJobCard && article.category == NewsCategory.Hiring -> "HIRING"
                            isJobCard -> "JOB ALERT"
                            else -> article.category.displayName.uppercase()
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.ChipRadius))
                            .background(
                                if (isJobCard) accent.copy(alpha = 0.18f) else accent.copy(alpha = 0.12f),
                                RoundedCornerShape(Dimens.ChipRadius),
                            )
                            .then(
                                if (onTuneTopics != null) {
                                    Modifier.clickable(onClick = onTuneTopics)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = attribution,
                        style = attributionStyle,
                        // Light meta line like Inshorts time | author | source.
                        color = muted.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LumenHeroMedia(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    modifier: Modifier = Modifier,
    onHeroUnavailable: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier,
    ) {
        ArticleHeroMedia(
            article = article,
            imageModel = imageModel,
            apiBaseUrl = apiBaseUrl,
            isActive = isActive,
            videoAutoplayEnabled = videoAutoplayEnabled,
            modifier = Modifier.fillMaxSize(),
            onHeroUnavailable = onHeroUnavailable,
        )
    }
}

@Composable
private fun CategoryImagePlaceholder(
    categoryLabel: String,
    publisherLabel: String,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(feedCardSurfaceColor()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = publisherLabel,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = feedCardMutedColor(),
                    fontWeight = FontWeight.Bold,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = feedCardMutedColor().copy(alpha = 0.85f),
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

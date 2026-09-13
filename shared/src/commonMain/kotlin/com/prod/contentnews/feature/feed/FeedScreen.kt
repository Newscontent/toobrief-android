package com.prod.contentnews.feature.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.ui.theme.relativeLuminance
import com.prod.contentnews.util.buildCategoryImagePool
import com.prod.contentnews.util.FEED_SUMMARY_WORD_LIMIT
import com.prod.contentnews.util.feedAttributionLine
import com.prod.contentnews.util.feedBodyText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.LocalCategoryImagePool
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.rememberHeroImageWidthPx
import com.prod.contentnews.util.rememberVideoAutoplayEnabled
import com.prod.contentnews.util.sanitizeNewsText
import com.prod.contentnews.util.toFeedHeadlineDisplay
import kotlin.math.abs
import kotlinx.coroutines.launch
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
    val feedPages by viewModel.feedPages.collectAsState()
    val speakingArticleId by viewModel.speakingArticleId.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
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
    val ritualReadingActive by viewModel.ritualReadingActive.collectAsState()
    val authUser by viewModel.authUser.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val sharePromptArticleId by viewModel.sharePromptArticleId.collectAsState()
    val relatedArticles by viewModel.relatedArticles.collectAsState()
    val relatedForArticleId by viewModel.relatedForArticleId.collectAsState()
    val showRatePrompt by viewModel.showRatePrompt.collectAsState()
    val tunePromptArticle by viewModel.tunePromptArticle.collectAsState()
    val appStrings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    val videoAutoplayEnabled = rememberVideoAutoplayEnabled(preferences.videoWifiOnly)
    var showRegionSheet by remember { mutableStateOf(false) }
    var showRelatedDeck by remember { mutableStateOf(false) }
    val regionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
        // Notification deep-link: soft refresh without yanking to a new unread top.
        if (deferColdStartRefresh) {
            viewModel.refresh(
                scrollToTop = false,
                showUserRefreshIndicator = false,
                announceMessage = false,
            )
        } else {
            viewModel.refresh(scrollToTop = true, announceMessage = false)
        }
    }

    // After gate sign-in while already on Mind Fuel, enter streak posts once.
    LaunchedEffect(authUser?.uid) {
        if (selectedTopic == FeedHub.DailyRitual.displayName && authUser != null) {
            viewModel.onRitualAuthReady()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshIfStale()
        onPauseOrDispose { }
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
            isRefreshing = isRefreshing,
            onRefresh = {
                viewModel.refresh(scrollToTop = true, announceMessage = true)
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "TooBrief",
                        style = MaterialTheme.typography.titleLarge,
                        color = feedCardInk,
                    )
                    Text(
                        text = stripLabelLocalized(selectedTopic, preferences.language),
                        style = MaterialTheme.typography.labelMedium,
                        color = feedCardMutedColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 16.dp),
                        textAlign = TextAlign.End,
                    )
                }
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
                            detectCategorySwipe(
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
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when {
                                    loadError -> {
                                        loadErrorMessage
                                            ?: "Can't reach the news server. Check your connection and pull down to retry."
                                    }
                                    isVideosTopic(selectedTopic) -> {
                                        "No videos yet. Pull to refresh."
                                    }
                                    isJobsTopic(selectedTopic) -> {
                                        "No job alerts yet. Pull to refresh."
                                    }
                                    isExamTopic(selectedTopic) -> {
                                        "No exam briefs yet. Pull to refresh."
                                    }
                                    isHubFetching -> {
                                        "Loading…"
                                    }
                                    else -> {
                                        appStrings.emptyFeed
                                    }
                                },
                                style = MaterialTheme.typography.bodyLarge.copy(color = feedCardMutedColor()),
                                modifier = Modifier.padding(24.dp),
                                textAlign = TextAlign.Center,
                            )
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
                        // Trailing page: spinner while fetching, or soft end when hub is exhausted.
                        val extraPages = when {
                            isLoadingMore -> 1
                            hubExhausted && feedPages.isNotEmpty() -> 1
                            else -> 0
                        }
                        val pagerState = rememberPagerState(pageCount = { feedPages.size + extraPages })

                        LaunchedEffect(pagerState.settledPage, feedPages.size) {
                            val page = feedPages.getOrNull(pagerState.settledPage)
                            viewModel.onVisiblePageChanged(page, pagerState.settledPage)
                            viewModel.loadMoreIfNeeded(pagerState.settledPage, articles.size)
                            val story = (page as? FeedPage.Story)?.article
                            if (story != null) {
                                viewModel.loadRelatedArticles(story.id)
                            }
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
                        // When true, background Room sync may re-seek the current story.
                        // Disabled while an open/stale/pull refresh forces a fresh top.
                        var restoreReadingPosition by remember { mutableStateOf(true) }

                        // Soft end: hub inventory exhausted — no wrap / no duplicate loop.
                        LaunchedEffect(loopToStartSignal) {
                            // Deprecated — wrap-to-start disabled to avoid duplicate news.
                        }

                        LaunchedEffect(pagerState.settledPage, feedPages) {
                            if (!restoreReadingPosition) return@LaunchedEffect
                            feedPages.getOrNull(pagerState.settledPage)?.stableKey()?.let { key ->
                                readingPageKey = key
                            }
                        }

                        // Pull-to-refresh / open / topic change — jump to first unseen story.
                        // Key only on scrollToTopSignal: learnedArticleIdsToday updates every ~2s
                        // of dwell and must not auto-advance the pager while the user is reading.
                        LaunchedEffect(scrollToTopSignal) {
                            if (scrollToTopSignal > 0 && feedPages.isNotEmpty()) {
                                restoreReadingPosition = false
                                val learned = preferences.learnedArticleIdsToday
                                val targetIndex = feedPages.indexOfFirst { page ->
                                    when (page) {
                                        is FeedPage.Story -> page.article.id !in learned
                                        is FeedPage.Postcard -> true
                                    }
                                }.let { index -> if (index >= 0) index else 0 }
                                readingPageKey = feedPages[targetIndex].stableKey()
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
                            if (showingKey == targetKey) return@LaunchedEffect
                            val newIndex = feedPages.indexOfFirst { it.stableKey() == targetKey }
                            if (newIndex >= 0 && newIndex != pagerState.currentPage) {
                                pagerState.scrollToPage(newIndex)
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
                        ) {
                            val imageLoader = SingletonImageLoader.get(platformContext)
                            val prefetchStart = pagerState.settledPage + 1
                            val prefetchEnd = (pagerState.settledPage + 3).coerceAtMost(feedPages.lastIndex)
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
                                    }
                                    is FeedPage.Postcard -> {
                                        imageLoader.enqueue(
                                            ImageRequest.Builder(platformContext)
                                                .data(feedPage.postcard.imageUrl)
                                                .size(Size(heroWidthPx, (heroWidthPx * 16) / 9))
                                                .build(),
                                        )
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            CompositionLocalProvider(LocalCategoryImagePool provides categoryImagePool) {
                                VerticalPager(
                                    state = pagerState,
                                    beyondViewportPageCount = 1,
                                    pageSize = PageSize.Fill,
                                    pageSpacing = 8.dp,
                                    flingBehavior = PagerDefaults.flingBehavior(
                                        state = pagerState,
                                        pagerSnapDistance = PagerSnapDistance.atMost(1),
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
                                    when {
                                        page >= feedPages.size -> {
                                            Box(
                                                modifier = pageModifier,
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (isLoadingMore) {
                                                    CircularProgressIndicator()
                                                } else {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        modifier = Modifier.padding(24.dp),
                                                    ) {
                                                        Text(
                                                            text = "You're caught up",
                                                            style = MaterialTheme.typography.titleMedium.copy(
                                                                color = feedCardInkColor(),
                                                                fontWeight = FontWeight.SemiBold,
                                                            ),
                                                            textAlign = TextAlign.Center,
                                                        )
                                                        Spacer(modifier = Modifier.height(8.dp))
                                                        Text(
                                                            text = "Pull to refresh for newer stories",
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                color = feedCardMutedColor(),
                                                            ),
                                                            textAlign = TextAlign.Center,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        else -> {
                                            when (val feedPage = feedPages.getOrNull(page)) {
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
                                                        ?: articles.last()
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
                                                            isActive = pagerState.settledPage == page,
                                                            videoAutoplayEnabled = videoAutoplayEnabled,
                                                            onOpen = { onOpenArticle(article.id) },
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
                                                            onRelatedOpen = {
                                                                viewModel.loadRelatedArticles(article.id)
                                                                showRelatedDeck = true
                                                            },
                                                            isFollowingPublisher = article.publisher.id in preferences.favoritePublisherIds,
                                                            onFollowPublisherChange = { followed ->
                                                                viewModel.setPublisherFollowed(
                                                                    article.publisher.id,
                                                                    followed,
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
                                }
                            }
                            if (showRitualProgress) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Mind Fuel",
                                        modifier = Modifier
                                            .clickable(onClick = viewModel::exitRitualReading)
                                            .background(
                                                color = feedCardSurface.copy(alpha = 0.92f),
                                                shape = RoundedCornerShape(20.dp),
                                            )
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = feedAccent,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                    Text(
                                        text = ritualProgressLabel,
                                        modifier = Modifier
                                            .background(
                                                color = feedAccent,
                                                shape = RoundedCornerShape(20.dp),
                                            )
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = MaterialTheme.colorScheme.onPrimary,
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

        val selectedSignalLabels = remember(preferences.favoriteTopics) {
            InterestCard.selectedLabelsFromFavorites(preferences.favoriteTopics)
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
        awaitFirstDown(requireUnconsumed = false)
        var totalX = 0f
        var totalY = 0f
        var lockedHorizontal: Boolean? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull() ?: break
            val dx = change.position.x - change.previousPosition.x
            val dy = change.position.y - change.previousPosition.y
            totalX += dx
            totalY += dy
            when (lockedHorizontal) {
                null -> {
                    if (abs(totalX) > touchSlop || abs(totalY) > touchSlop) {
                        lockedHorizontal = abs(totalX) > abs(totalY)
                        if (lockedHorizontal == true) {
                            change.consume()
                        } else {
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
    val muted = feedCardMutedColor()
    val ink = feedCardInkColor()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(feedCanvasColor())
            .horizontalScroll(scrollState)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                Column(
                    modifier = Modifier
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .heightIn(min = Dimens.MinTouch)
                        .clickable { onTopicSelected(topic) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (isMindFuel) "Mind Fuel" else stripLabelLocalized(topic, language),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) ink else muted,
                            fontSize = if (expandedLayout) 14.sp else 13.sp,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .height(2.dp)
                            .width(if (selected) 22.dp else 0.dp)
                            .background(if (selected) accent else Color.Transparent, RoundedCornerShape(1.dp)),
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
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(Dimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (postcardRequest != null) {
                AsyncImage(
                    model = postcardRequest,
                    contentDescription = postcard.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                AsyncImage(
                    model = postcard.imageUrl,
                    contentDescription = postcard.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.78f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Text(
                    text = "TooBrief",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = postcard.title.ifBlank { "TooBrief" },
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = postcard.shareText.lineSequence().take(2).joinToString(" ").ifBlank {
                        "Short news that teaches you something — share with a friend."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.9f),
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onShare,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = feedAccentColor(),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(Dimens.CardRadius),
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
    topic == FeedHub.VIDEOS_LABEL || topic.equals("Videos", ignoreCase = true)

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
) {
    val accent = feedAccentColor()
    val muted = feedCardMutedColor()
    // Standard phone news scale: clear hierarchy, high-contrast body (not washed grey).
    val headlineSize = if (expandedLayout) 18.sp else 17.sp
    val headlineLineHeight = if (expandedLayout) 24.sp else 23.sp
    val bodySize = if (expandedLayout) 16.sp else 15.5.sp
    val bodyLineHeight = if (expandedLayout) 24.sp else 23.sp
    val metaSize = if (expandedLayout) 12.sp else 11.sp
    // Leave more vertical room for the brief; hero stays dominant but not half the card.
    val imageSectionWeight = if (expandedLayout) 0.34f else 0.32f
    val textSectionWeight = 1f - imageSectionWeight
    val headlineMaxLines = if (expandedLayout) 3 else 3
    // ~65 words ≈ 8–10 lines at body size; allow full brief without mid-sentence cut.
    val bodyMaxLines = if (expandedLayout) 12 else 11
    val bodyWordLimit = FEED_SUMMARY_WORD_LIMIT
    val latestOnOpen by rememberUpdatedState(onOpen)
    val pageAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
        label = "lumenPageSettle",
    )

    Card(
        onClick = onOpen,
        modifier = modifier
            .fillMaxSize()
            .alpha(pageAlpha),
        shape = RoundedCornerShape(Dimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val textMeasurer = rememberTextMeasurer()
            val headline = article.headline.toFeedHeadlineDisplay()
            val brief = article.feedBodyText(wordLimit = FEED_SUMMARY_WORD_LIMIT)
            val attribution = article.feedAttributionLine()
            val headlineStyle = MaterialTheme.typography.titleLarge.copy(
                fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = MaterialTheme.typography.titleLarge.fontSize * if (expandedLayout) 1.18f else 0.91f,
                lineHeight = MaterialTheme.typography.titleLarge.lineHeight * if (expandedLayout) 1.21f else 0.96f,
                letterSpacing = 0.sp,
            )

            // TooBrief chrome: source + Follow on the left; listen / save / share on the right.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 0.dp),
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
                IconButton(
                    onClick = { onSavedChange(!article.isSaved) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (article.isSaved) "Saved" else "Save",
                        tint = feedCardInk,
                        modifier = Modifier.size(22.dp),
                    )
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

            Column(
                modifier = Modifier
                    .weight(textSectionWeight)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(top = 2.dp, bottom = 10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    Text(
                        text = article.headline.toFeedHeadlineDisplay(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = headlineSize,
                            lineHeight = headlineLineHeight,
                            color = feedCardInk,
                            letterSpacing = (-0.15).sp,
                        ),
                        maxLines = headlineMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = article.feedBodyText(wordLimit = bodyWordLimit),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            color = feedCardInk,
                            letterSpacing = 0.1.sp,
                        ),
                        maxLines = bodyMaxLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isLearned) {
                        Icon(Icons.Outlined.Check, contentDescription = "Read", tint = muted, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onToggleSpeak, modifier = Modifier.size(Dimens.MinTouch)) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Filled.VolumeUp else Icons.Outlined.VolumeUp,
                            contentDescription = if (isSpeaking) stopListeningLabel else listenLabel,
                            tint = if (isSpeaking) accent else muted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(onClick = { onSavedChange(!article.isSaved) }, modifier = Modifier.size(Dimens.MinTouch)) {
                        Icon(
                            imageVector = if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (article.isSaved) "Remove bookmark" else "Save article",
                            tint = if (article.isSaved) accent else muted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(Dimens.MinTouch)) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share article", tint = muted, modifier = Modifier.size(22.dp))
                    }
                }
                key(article.id) {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth()
                            .padding(horizontal = Dimens.CardPadding)
                            .padding(bottom = 12.dp),
                    ) {
                        Text(
                            text = headline,
                            style = headlineStyle,
                            color = feedCardInk,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = brief,
                            style = briefStyle,
                            color = muted,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = attribution,
                            style = attributionStyle,
                            color = muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (onRelatedOpen != null && (relatedPreview != null || relatedThumbUrls.isNotEmpty())) {
                    RelatedBriefsStrip(
                        preview = relatedPreview,
                        thumbUrls = relatedThumbUrls,
                        onOpen = onRelatedOpen,
                        ink = feedCardInk,
                        accent = accent,
                        surface = muted.copy(alpha = 0.12f),
                        title = relatedBriefsLabel,
                        fallbackSubtitle = relatedBriefsSubtitle,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isJobCard) accent.copy(alpha = 0.18f) else accent.copy(alpha = 0.12f),
                                RoundedCornerShape(8.dp),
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
                        text = article.feedAttributionLine(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = muted,
                            fontSize = metaSize,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.1.sp,
                        ),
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
    val heroFade by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 300f),
        label = "lumenHeroFade",
    )
    Box(
        modifier = modifier
            .alpha(heroFade),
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
        TooBriefWatermark(
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        )
    }
}

@Composable
private fun TooBriefWatermark(modifier: Modifier = Modifier) {
    Text(
        text = "TooBrief",
        modifier = modifier.clearAndSetSemantics { },
        color = Color.White.copy(alpha = 0.65f),
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
            shadow = androidx.compose.ui.graphics.Shadow(
                color = Color.Black.copy(alpha = 0.45f),
                offset = androidx.compose.ui.geometry.Offset(0f, 1f),
                blurRadius = 3f,
            ),
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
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

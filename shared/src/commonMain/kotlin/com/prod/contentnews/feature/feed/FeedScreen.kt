package com.prod.contentnews.feature.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.prod.contentnews.util.feedAttributionLine
import com.prod.contentnews.util.feedBodyText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.LocalCategoryImagePool
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.rememberHeroImageWidthPx
import com.prod.contentnews.util.rememberVideoAutoplayEnabled
import com.prod.contentnews.util.sanitizeNewsText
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
    val scrollToTopSignal by viewModel.scrollToTopSignal.collectAsState()
    val loadError by viewModel.loadError.collectAsState()
    val loadErrorMessage by viewModel.loadErrorMessage.collectAsState()
    val selectedTopic by viewModel.selectedTopic.collectAsState()
    val ritualReadingActive by viewModel.ritualReadingActive.collectAsState()
    val authUser by viewModel.authUser.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val sharePromptArticleId by viewModel.sharePromptArticleId.collectAsState()
    val appStrings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    val videoAutoplayEnabled = rememberVideoAutoplayEnabled(preferences.videoWifiOnly)
    var showAllFeedTopics by remember { mutableStateOf(false) }
    var showRegionSheet by remember { mutableStateOf(false) }
    val regionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(openMindFuel) {
        if (openMindFuel) {
            viewModel.selectTopic(FeedHub.DailyRitual.displayName)
            onOpenMindFuelConsumed()
        }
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
    val feedTopics = remember(preferences.favoriteTopics, showAllFeedTopics, preferences.language) {
        buildFeedTopicLabels(
            preferences.favoriteTopics,
            showAllFeedTopics,
            preferences.language,
            preferences.region,
        )
    }
    val navigableTopics = remember(feedTopics) {
        feedTopics.filter { it != "More" }
    }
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
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                viewModel.refresh(scrollToTop = true, announceMessage = false)
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                FeedTopicStrip(
                    topics = feedTopics,
                    selectedTopic = selectedTopic,
                    regionLabel = preferences.region.localizedName(preferences.language),
                    onRegionClick = { showRegionSheet = true },
                    onTopicSelected = { topic ->
                        if (topic == "More") {
                            showAllFeedTopics = true
                        } else {
                            viewModel.selectTopic(topic)
                        }
                    },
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
                                    append("Join me on EyeNewz Mind Fuel — 10 crisp briefs a day.\n")
                                    append("Finish Day 1 with me and we both level up.\n")
                                    val ref = authUser?.uid?.trim().orEmpty()
                                    append("https://eyenewz.com/?utm_source=eyenewz_app&utm_medium=share&utm_campaign=invite")
                                    if (ref.isNotEmpty()) append("&ref=$ref")
                                }
                                com.prod.contentnews.platform.shareText(
                                    title = "Invite to EyeNewz",
                                    text = invite,
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    isLoading && articles.isEmpty() && isForYouHomeTopic(selectedTopic) -> {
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
                                    !isForYouHomeTopic(selectedTopic) -> {
                                        appStrings.emptyFeed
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
                        val extraPages = if (viewModel.hasMoreFeed || isLoadingMore) 1 else 1
                        val pagerState = rememberPagerState(pageCount = { feedPages.size + extraPages })
                        val lastPage = feedPages.size

                        LaunchedEffect(pagerState.settledPage, feedPages.size) {
                            val page = feedPages.getOrNull(pagerState.settledPage)
                            viewModel.onVisiblePageChanged(page, pagerState.settledPage)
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
                        // When true, background Room sync may re-seek the current story.
                        // Disabled while an open/stale/pull refresh forces a fresh top.
                        var restoreReadingPosition by remember { mutableStateOf(true) }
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
                            if (pagerState.currentPage > lastPage) {
                                pagerState.scrollToPage(lastPage.coerceAtLeast(0))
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
                                    flingBehavior = PagerDefaults.flingBehavior(
                                        state = pagerState,
                                        pagerSnapDistance = PagerSnapDistance.atMost(1),
                                        snapAnimationSpec = FeedSwipeSnapSpec,
                                        snapPositionalThreshold = FeedSwipeSnapPositionalThreshold,
                                    ),
                                    key = { page ->
                                        feedPages.getOrNull(page)?.stableKey() ?: "tail-$page"
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    val pageModifier = Modifier
                                        .fillMaxSize()
                                        .background(feedCanvas)
                                        .feedSwipeTransform(pagerState, page)
                                    when {
                                        page == lastPage -> {
                                            if (isLoadingMore) {
                                                Box(
                                                    modifier = pageModifier,
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    CircularProgressIndicator()
                                                }
                                            } else if (viewModel.hasMoreFeed) {
                                                Box(
                                                    modifier = pageModifier,
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(
                                                            text = "More stories available",
                                                            color = feedCardInk,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                        Spacer(modifier = Modifier.height(12.dp))
                                                        TextButton(
                                                            onClick = {
                                                                viewModel.loadMoreIfNeeded(
                                                                    currentIndex = lastPage,
                                                                    storyCount = feedPages.size,
                                                                )
                                                            },
                                                        ) {
                                                            Text("Load more")
                                                        }
                                                    }
                                                }
                                            } else {
                                                AllCaughtUpCard(
                                                    onRefresh = { viewModel.refresh(scrollToTop = true) },
                                                    modifier = pageModifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                        else -> {
                                            when (val feedPage = feedPages.getOrNull(page)) {
                                                is FeedPage.Postcard -> {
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
                                                                    append("\n\n— EyeNewz · ClearTake")
                                                                },
                                                            )
                                                        },
                                                        feedCardSurface = feedCardSurface,
                                                        modifier = pageModifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                                    )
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
                                                            isSpeaking = speakingArticleId == article.id,
                                                            listenLabel = appStrings.listen,
                                                            stopListeningLabel = appStrings.stopListening,
                                                            onOpen = { onOpenArticle(article.id) },
                                                            onSavedChange = { saved ->
                                                                viewModel.setSaved(article.id, saved)
                                                            },
                                                            onToggleSpeak = { viewModel.toggleSpeak(article) },
                                                            onShare = openShare,
                                                            feedCardInk = feedCardInk,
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
                                            color = Color.White,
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
    }
}

/**
 * Horizontal hub switch that yields to vertical scrolling when the drag is mostly vertical.
 * Used above ritual screens and VerticalPager so Mind Fuel category swipe works everywhere.
 */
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
    regionLabel: String,
    onRegionClick: () -> Unit,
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
        Row(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .clip(RoundedCornerShape(999.dp))
                .border(1.dp, muted.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                .clickable(onClick = onRegionClick)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Public,
                contentDescription = null,
                tint = muted,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = regionLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = ink,
                    fontWeight = FontWeight.Medium,
                    fontSize = if (expandedLayout) 13.sp else 12.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Choose region",
                tint = muted,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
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
                        .heightIn(min = 32.dp)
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
                            fontSize = if (expandedLayout) {
                                if (selected) 14.sp else 13.sp
                            } else {
                                if (selected) 12.sp else 11.sp
                            },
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
private fun AllCaughtUpCard(
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val feedCardSurface = feedCardSurfaceColor()
    val feedCardInk = feedCardInkColor()
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "You're all caught up",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = feedCardInk,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "You have read all the latest updates. Pull down or tap below when you want fresh stories.",
                style = MaterialTheme.typography.bodyLarge.copy(color = feedCardMutedColor()),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(onClick = onRefresh) {
                Text("Refresh feed")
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
                    text = "EyeNewz",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = postcard.title.ifBlank { "EyeNewz" },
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
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = postcard.ctaLabel.ifBlank { "Share on WhatsApp" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        ),
                    )
                }
            }
        }
    }
}

private fun isVideosTopic(topic: String): Boolean =
    topic == FeedHub.VIDEOS_LABEL || topic.equals("Videos", ignoreCase = true)

/**
 * Instagram-style video post: edge-to-edge media, header + actions + caption.
 * No elevated card chrome.
 */
@Composable
private fun VideoFeedPost(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    onOpen: () -> Unit,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    feedCardInk: Color = feedCardInkColor(),
    isSpeaking: Boolean = false,
    listenLabel: String = "Listen",
    stopListeningLabel: String = "Stop listening",
    onToggleSpeak: () -> Unit = {},
) {
    val accent = feedAccentColor()
    val muted = feedCardMutedColor()
    val canvas = feedCanvasColor()
    val latestOnOpen by rememberUpdatedState(onOpen)
    val pageAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
        label = "videoPostSettle",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .alpha(pageAlpha)
            .background(canvas)
            .pointerInput(article.id) {
                detectTapGestures(
                    onTap = { latestOnOpen() },
                    onDoubleTap = { latestOnOpen() },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black),
        ) {
            ArticleHeroMedia(
                article = article,
                imageModel = imageModel,
                apiBaseUrl = apiBaseUrl,
                isActive = isActive,
                videoAutoplayEnabled = videoAutoplayEnabled,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onToggleSpeak, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Filled.VolumeUp else Icons.Outlined.VolumeUp,
                    contentDescription = if (isSpeaking) stopListeningLabel else listenLabel,
                    tint = if (isSpeaking) accent else feedCardInk,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = { onSavedChange(!article.isSaved) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (article.isSaved) "Saved" else "Save",
                    tint = feedCardInk,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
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
                .fillMaxWidth()
                .weight(0.38f)
                .padding(horizontal = 14.dp)
                .padding(top = 2.dp, bottom = 10.dp),
        ) {
            val captionScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(captionScroll),
            ) {
                Text(
                    text = article.headline.sanitizeNewsText(),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = feedCardInk,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 20.sp,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val caption = article.feedBodyText().takeIf {
                    it.isNotBlank() && !it.equals("Brief updating…", ignoreCase = true)
                }
                if (!caption.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = feedCardInk.copy(alpha = 0.92f),
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = article.feedAttributionLine(),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = muted.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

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
) {
    val accent = feedAccentColor()
    val muted = feedCardMutedColor()
    // Bold headline, readable brief body, faint meta.
    val headlineSize = if (expandedLayout) 20.sp else 18.sp
    val headlineLineHeight = if (expandedLayout) 26.sp else 24.sp
    val bodySize = if (expandedLayout) 17.sp else 16.sp
    val bodyLineHeight = if (expandedLayout) 24.sp else 22.sp
    val metaSize = if (expandedLayout) 12.sp else 11.sp
    val imageSectionWeight = if (expandedLayout) 0.52f else 0.50f
    val textSectionWeight = 1f - imageSectionWeight
    val bodyScrollState = rememberScrollState()
    val latestOnOpen by rememberUpdatedState(onOpen)
    val pageAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
        label = "lumenPageSettle",
    )

    Card(
        modifier = modifier
            .fillMaxSize()
            .alpha(pageAlpha)
            .pointerInput(article.id) {
                detectTapGestures(
                    onTap = { latestOnOpen() },
                    onDoubleTap = { latestOnOpen() },
                )
            },
        shape = RoundedCornerShape(0.dp),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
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
                    .weight(imageSectionWeight)
                    .clip(RoundedCornerShape(0.dp)),
            )

            // Actions only — no brand/domain under the hero.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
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
                        .fillMaxWidth()
                        .verticalScroll(bodyScrollState),
                ) {
                    Text(
                        text = article.headline.sanitizeNewsText(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = headlineSize,
                            lineHeight = headlineLineHeight,
                            color = feedCardInk,
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = article.feedBodyText(),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            color = feedCardInk.copy(alpha = 0.92f),
                        ),
                    )
                    if (isLearned) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Share this brief →",
                            modifier = Modifier.clickable(onClick = onShare),
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = accent,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = article.feedAttributionLine(),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = muted.copy(alpha = 0.88f),
                        fontSize = metaSize,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
            .background(Color(0xFFE8EDF2)),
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

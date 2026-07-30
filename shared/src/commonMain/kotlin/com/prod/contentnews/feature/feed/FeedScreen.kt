package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
import com.prod.contentnews.core.model.SharePostcard
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.stableKey
import com.prod.contentnews.feature.ritual.RitualDashboardScreen
import com.prod.contentnews.feature.ritual.RitualGateScreen
import com.prod.contentnews.feature.ritual.RitualOnboardingScreen
import com.prod.contentnews.feature.ritual.ritualLast7DaySnapshot
import com.prod.contentnews.feature.ritual.ritualTodayIso
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.ui.components.FeedCardSkeleton
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.FeedAccent
import com.prod.contentnews.ui.theme.FeedTapBar
import com.prod.contentnews.ui.theme.FeedTapBarDark
import com.prod.contentnews.ui.theme.FeedTopicMuted
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.ui.theme.relativeLuminance
import com.prod.contentnews.util.absolutePublishedDate
import com.prod.contentnews.util.buildCategoryImagePool
import com.prod.contentnews.util.feedBodyText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.LocalCategoryImagePool
import com.prod.contentnews.util.rememberHeroImageWidthPx
import com.prod.contentnews.util.rememberVideoAutoplayEnabled
import com.prod.contentnews.util.relativePublishedTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false,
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
    val refreshMessage by viewModel.refreshMessage.collectAsState()
    val selectedTopic by viewModel.selectedTopic.collectAsState()
    val ritualReadingActive by viewModel.ritualReadingActive.collectAsState()
    val authUser by viewModel.authUser.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val appStrings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    val videoAutoplayEnabled = rememberVideoAutoplayEnabled(preferences.videoWifiOnly)
    var showAllFeedTopics by remember { mutableStateOf(false) }
    val feedTopics = remember(preferences.favoriteTopics, showAllFeedTopics) {
        buildFeedTopicLabels(preferences.favoriteTopics, showAllFeedTopics)
    }
    val navigableTopics = remember(feedTopics) {
        feedTopics.filter { it != "More" }
    }
    val topicScrollState = rememberScrollState()
    val density = LocalDensity.current
    val categorySwipeThresholdPx = with(density) { 72.dp.toPx() }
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
    val feedTapBar = if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) FeedTapBarDark else FeedTapBar

    LaunchedEffect(Unit) {
        // Cold start: replace local cache with the latest image posts.
        viewModel.refresh(scrollToTop = true)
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

    LaunchedEffect(refreshMessage) {
        if (refreshMessage != null) {
            delay(3_500)
            viewModel.clearRefreshMessage()
        }
    }

    // Topic strip uses BringIntoViewRequester so the full selected label stays on-screen.

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(feedCanvas),
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refresh(scrollToTop = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                refreshMessage?.let { message ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = feedTapBar,
                    ) {
                        Text(
                            text = message,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }

                FeedTopicStrip(
                    topics = feedTopics,
                    selectedTopic = selectedTopic,
                    onTopicSelected = { topic ->
                        if (topic == "More") {
                            showAllFeedTopics = true
                        } else {
                            viewModel.selectTopic(topic)
                        }
                    },
                    scrollState = topicScrollState,
                    expandedLayout = expandedLayout,
                )

                if (selectedTopic != FeedHub.DailyRitual.displayName) {
                    LearnedStreakBar(
                        streakDays = preferences.learnedStreakDays,
                        learnedToday = preferences.learnedCountToday,
                        feedCanvas = feedCanvas,
                        feedCardInk = feedCardInk,
                    )
                }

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
                                    selectedTopic != FeedHub.ALL_LABEL && selectedTopic != "My Feed" -> {
                                        "No stories in $selectedTopic right now. Try another hub or pull down to refresh."
                                    }
                                    else -> {
                                        "No stories match your controls. Pull down to refresh."
                                    }
                                },
                                style = MaterialTheme.typography.bodyLarge.copy(color = FeedTopicMuted),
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
                            viewModel.onVisiblePageChanged(page)
                            viewModel.loadMoreIfNeeded(pagerState.settledPage, articles.size)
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
                            if (feedPages.isEmpty()) return@LaunchedEffect
                            if (pagerState.currentPage > lastPage) {
                                pagerState.scrollToPage(lastPage.coerceAtLeast(0))
                                return@LaunchedEffect
                            }
                            val targetKey = readingPageKey
                                ?: feedPages.getOrNull(pagerState.currentPage)?.stableKey()
                                ?: return@LaunchedEffect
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
                                    beyondViewportPageCount = 2,
                                    key = { page ->
                                        feedPages.getOrNull(page)?.stableKey() ?: "tail-$page"
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(navigableTopics, selectedTopic, categorySwipeThresholdPx) {
                                            var totalDrag = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = { totalDrag = 0f },
                                                onDragEnd = {
                                                    when {
                                                        totalDrag <= -categorySwipeThresholdPx ->
                                                            onCategorySwipe(+1)
                                                        totalDrag >= categorySwipeThresholdPx ->
                                                            onCategorySwipe(-1)
                                                    }
                                                    totalDrag = 0f
                                                },
                                                onDragCancel = { totalDrag = 0f },
                                                onHorizontalDrag = { _, dragAmount ->
                                                    totalDrag += dragAmount
                                                },
                                            )
                                        },
                                ) { page ->
                                    when {
                                        page == lastPage -> {
                                            if (isLoadingMore) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    CircularProgressIndicator()
                                                }
                                            } else if (viewModel.hasMoreFeed) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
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
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 6.dp, vertical = 6.dp),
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
                                                                    append("\n\n— EyeNewz · Mind Fuel for India")
                                                                },
                                                            )
                                                        },
                                                        feedCardSurface = feedCardSurface,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                                    )
                                                }
                                                is FeedPage.Story, null -> {
                                                    val article = (feedPage as? FeedPage.Story)?.article
                                                        ?: articles.last()
                                                    InshortsArticleCard(
                                                        article = article,
                                                        imageModel = article.heroImageModel(dependencies.apiBaseUrl),
                                                        apiBaseUrl = dependencies.apiBaseUrl,
                                                        isActive = pagerState.settledPage == page,
                                                        videoAutoplayEnabled = videoAutoplayEnabled,
                                                        isLearned = article.id in preferences.learnedArticleIdsToday,
                                                        isSpeaking = speakingArticleId == article.id,
                                                        listenLabel = appStrings.listen,
                                                        stopListeningLabel = appStrings.stopListening,
                                                        onOpen = { onOpenArticle(article.id) },
                                                        onSavedChange = { saved -> viewModel.setSaved(article.id, saved) },
                                                        onToggleSpeak = { viewModel.toggleSpeak(article) },
                                                        onShare = {
                                                            viewModel.recordShare(article.id)
                                                            shareScope.launch {
                                                                com.prod.contentnews.platform.shareArticleToWhatsApp(
                                                                    article = article,
                                                                    apiBaseUrl = dependencies.apiBaseUrl,
                                                                )
                                                            }
                                                        },
                                                        onHeroUnavailable = {
                                                            viewModel.hideArticleWithoutHero(article.id)
                                                        },
                                                        expandedLayout = expandedLayout,
                                                        feedCardSurface = feedCardSurface,
                                                        feedCardInk = feedCardInk,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                                    )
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
                                            color = FeedAccent,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                    Text(
                                        text = ritualProgressLabel,
                                        modifier = Modifier
                                            .background(
                                                color = FeedAccent,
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
}


@Composable
private fun FeedTopicStrip(
    topics: List<String>,
    selectedTopic: String,
    onTopicSelected: (String) -> Unit,
    scrollState: androidx.compose.foundation.ScrollState,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .horizontalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        topics.forEach { topic ->
            key(topic) {
                val selected = topic == selectedTopic
                val bringIntoViewRequester = remember { BringIntoViewRequester() }
                LaunchedEffect(selectedTopic) {
                    if (topic == selectedTopic) {
                        // Keep the full hub label visible (fixes cut-off like "to Use AI").
                        bringIntoViewRequester.bringIntoView()
                    }
                }
                Text(
                    text = topic,
                    modifier = Modifier
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .clickable { onTopicSelected(topic) },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) FeedAccent else Color(0xFFD1D5DB),
                        fontSize = if (expandedLayout) {
                            if (selected) 20.sp else 18.sp
                        } else {
                            if (selected) 15.sp else 14.sp
                        },
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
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
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(Dimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = postcard.imageUrl,
                contentDescription = postcard.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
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
                    text = postcard.title.ifBlank { "Mind Fuel for India" },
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
                        containerColor = FeedAccent,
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

@Composable
private fun LearnedStreakBar(
    streakDays: Int,
    learnedToday: Int,
    feedCanvas: Color,
    feedCardInk: Color,
    modifier: Modifier = Modifier,
) {
    if (streakDays <= 0 && learnedToday <= 0) return
    val label = buildString {
        if (streakDays > 0) {
            append(if (streakDays == 1) "1-day streak" else "$streakDays-day streak")
        }
        if (learnedToday > 0) {
            if (isNotEmpty()) append(" · ")
            append("$learnedToday/$DAILY_RITUAL_GOAL learned today")
        }
    }
    Text(
        text = label,
        modifier = modifier
            .fillMaxWidth()
            .background(feedCanvas)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium.copy(
            color = feedCardInk.copy(alpha = 0.7f),
            fontWeight = FontWeight.Medium,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun InshortsArticleCard(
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
    val headlineSize = if (expandedLayout) 30.sp else 20.sp
    val headlineLineHeight = if (expandedLayout) 38.sp else 26.sp
    val bodySize = if (expandedLayout) 23.sp else 16.sp
    val bodyLineHeight = if (expandedLayout) 35.sp else 25.sp
    val metaSize = if (expandedLayout) 16.sp else 12.sp
    val imageSectionWeight = 0.92f
    val textSectionWeight = if (expandedLayout) 0.95f else 0.88f
    val latestOnOpen by rememberUpdatedState(onOpen)

    Card(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(article.id) {
                detectTapGestures(
                    onTap = { latestOnOpen() },
                    onDoubleTap = { latestOnOpen() },
                )
            },
        shape = RoundedCornerShape(Dimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = feedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArticleHeroImage(
                article = article,
                imageModel = imageModel,
                apiBaseUrl = apiBaseUrl,
                isActive = isActive,
                videoAutoplayEnabled = videoAutoplayEnabled,
                headline = article.headline,
                categoryLabel = article.category.displayName,
                publisherLabel = article.publisher.name,
                isSaved = article.isSaved,
                isSpeaking = isSpeaking,
                listenLabel = listenLabel,
                stopListeningLabel = stopListeningLabel,
                onToggleSpeak = onToggleSpeak,
                onSavedChange = onSavedChange,
                onShare = onShare,
                feedCardSurface = feedCardSurface,
                feedCardInk = feedCardInk,
                imageContentScale = ContentScale.Crop,
                onHeroUnavailable = onHeroUnavailable,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(imageSectionWeight),
            )
            Column(
                modifier = Modifier
                    .weight(textSectionWeight)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    text = article.headline,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = headlineSize,
                        lineHeight = headlineLineHeight,
                        color = feedCardInk,
                    ),
                    maxLines = if (expandedLayout) 4 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(if (expandedLayout) 10.dp else 8.dp))
                Text(
                    text = article.feedBodyText(),
                    modifier = Modifier.weight(1f, fill = true),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = bodySize,
                        lineHeight = bodyLineHeight,
                        color = feedCardMutedColor(),
                    ),
                    maxLines = 22,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (isLearned) {
                    Text(
                        text = "Share this brief →",
                        modifier = Modifier.clickable(onClick = onShare),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = FeedAccent,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = buildString {
                        append(article.relativePublishedTime())
                        append(" · ")
                        append(article.absolutePublishedDate())
                        append(" · ")
                        append(article.publisher.name)
                        if (isLearned) append(" · Learned")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = feedCardMutedColor(),
                        fontSize = metaSize,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArticleHeroImage(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    headline: String,
    categoryLabel: String,
    publisherLabel: String,
    isSaved: Boolean,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    feedCardSurface: Color,
    feedCardInk: Color,
    imageContentScale: ContentScale,
    modifier: Modifier = Modifier,
    onHeroUnavailable: (() -> Unit)? = null,
    isSpeaking: Boolean = false,
    listenLabel: String = "Listen",
    stopListeningLabel: String = "Stop listening",
    onToggleSpeak: () -> Unit = {},
) {
    Box(modifier = modifier.clip(RoundedCornerShape(topStart = Dimens.CardRadius, topEnd = Dimens.CardRadius))) {
        ArticleHeroMedia(
            article = article,
            imageModel = imageModel,
            apiBaseUrl = apiBaseUrl,
            isActive = isActive,
            videoAutoplayEnabled = videoAutoplayEnabled,
            modifier = Modifier.fillMaxSize(),
            onHeroUnavailable = onHeroUnavailable,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(56.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, feedCardSurface.copy(alpha = 0.92f)),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(feedCardSurface)
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (article.mediaType == "video") "Video" else "News",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = feedCardInk,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleSpeak,
                    modifier = Modifier.size(Dimens.IconButton),
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Filled.VolumeUp else Icons.Outlined.VolumeUp,
                        contentDescription = if (isSpeaking) stopListeningLabel else listenLabel,
                        tint = if (isSpeaking) FeedAccent else feedCardInk,
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(
                    onClick = { onSavedChange(!isSaved) },
                    modifier = Modifier.size(Dimens.IconButton),
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Saved" else "Save",
                        tint = feedCardInk,
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(Dimens.IconButton),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share",
                        tint = feedCardInk,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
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

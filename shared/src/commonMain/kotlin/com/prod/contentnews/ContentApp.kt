package com.prod.contentnews

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.localization.AppStrings
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.article.ArticleRoute
import com.prod.contentnews.feature.feed.FeedRoute
import com.prod.contentnews.feature.onboarding.OnboardingRoute
import com.prod.contentnews.feature.search.SearchRoute
import com.prod.contentnews.feature.settings.SettingsRoute
import com.prod.contentnews.ui.components.StartupLoadingScreen
import com.prod.contentnews.ui.theme.ContentTheme
import com.prod.contentnews.ui.theme.accentSoftColor
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.rememberContentLayout
import com.prod.contentnews.platform.rememberCoarseLocationRequester
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun App(
    dependencies: AppDependencies,
    modifier: Modifier = Modifier,
    deepLinkArticleId: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    openMindFuel: Boolean = false,
    onOpenMindFuelConsumed: () -> Unit = {},
) {
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (preferences.themeMode) {
        AppThemeMode.System -> systemDark
        AppThemeMode.Light -> false
        AppThemeMode.Dark -> true
    }

    ContentTheme(
        darkTheme = darkTheme,
        textScale = preferences.textSize.scale,
        useLatinFonts = preferences.language.usesLatinTypography,
    ) {
        var prefsReady by remember { mutableStateOf(false) }
        var splashDone by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            runCatching { dependencies.preferencesRepository.preferences.first() }
            prefsReady = true
        }

        if (!prefsReady || !splashDone) {
            StartupLoadingScreen(
                onFinished = { splashDone = true },
                modifier = modifier.fillMaxSize(),
            )
        } else {
            ContentApp(
                dependencies = dependencies,
                appStrings = LocalizedStrings.forLanguage(preferences.language),
                initialPreferences = preferences,
                modifier = modifier.fillMaxSize(),
                deepLinkArticleId = deepLinkArticleId,
                onDeepLinkConsumed = onDeepLinkConsumed,
                openMindFuel = openMindFuel,
                onOpenMindFuelConsumed = onOpenMindFuelConsumed,
            )
        }
    }
}

@Composable
fun ContentApp(
    dependencies: AppDependencies,
    appStrings: AppStrings,
    initialPreferences: UserNewsPreferences,
    modifier: Modifier = Modifier,
    deepLinkArticleId: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    openMindFuel: Boolean = false,
    onOpenMindFuelConsumed: () -> Unit = {},
) {
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(initialPreferences)
    val locationScope = rememberCoroutineScope()
    val requestStartupLocation = rememberCoarseLocationRequester { city, state ->
        if (!city.isNullOrBlank() || !state.isNullOrBlank()) {
            locationScope.launch {
                city?.trim()?.takeIf { it.isNotEmpty() }?.let { dependencies.preferencesRepository.setCity(it) }
                state?.trim()?.takeIf { it.isNotEmpty() }?.let { dependencies.preferencesRepository.setState(it) }
            }
        }
    }
    var overlayArticleId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preferences.hasCompletedOnboarding) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val monthMs = 30L * 24 * 60 * 60 * 1000
        if (preferences.hasCompletedOnboarding &&
            preferences.city.isNullOrBlank() &&
            preferences.state.isNullOrBlank() &&
            !preferences.locationPromptDismissed &&
            (preferences.locationPromptLastShownEpochMs == 0L ||
                now - preferences.locationPromptLastShownEpochMs >= monthMs)
        ) {
            dependencies.preferencesRepository.setLocationPromptLastShown(now)
            requestStartupLocation()
        }
    }

    LaunchedEffect(Unit) {
        dependencies.newsAnalytics.recordSessionStart()
    }

    LaunchedEffect(deepLinkArticleId) {
        if (!deepLinkArticleId.isNullOrBlank()) {
            overlayArticleId = deepLinkArticleId
            dependencies.newsAnalytics.recordNotifOpen(
                articleId = deepLinkArticleId,
                metadata = mapOf("source" to "deep_link"),
            )
        }
    }

    // Onboarding: single safe-drawing pad (avoid double letterboxing with Scaffold).
    if (!preferences.hasCompletedOnboarding) {
        OnboardingRoute(
            dependencies = dependencies,
            onComplete = { },
            modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        )
        return
    }

    var selectedTab by remember { mutableStateOf(TopLevelRoute.Feed) }
    // Notification deep links should land on Feed under the article overlay.
    LaunchedEffect(deepLinkArticleId, preferences.hasCompletedOnboarding) {
        if (!deepLinkArticleId.isNullOrBlank() && preferences.hasCompletedOnboarding) {
            selectedTab = TopLevelRoute.Feed
            overlayArticleId = deepLinkArticleId
        }
    }
    val feedCanvas = feedCanvasColor()
    val openOverlay = overlayArticleId
    var requestMindFuel by remember { mutableStateOf(false) }

    LaunchedEffect(openMindFuel) {
        if (openMindFuel) {
            selectedTab = TopLevelRoute.Feed
            requestMindFuel = true
            onOpenMindFuelConsumed()
        }
    }

    PlatformBackHandler(enabled = openOverlay != null || selectedTab != TopLevelRoute.Feed) {
        if (openOverlay != null) {
            overlayArticleId = null
            onDeepLinkConsumed()
        } else {
            selectedTab = TopLevelRoute.Feed
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layout = rememberContentLayout(maxWidth)
            if (layout.useNavigationRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    AppNavigationRail(
                        selectedTab = selectedTab,
                        onSelectedTab = { selectedTab = it },
                        appStrings = appStrings,
                    )
                    RouteHost(
                        dependencies = dependencies,
                        selectedTab = selectedTab,
                        onOpenArticle = { articleId ->
                            if (articleId.isNotBlank()) {
                                overlayArticleId = articleId
                            }
                        },
                        onRequestMindFuel = {
                            selectedTab = TopLevelRoute.Feed
                            requestMindFuel = true
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f)
                            .padding(horizontal = layout.horizontalPadding),
                        expandedLayout = layout.expandedLayout,
                        deferFeedColdStart = openOverlay != null || !deepLinkArticleId.isNullOrBlank(),
                        openMindFuel = requestMindFuel,
                        onOpenMindFuelConsumed = { requestMindFuel = false },
                    )
                }
            } else {
                val onFeed = selectedTab == TopLevelRoute.Feed
                val navContainer = if (onFeed) feedCanvas else MaterialTheme.colorScheme.surface
                val navMuted = MaterialTheme.colorScheme.onSurfaceVariant
                val navAccent = feedAccentColor()
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = if (onFeed) {
                        feedCanvas
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        Surface(color = navContainer, tonalElevation = 0.dp) {
                            Column {
                                HorizontalDivider(color = navMuted.copy(alpha = 0.12f))
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                        .selectableGroup(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TopLevelRoute.entries.forEach { route ->
                                        val selected = selectedTab == route
                                        val color = if (selected) navAccent else navMuted
                                        Column(
                                            modifier = Modifier.weight(1f)
                                                .selectable(selected = selected, role = Role.Tab) { selectedTab = route }
                                                .heightIn(min = 48.dp)
                                                .padding(vertical = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier.background(
                                                    if (selected) accentSoftColor() else androidx.compose.ui.graphics.Color.Transparent,
                                                    RoundedCornerShape(16.dp),
                                                ).padding(horizontal = 18.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CompositionLocalProvider(LocalContentColor provides color) {
                                                    RouteGlyph(route, selected)
                                                }
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                route.label(appStrings), color = color,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp, lineHeight = 12.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    RouteHost(
                        dependencies = dependencies,
                        selectedTab = selectedTab,
                        onOpenArticle = { articleId ->
                            if (articleId.isNotBlank()) {
                                overlayArticleId = articleId
                            }
                        },
                        onRequestMindFuel = {
                            selectedTab = TopLevelRoute.Feed
                            requestMindFuel = true
                        },
                        modifier = Modifier.padding(innerPadding),
                        expandedLayout = layout.expandedLayout,
                        deferFeedColdStart = openOverlay != null || !deepLinkArticleId.isNullOrBlank(),
                        openMindFuel = requestMindFuel,
                        onOpenMindFuelConsumed = { requestMindFuel = false },
                    )
                }
            }
        }

        if (openOverlay != null) {
            ArticleRoute(
                dependencies = dependencies,
                articleId = openOverlay,
                onBack = {
                    overlayArticleId = null
                    onDeepLinkConsumed()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
    }
}

@Composable
private fun RouteHost(
    dependencies: AppDependencies,
    selectedTab: TopLevelRoute,
    onOpenArticle: (String) -> Unit,
    onRequestMindFuel: () -> Unit,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean,
    deferFeedColdStart: Boolean = false,
    openMindFuel: Boolean = false,
    onOpenMindFuelConsumed: () -> Unit = {},
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val contentModifier = if (expandedLayout) {
            Modifier
                .fillMaxHeight()
                .widthIn(max = selectedTab.maxContentWidth)
                .fillMaxWidth()
        } else {
            Modifier.fillMaxSize()
        }
        // Feed/Profile dispose when left (stops video/TTS). Discover keeps its scroll/query.
        if (selectedTab == TopLevelRoute.Feed) {
            FeedRoute(
                dependencies = dependencies,
                onOpenArticle = onOpenArticle,
                modifier = contentModifier,
                expandedLayout = expandedLayout,
                deferColdStartRefresh = deferFeedColdStart,
                openMindFuel = openMindFuel,
                onOpenMindFuelConsumed = onOpenMindFuelConsumed,
            )
        }
        TabKeepAlive(visible = selectedTab == TopLevelRoute.Discover) {
            SearchRoute(
                dependencies = dependencies,
                onOpenArticle = onOpenArticle,
                modifier = contentModifier,
            )
        }
        if (selectedTab == TopLevelRoute.Profile) {
            SettingsRoute(
                dependencies = dependencies,
                onOpenArticle = onOpenArticle,
                onOpenMindFuel = onRequestMindFuel,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun TabKeepAlive(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = if (visible) {
            Modifier.fillMaxSize()
        } else {
            Modifier.size(0.dp)
        },
    ) {
        content()
    }
}

@Composable
private fun AppNavigationRail(
    selectedTab: TopLevelRoute,
    onSelectedTab: (TopLevelRoute) -> Unit,
    appStrings: AppStrings,
) {
    NavigationRail(
        containerColor = feedCanvasColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        TopLevelRoute.entries.forEach { route ->
            val selected = selectedTab == route
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectedTab(route) },
                icon = { RouteGlyph(route, selected) },
                label = {
                    Text(
                        route.label(appStrings),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = feedAccentColor(),
                    selectedTextColor = feedAccentColor(),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun RouteGlyph(route: TopLevelRoute, selected: Boolean) {
    Icon(
        imageVector = when (route) {
            TopLevelRoute.Feed -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
            TopLevelRoute.Discover -> Icons.Filled.Search
            TopLevelRoute.Profile -> if (selected) Icons.Filled.Person else Icons.Outlined.PersonOutline
        },
        contentDescription = null,
        modifier = Modifier.size(22.dp),
    )
}

private enum class TopLevelRoute(
    val maxContentWidth: androidx.compose.ui.unit.Dp,
) {
    Feed(760.dp),
    Discover(1040.dp),
    Profile(920.dp);

    fun label(strings: AppStrings): String =
        when (this) {
            Feed -> strings.feed
            Discover -> strings.discover
            Profile -> strings.profile
        }
}

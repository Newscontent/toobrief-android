package com.prod.contentnews

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.localization.AppStrings
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.article.ArticleRoute
import com.prod.contentnews.feature.feed.FeedRoute
import com.prod.contentnews.feature.onboarding.OnboardingRoute
import com.prod.contentnews.feature.saved.SavedRoute
import com.prod.contentnews.feature.search.SearchRoute
import com.prod.contentnews.feature.settings.SettingsRoute
import com.prod.contentnews.ui.components.StartupLoadingScreen
import com.prod.contentnews.ui.theme.ContentTheme
import com.prod.contentnews.ui.theme.FeedAccent
import com.prod.contentnews.ui.theme.feedCanvasColor

@Composable
fun App(
    dependencies: AppDependencies,
    modifier: Modifier = Modifier,
    deepLinkArticleId: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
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
    ) {
        ContentApp(
            dependencies = dependencies,
            appStrings = LocalizedStrings.forLanguage(preferences.language),
            modifier = modifier.fillMaxSize(),
            deepLinkArticleId = deepLinkArticleId,
            onDeepLinkConsumed = onDeepLinkConsumed,
        )
    }
}

@Composable
fun ContentApp(
    dependencies: AppDependencies,
    appStrings: AppStrings,
    modifier: Modifier = Modifier,
    deepLinkArticleId: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    var showStartupSplash by remember { mutableStateOf(true) }
    var overlayArticleId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(deepLinkArticleId) {
        if (!deepLinkArticleId.isNullOrBlank()) {
            overlayArticleId = deepLinkArticleId
        }
    }

    // Onboarding / splash: single safe-drawing pad (avoid double letterboxing with Scaffold).
    if (!preferences.hasCompletedOnboarding) {
        OnboardingRoute(
            dependencies = dependencies,
            onComplete = { },
            modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        )
        return
    }

    if (showStartupSplash) {
        StartupLoadingScreen(
            onFinished = { showStartupSplash = false },
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    var selectedTab by remember { mutableStateOf(TopLevelRoute.Feed) }
    val uriHandler = LocalUriHandler.current
    val feedCanvas = feedCanvasColor()
    val openOverlay = overlayArticleId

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
            val expanded = maxWidth >= 720.dp
            if (expanded) {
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
                        onOpenArticle = { url -> uriHandler.openUri(url) },
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f),
                        expanded = true,
                    )
                }
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = if (selectedTab == TopLevelRoute.Feed) {
                        feedCanvas
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                            windowInsets = WindowInsets(0.dp),
                            containerColor = Color(0xFF0E0E0E),
                            contentColor = Color.White,
                        ) {
                            TopLevelRoute.entries.forEach { route ->
                                val selected = selectedTab == route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = route },
                                    label = {
                                        Text(
                                            route.label(appStrings),
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    icon = { RouteGlyph(route) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = FeedAccent,
                                        selectedTextColor = FeedAccent,
                                        unselectedIconColor = Color(0xFFB8B8B8),
                                        unselectedTextColor = Color(0xFFB8B8B8),
                                        indicatorColor = Color.Transparent,
                                    ),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    RouteHost(
                        dependencies = dependencies,
                        selectedTab = selectedTab,
                        onOpenArticle = { url -> uriHandler.openUri(url) },
                        modifier = Modifier.padding(innerPadding),
                        expanded = false,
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
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .background(MaterialTheme.colorScheme.background),
            )
        }
    }
}

@Composable
private fun RouteHost(
    dependencies: AppDependencies,
    selectedTab: TopLevelRoute,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val contentModifier = if (expanded) {
            Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = selectedTab.maxContentWidth)
        } else {
            Modifier.fillMaxSize()
        }
        when (selectedTab) {
            TopLevelRoute.Feed -> FeedRoute(
                dependencies = dependencies,
                onOpenArticle = onOpenArticle,
                modifier = contentModifier,
                expandedLayout = expanded,
            )
            TopLevelRoute.Discover -> SearchRoute(
                dependencies = dependencies,
                onOpenArticle = onOpenArticle,
                modifier = contentModifier,
            )
            TopLevelRoute.Saved -> SavedRoute(
                dependencies = dependencies,
                onOpenArticle = onOpenArticle,
                modifier = contentModifier,
            )
            TopLevelRoute.Profile -> SettingsRoute(
                dependencies = dependencies,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun AppNavigationRail(
    selectedTab: TopLevelRoute,
    onSelectedTab: (TopLevelRoute) -> Unit,
    appStrings: AppStrings,
) {
    NavigationRail {
        TopLevelRoute.entries.forEach { route ->
            NavigationRailItem(
                selected = selectedTab == route,
                onClick = { onSelectedTab(route) },
                icon = { RouteGlyph(route) },
                label = { Text(route.label(appStrings)) },
            )
        }
    }
}

@Composable
private fun RouteGlyph(route: TopLevelRoute) {
    Icon(
        imageVector = when (route) {
            TopLevelRoute.Feed -> Icons.Filled.Home
            TopLevelRoute.Discover -> Icons.Filled.Search
            TopLevelRoute.Saved -> Icons.Filled.Bookmark
            TopLevelRoute.Profile -> Icons.Filled.Person
        },
        contentDescription = null,
    )
}

private enum class TopLevelRoute(
    val maxContentWidth: androidx.compose.ui.unit.Dp,
) {
    Feed(760.dp),
    Discover(1040.dp),
    Saved(920.dp),
    Profile(920.dp);

    fun label(strings: AppStrings): String =
        when (this) {
            Feed -> strings.feed
            Discover -> strings.discover
            Saved -> strings.saved
            Profile -> strings.profile
        }
}

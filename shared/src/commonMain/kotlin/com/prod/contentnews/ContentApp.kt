package com.prod.contentnews

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.localization.AppStrings
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.article.ArticleRoute
import com.prod.contentnews.feature.feed.FeedRoute
import com.prod.contentnews.feature.saved.SavedRoute
import com.prod.contentnews.feature.search.SearchRoute
import com.prod.contentnews.feature.settings.SettingsRoute
import com.prod.contentnews.ui.theme.ContentTheme

@Composable
fun App(
    dependencies: AppDependencies,
    modifier: Modifier = Modifier,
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
            modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}

@Composable
fun ContentApp(
    dependencies: AppDependencies,
    appStrings: AppStrings,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(TopLevelRoute.Feed) }
    var articleId by remember { mutableStateOf<String?>(null) }

    if (articleId != null) {
        ArticleRoute(
            dependencies = dependencies,
            articleId = articleId!!,
            onBack = { articleId = null },
            modifier = modifier,
        )
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val expanded = maxWidth >= 720.dp
        if (expanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                AppNavigationRail(
                    selectedTab = selectedTab,
                    onSelectedTab = { selectedTab = it },
                    appStrings = appStrings,
                )
                RouteHost(
                    dependencies = dependencies,
                    selectedTab = selectedTab,
                    onOpenArticle = { id -> articleId = id },
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f),
                    expanded = true,
                )
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    NavigationBar {
                        TopLevelRoute.entries.forEach { route ->
                            NavigationBarItem(
                                selected = selectedTab == route,
                                onClick = { selectedTab = route },
                                label = { Text(route.label(appStrings)) },
                                icon = { RouteGlyph(route.glyph) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                RouteHost(
                    dependencies = dependencies,
                    selectedTab = selectedTab,
                    onOpenArticle = { id -> articleId = id },
                    modifier = Modifier.padding(innerPadding),
                    expanded = false,
                )
            }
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
                icon = { RouteGlyph(route.glyph) },
                label = { Text(route.label(appStrings)) },
            )
        }
    }
}

@Composable
private fun RouteGlyph(glyph: String) {
    Text(
        text = glyph,
        fontWeight = FontWeight.Bold,
    )
}

private enum class TopLevelRoute(
    val glyph: String,
    val maxContentWidth: androidx.compose.ui.unit.Dp,
) {
    Feed("F", 560.dp),
    Discover("D", 1040.dp),
    Saved("S", 920.dp),
    Profile("P", 920.dp);

    fun label(strings: AppStrings): String =
        when (this) {
            Feed -> strings.feed
            Discover -> strings.discover
            Saved -> strings.saved
            Profile -> strings.profile
        }
}

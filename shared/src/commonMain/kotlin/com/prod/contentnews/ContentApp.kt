package com.prod.contentnews

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
    ContentTheme {
        ContentApp(
            dependencies = dependencies,
            modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}

@Composable
fun ContentApp(
    dependencies: AppDependencies,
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

    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                TopLevelRoute.entries.forEach { route ->
                    NavigationBarItem(
                        selected = selectedTab == route,
                        onClick = { selectedTab = route },
                        label = { Text(route.label) },
                        icon = { Text(route.icon) },
                    )
                }
            }
        },
    ) { innerPadding ->
        when (selectedTab) {
            TopLevelRoute.Feed -> FeedRoute(
                dependencies = dependencies,
                onOpenArticle = { id -> articleId = id },
                modifier = Modifier.padding(innerPadding),
            )
            TopLevelRoute.Search -> SearchRoute(
                dependencies = dependencies,
                onOpenArticle = { id -> articleId = id },
                modifier = Modifier.padding(innerPadding),
            )
            TopLevelRoute.Saved -> SavedRoute(
                dependencies = dependencies,
                onOpenArticle = { id -> articleId = id },
                modifier = Modifier.padding(innerPadding),
            )
            TopLevelRoute.Settings -> SettingsRoute(
                dependencies = dependencies,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

private enum class TopLevelRoute(val label: String, val icon: String) {
    Feed("Feed", "📰"),
    Search("Search", "🔍"),
    Saved("Saved", "★"),
    Settings("Controls", "⚙"),
}

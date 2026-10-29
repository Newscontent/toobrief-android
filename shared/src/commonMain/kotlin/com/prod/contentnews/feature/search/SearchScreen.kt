package com.prod.contentnews.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.DiscoverCategory
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.feed.FallbackHeroImage
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.util.feedSummaryText
import com.prod.contentnews.util.heroImageCandidates
import com.prod.contentnews.util.heroThumbnailUrl
import com.prod.contentnews.util.relativePublishedTime
import com.prod.contentnews.util.sanitizeNewsText
import kotlinx.coroutines.launch

private data class MosaicLane(
    val title: String,
    val subtitle: String,
    val query: String,
)

private val MindFuelMosaic = listOf(
    MosaicLane("Breaking", "Need-to-know now", "AI"),
    MosaicLane("Explained", "Slow down & learn", "Science"),
    MosaicLane("Careers", "Jobs & layoffs", "Jobs"),
    MosaicLane("Exam CA", "Current affairs", "India"),
    MosaicLane("AI Tool", "What to try", "Tech"),
    MosaicLane("Viral briefs", "YT & Reddit takes", "Machine Learning"),
)

private const val SEARCH_PAGE_SIZE = 13
private val DiscoverPanelRadius = RoundedCornerShape(Dimens.CardRadius)
private val DiscoverChipRadius = RoundedCornerShape(Dimens.ChipRadius)

@Composable
fun SearchRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SearchViewModel = viewModel {
        SearchViewModel(
            searchArticles = dependencies.searchArticles,
            saveArticle = dependencies.saveArticle,
            preferencesRepository = dependencies.preferencesRepository,
            remoteDataSource = dependencies.remoteDataSource,
        )
    }
    val query by viewModel.currentQuery.collectAsState()
    val selectedDiscover by viewModel.selectedDiscoverCategory.collectAsState()
    val isDiscoverLoading by viewModel.isDiscoverLoading.collectAsState()
    val isTrendingLoading by viewModel.isTrendingLoading.collectAsState()
    val results by viewModel.results.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    var visibleCount by remember(query, selectedDiscover) { mutableStateOf(SEARCH_PAGE_SIZE) }
    val featured = results.firstOrNull()
    val listArticles = if (featured == null) {
        results.take(visibleCount)
    } else {
        results.drop(1).take((visibleCount - 1).coerceAtLeast(0))
    }
    val canShowMore = results.size > visibleCount
    val nowMillis = remember { kotlin.time.Clock.System.now().toEpochMilliseconds() }
    val breakingStories = remember(results) { results.take(5) }
    val spotlightArticle = breakingStories.firstOrNull()
    val latestStories = remember(breakingStories) { breakingStories.drop(1) }
    val todayStories = remember(results, nowMillis, breakingStories) {
        val used = breakingStories.map { it.id }.toHashSet()
        results
            .asSequence()
            .filter { it.id !in used }
            .filter { nowMillis - it.publishedAtEpochMillis <= 24L * 60L * 60L * 1000L }
            .take(6)
            .toList()
    }
    val localStories = remember(results, preferences.region, breakingStories, todayStories) {
        val used = (breakingStories + todayStories).map { it.id }.toHashSet()
        val regional = results
            .asSequence()
            .filter { it.id !in used }
            .filter { it.matchesLocalRegion(preferences.region) }
            .take(6)
            .toList()
        regional.ifEmpty {
            results.asSequence().filter { it.id !in used }.take(4).toList()
        }
    }
    val sources = remember(results) {
        results.map { it.publisher }.distinctBy { it.id }.take(12)
    }
    val scope = rememberCoroutineScope()
    fun openFromSection(section: String, articleId: String) {
        scope.launch {
            dependencies.newsAnalytics.recordDiscoverSectionTap(section)
        }
        onOpenArticle(articleId)
    }

    LaunchedEffect(Unit) {
        dependencies.newsAnalytics.recordAdImpression("discover_dashboard")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(canvas),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DiscoverHeroHeader(
                accent = accent,
                ink = ink,
                muted = muted,
                canvas = canvas,
            )
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DiscoverSearchField(
                    query = query,
                    onQueryChange = viewModel::setQuery,
                    onClear = { viewModel.setQuery("") },
                    onSearch = viewModel::commitRecentSearch,
                    cardSurface = cardSurface,
                    accent = accent,
                    muted = muted,
                )
                TopicChipRow(
                    topics = DiscoverCategory.entries.map { it.label },
                    selected = selectedDiscover?.label.orEmpty(),
                    onTopic = { topic ->
                        val category = DiscoverCategory.fromLabel(topic)
                        viewModel.selectDiscover(category)
                    },
                    accent = accent,
                    ink = ink,
                    cardSurface = cardSurface,
                )
            }
        }

        if (query.isBlank() && selectedDiscover == null) {
            if (spotlightArticle != null) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DiscoverSectionHeader(
                            title = "Spotlight",
                            subtitle = "Start here",
                            ink = ink,
                            muted = muted,
                            accent = accent,
                        )
                        FeaturedStoryCard(
                            article = spotlightArticle,
                            apiBaseUrl = dependencies.apiBaseUrl,
                            cardSurface = cardSurface,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                            onOpen = { openFromSection("breaking", spotlightArticle.id) },
                            onSavedChange = {
                                viewModel.setSaved(spotlightArticle.id, !spotlightArticle.isSaved)
                            },
                        )
                    }
                }
            }

            if (latestStories.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        DiscoverSectionHeader(
                            title = "Latest stories",
                            subtitle = "Fresh briefs worth your attention",
                            ink = ink,
                            muted = muted,
                            accent = accent,
                        )
                    }
                }
                items(latestStories, key = { "breaking-${it.id}" }) { article ->
                    Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        DiscoverStoryRow(
                            article = article,
                            apiBaseUrl = dependencies.apiBaseUrl,
                            cardSurface = cardSurface,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                            onOpen = { openFromSection("breaking", article.id) },
                            onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                        )
                    }
                }
            }

            if (todayStories.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        DiscoverSectionHeader(
                            title = "Today",
                            subtitle = "Stories from the last 24 hours",
                            ink = ink,
                            muted = muted,
                            accent = accent,
                        )
                    }
                }
                items(todayStories, key = { "today-${it.id}" }) { article ->
                    Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        DiscoverStoryRow(
                            article = article,
                            apiBaseUrl = dependencies.apiBaseUrl,
                            cardSurface = cardSurface,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                            onOpen = { openFromSection("today", article.id) },
                            onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                        )
                    }
                }
            }

            if (localStories.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        DiscoverSectionHeader(
                            title = "Local · ${preferences.region.displayName}",
                            subtitle = "Closer to where you are",
                            ink = ink,
                            muted = muted,
                            accent = accent,
                        )
                    }
                }
                items(localStories, key = { "local-${it.id}" }) { article ->
                    Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        DiscoverStoryRow(
                            article = article,
                            apiBaseUrl = dependencies.apiBaseUrl,
                            cardSurface = cardSurface,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                            onOpen = { openFromSection("local", article.id) },
                            onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                        )
                    }
                }
            }

            if (sources.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DiscoverSectionHeader(
                            title = "Sources",
                            subtitle = "Browse publishers",
                            ink = ink,
                            muted = muted,
                            accent = accent,
                        )
                        SourceChipRow(
                            publishers = sources,
                            onPublisher = { publisher ->
                                scope.launch {
                                    dependencies.newsAnalytics.recordDiscoverSectionTap("sources")
                                }
                                viewModel.setQuery(publisher.name)
                            },
                            accent = accent,
                            ink = ink,
                            cardSurface = cardSurface,
                        )
                    }
                }
            }

            if (breakingStories.isEmpty() && todayStories.isEmpty() && localStories.isEmpty() && isTrendingLoading) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                }
            } else if (breakingStories.isEmpty() && todayStories.isEmpty() && localStories.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        EmptyDiscoverState(
                            query = "",
                            cardSurface = cardSurface,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                        )
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DiscoverSectionHeader(
                        title = "Explore more",
                        subtitle = "Mind Fuel lanes to dive into",
                        ink = ink,
                        muted = muted,
                        accent = accent,
                    )
                    MindFuelMosaicGrid(
                        lanes = MindFuelMosaic,
                        cardSurface = cardSurface,
                        accent = accent,
                        ink = ink,
                        muted = muted,
                        onLane = viewModel::setQuery,
                    )
                }
            }
        }

        if (query.isBlank() && preferences.recentSearches.isNotEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                    RecentSearchesRow(
                        recentSearches = preferences.recentSearches.take(6),
                        onSearch = viewModel::setQuery,
                        onClearAll = viewModel::clearRecentSearches,
                        cardSurface = cardSurface,
                        ink = ink,
                        muted = muted,
                        accent = accent,
                    )
                }
            }
        }

        if (query.isNotBlank() || selectedDiscover != null) {
            item {
                Column(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                    DiscoverSectionHeader(
                        title = "Results",
                        subtitle = when {
                            selectedDiscover != null -> selectedDiscover!!.label
                            else -> "Matching \"$query\""
                        },
                        ink = ink,
                        muted = muted,
                        accent = accent,
                    )
                }
            }

            if (featured != null) {
                item {
                    Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        FeaturedStoryCard(
                            article = featured,
                            apiBaseUrl = dependencies.apiBaseUrl,
                            cardSurface = cardSurface,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                            onOpen = { onOpenArticle(featured.id) },
                            onSavedChange = { viewModel.setSaved(featured.id, !featured.isSaved) },
                        )
                    }
                }
            }

            items(listArticles, key = { it.id }) { article ->
                Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                    DiscoverStoryRow(
                        article = article,
                        apiBaseUrl = dependencies.apiBaseUrl,
                        cardSurface = cardSurface,
                        ink = ink,
                        muted = muted,
                        accent = accent,
                        onOpen = { onOpenArticle(article.id) },
                        onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                    )
                }
            }

            if (canShowMore) {
                item {
                    TextButton(
                        onClick = { visibleCount += SEARCH_PAGE_SIZE },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.ScreenHorizontal),
                    ) {
                        Text(strings.showMore, color = accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (results.isEmpty() && isDiscoverLoading && selectedDiscover != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                }
            } else if (results.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = Dimens.ScreenHorizontal)) {
                        EmptyDiscoverState(
                            query = query,
                            cardSurface = cardSurface,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun DiscoverHeroHeader(
    accent: Color,
    ink: Color,
    muted: Color,
    canvas: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.14f),
                        accent.copy(alpha = 0.04f),
                        canvas,
                    ),
                ),
            )
            .padding(horizontal = Dimens.ScreenHorizontal)
            .padding(top = 22.dp, bottom = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "EXPLORE WHAT MATTERS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Text(
                    text = "Discover",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                )
                Text(
                    text = "Find the story behind the headline",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun DiscoverSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    cardSurface: Color,
    accent: Color,
    muted: Color,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = accent)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = muted)
                }
            }
        },
        placeholder = {
            Text("Search news, topics, sources…", color = muted)
        },
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            imeAction = androidx.compose.ui.text.input.ImeAction.Search,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
            onSearch = { onSearch() },
        ),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = cardSurface,
            unfocusedContainerColor = cardSurface,
            focusedBorderColor = accent,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            cursorColor = accent,
        ),
    )
}

@Composable
private fun DiscoverSectionHeader(
    title: String,
    subtitle: String,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = ink,
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .height(3.dp)
                .fillMaxWidth(0.16f)
                .clip(RoundedCornerShape(2.dp))
                .background(accent),
        )
    }
}

@Composable
private fun SourceChipRow(
    publishers: List<Publisher>,
    onPublisher: (Publisher) -> Unit,
    accent: Color,
    ink: Color,
    cardSurface: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        publishers.forEach { publisher ->
            Row(
                modifier = Modifier
                    .heightIn(min = Dimens.MinTouch)
                    .clip(DiscoverChipRadius)
                    .background(cardSurface)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        DiscoverChipRadius,
                    )
                    .clickable { onPublisher(publisher) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = publisher.name.firstOrNull()?.uppercaseChar()?.toString() ?: "·",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                }
                Text(
                    text = publisher.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun Article.matchesLocalRegion(region: NewsRegion): Boolean {
    val localCategories = when (region) {
        NewsRegion.India -> setOf(
            NewsCategory.DistrictNews,
            NewsCategory.LocalJobs,
            NewsCategory.GovernmentSchemes,
            NewsCategory.MandiPrices,
            NewsCategory.Weather,
            NewsCategory.WomenSafety,
            NewsCategory.Transport,
            NewsCategory.Agriculture,
        )
        NewsRegion.Global -> setOf(NewsCategory.WorldNews, NewsCategory.Technology, NewsCategory.Business)
        else -> setOf(
            NewsCategory.WorldNews,
            NewsCategory.Business,
            NewsCategory.GovernmentPolicies,
            NewsCategory.Technology,
        )
    }
    if (category in localCategories) return true
    val needle = region.displayName.lowercase()
    return headline.lowercase().contains(needle) ||
        tags.any { it.lowercase().contains(needle) } ||
        (region == NewsRegion.India && (
            headline.contains("India", ignoreCase = true) ||
                summary.contains("India", ignoreCase = true)
            ))
}

@Composable
private fun MindFuelMosaicGrid(
    lanes: List<MosaicLane>,
    cardSurface: Color,
    accent: Color,
    ink: Color,
    muted: Color,
    onLane: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lanes.chunked(2).forEach { rowLanes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowLanes.forEach { lane ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(DiscoverPanelRadius)
                            .background(cardSurface)
                            .border(1.dp, accent.copy(alpha = 0.16f), DiscoverPanelRadius)
                            .clickable { onLane(lane.query) }
                            .padding(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Text(
                                text = lane.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ink,
                            )
                            Text(
                                text = lane.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
                if (rowLanes.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TopicChipRow(
    topics: List<String>,
    selected: String,
    onTopic: (String) -> Unit,
    accent: Color,
    ink: Color,
    cardSurface: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        topics.forEach { topic ->
            val isSelected = selected.equals(topic, ignoreCase = true)
            Surface(
                modifier = Modifier
                    .heightIn(min = Dimens.MinTouch)
                    .clickable { onTopic(if (isSelected) "" else topic) },
                shape = DiscoverChipRadius,
                color = if (isSelected) accent else cardSurface,
                border = BorderStroke(
                    1.dp,
                    if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                ),
                shadowElevation = if (isSelected) 1.dp else 0.dp,
            ) {
                Text(
                    text = topic,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else ink,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun RecentSearchesRow(
    recentSearches: List<String>,
    onSearch: (String) -> Unit,
    onClearAll: () -> Unit,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DiscoverPanelRadius)
            .background(cardSurface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                DiscoverPanelRadius,
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Recent searches",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ink,
            )
            TextButton(onClick = onClearAll) {
                Text("Clear", color = accent, fontWeight = FontWeight.SemiBold)
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recentSearches.forEach { term ->
                Text(
                    text = term,
                    modifier = Modifier
                        .clip(DiscoverChipRadius)
                        .background(accent.copy(alpha = 0.08f))
                        .clickable { onSearch(term) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = ink,
                )
            }
        }
    }
}

@Composable
private fun FeaturedStoryCard(
    article: Article,
    apiBaseUrl: String,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
    onOpen: () -> Unit,
    onSavedChange: () -> Unit,
) {
    val imageCandidates = article.heroImageCandidates(apiBaseUrl, widthPx = 720)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DiscoverPanelRadius)
            .background(cardSurface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                DiscoverPanelRadius,
            )
            .clickable(onClick = onOpen),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // Match feed postcard ratio (~3:2 of typical phone width).
                .height(220.dp),
        ) {
            FallbackHeroImage(
                imageUrls = imageCandidates,
                contentDescription = article.headline,
                category = article.category,
                publisherName = article.publisher.name,
                modifier = Modifier.fillMaxSize(),
                placeholderUrl = article.heroThumbnailUrl(apiBaseUrl),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                        ),
                    ),
            )
            Text(
                text = "SPARK",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(DiscoverChipRadius)
                    .background(accent)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            )
            Text(
                text = article.category.displayName,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(DiscoverChipRadius)
                    .background(Color.White.copy(alpha = 0.92f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
                color = ink,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = article.headline.sanitizeNewsText(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ink,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${article.publisher.name} · ${article.relativePublishedTime()}",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = article.feedSummaryText().orEmpty(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                )
                IconButton(onClick = onSavedChange) {
                    Icon(
                        imageVector = if (article.isSaved) {
                            Icons.Outlined.Bookmark
                        } else {
                            Icons.Outlined.BookmarkBorder
                        },
                        contentDescription = if (article.isSaved) "Remove bookmark" else "Save",
                        tint = if (article.isSaved) accent else muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverStoryRow(
    article: Article,
    apiBaseUrl: String,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
    onOpen: () -> Unit,
    onSavedChange: () -> Unit,
) {
    val thumbCandidates = article.heroImageCandidates(apiBaseUrl, widthPx = 240)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DiscoverPanelRadius)
            .background(cardSurface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                DiscoverPanelRadius,
            )
            .clickable(onClick = onOpen)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(78.dp)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            FallbackHeroImage(
                imageUrls = thumbCandidates,
                contentDescription = article.headline,
                category = article.category,
                publisherName = article.publisher.name,
                modifier = Modifier.fillMaxSize(),
                placeholderUrl = article.heroThumbnailUrl(apiBaseUrl),
                contentScale = ContentScale.Crop,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = article.category.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                letterSpacing = 0.5.sp,
            )
            Text(
                text = article.headline.sanitizeNewsText(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ink,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${article.publisher.name} · ${article.relativePublishedTime()}",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onSavedChange) {
            Icon(
                imageVector = if (article.isSaved) {
                    Icons.Outlined.Bookmark
                } else {
                    Icons.Outlined.BookmarkBorder
                },
                contentDescription = if (article.isSaved) "Remove bookmark" else "Save",
                tint = if (article.isSaved) accent else muted,
            )
        }
    }
}

@Composable
private fun EmptyDiscoverState(
    query: String,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DiscoverPanelRadius)
            .background(cardSurface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                DiscoverPanelRadius,
            )
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = accent)
        }
        Text(
            text = if (query.isBlank()) "Nothing here yet" else "No matches",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ink,
        )
        Text(
            text = if (query.isBlank()) {
                "Fresh stories will appear as the feed fills. Try Explore lanes below."
            } else {
                "No stories for \"$query\". Try another topic or source."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
        )
    }
}

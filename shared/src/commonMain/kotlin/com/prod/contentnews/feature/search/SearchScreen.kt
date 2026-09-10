package com.prod.contentnews.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.DiscoverCategory
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.util.feedSummaryText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.heroThumbnailUrl
import com.prod.contentnews.util.rememberHeroImageRequest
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
    val results by viewModel.results.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val strings = remember(preferences.language) { LocalizedStrings.forLanguage(preferences.language) }
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()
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
            .background(canvas)
            .padding(horizontal = Dimens.ScreenHorizontal),
        verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
    ) {
        item {
            Text(
                text = "Discover",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp, bottom = 2.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = feedAccentColor())
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = { Text("Search news…") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onSearch = { viewModel.commitRecentSearch() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(Dimens.FieldRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cardSurface,
                    unfocusedContainerColor = cardSurface,
                    focusedBorderColor = feedAccentColor(),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }

        item {
            TopicChipRow(
                topics = DiscoverCategory.entries.map { it.label },
                selected = selectedDiscover?.label.orEmpty(),
                onTopic = { topic ->
                    val category = DiscoverCategory.fromLabel(topic)
                    viewModel.selectDiscover(category)
                },
            )
        }

        if (query.isBlank() && selectedDiscover == null) {
            if (breakingStories.isNotEmpty()) {
                item {
                    DiscoverSectionHeader(
                        title = "Latest stories",
                        subtitle = "",
                    )
                }
                items(breakingStories, key = { "breaking-${it.id}" }) { article ->
                    DiscoverStoryRow(
                        article = article,
                        apiBaseUrl = dependencies.apiBaseUrl,
                        cardSurface = cardSurface,
                        onOpen = { openFromSection("breaking", article.id) },
                        onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                    )
                }
            }

            if (todayStories.isNotEmpty()) {
                item {
                    DiscoverSectionHeader(
                        title = "Today",
                        subtitle = "Stories from the last 24 hours",
                    )
                }
                items(todayStories, key = { "today-${it.id}" }) { article ->
                    DiscoverStoryRow(
                        article = article,
                        apiBaseUrl = dependencies.apiBaseUrl,
                        cardSurface = cardSurface,
                        onOpen = { openFromSection("today", article.id) },
                        onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                    )
                }
            }

            if (localStories.isNotEmpty()) {
                item {
                    DiscoverSectionHeader(
                        title = "Local · ${preferences.region.displayName}",
                        subtitle = "Closer to your region",
                    )
                }
                items(localStories, key = { "local-${it.id}" }) { article ->
                    DiscoverStoryRow(
                        article = article,
                        apiBaseUrl = dependencies.apiBaseUrl,
                        cardSurface = cardSurface,
                        onOpen = { openFromSection("local", article.id) },
                        onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                    )
                }
            }

            if (sources.isNotEmpty()) {
                item {
                    DiscoverSectionHeader(
                        title = "Sources",
                        subtitle = "Browse publishers and authors",
                    )
                    SourceChipRow(
                        publishers = sources,
                        onPublisher = { publisher ->
                            scope.launch {
                                dependencies.newsAnalytics.recordDiscoverSectionTap("sources")
                            }
                            viewModel.setQuery(publisher.name)
                        },
                    )
                }
            }

            if (breakingStories.isEmpty() && todayStories.isEmpty() && localStories.isEmpty()) {
                item {
                    EmptyDiscoverState(query = "", cardSurface = cardSurface)
                }
            }

            item {
                Text(
                    text = "Explore more",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                MindFuelMosaicGrid(
                    lanes = MindFuelMosaic,
                    cardSurface = cardSurface,
                    onLane = viewModel::setQuery,
                )
            }
        }

        if (query.isBlank() && preferences.recentSearches.isNotEmpty()) {
            item {
                RecentSearchesRow(
                    recentSearches = preferences.recentSearches.take(6),
                    onSearch = viewModel::setQuery,
                    onClearAll = viewModel::clearRecentSearches,
                )
            }
        }

        if (query.isNotBlank() || selectedDiscover != null) {
            item {
                Text(
                    text = "Results",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (featured != null) {
                item {
                    FeaturedStoryCard(
                        article = featured,
                        apiBaseUrl = dependencies.apiBaseUrl,
                        cardSurface = cardSurface,
                        onOpen = { onOpenArticle(featured.id) },
                        onSavedChange = { viewModel.setSaved(featured.id, !featured.isSaved) },
                    )
                }
            }

            items(listArticles, key = { it.id }) { article ->
                DiscoverStoryRow(
                    article = article,
                    apiBaseUrl = dependencies.apiBaseUrl,
                    cardSurface = cardSurface,
                    onOpen = { onOpenArticle(article.id) },
                    onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
                )
            }

            if (canShowMore) {
                item {
                    TextButton(
                        onClick = { visibleCount += SEARCH_PAGE_SIZE },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(strings.showMore)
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
                        CircularProgressIndicator(color = feedAccentColor())
                    }
                }
            } else if (results.isEmpty()) {
                item {
                    EmptyDiscoverState(query = query, cardSurface = cardSurface)
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DiscoverSectionHeader(
    title: String,
    subtitle: String,
) {
    Column(modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SourceChipRow(
    publishers: List<Publisher>,
    onPublisher: (Publisher) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        publishers.forEach { publisher ->
            Surface(
                modifier = Modifier
                    .heightIn(min = Dimens.MinTouch)
                    .clickable { onPublisher(publisher) },
                shape = RoundedCornerShape(Dimens.ChipRadius),
                color = feedCardSurfaceColor(),
            ) {
                Text(
                    text = publisher.name,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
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
    onLane: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lanes.chunked(2).forEach { rowLanes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowLanes.forEach { lane ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onLane(lane.query) },
                        shape = RoundedCornerShape(Dimens.CardRadius),
                        color = cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = lane.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = lane.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                modifier = Modifier.heightIn(min = Dimens.MinTouch).clickable {
                    onTopic(if (isSelected) "" else topic)
                },
                shape = RoundedCornerShape(Dimens.ChipRadius),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else feedCardSurfaceColor(),
                border = BorderStroke(1.dp, if (isSelected) feedAccentColor() else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = topic,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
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
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Recent",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onClearAll) {
                Text("Clear")
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recentSearches.forEach { term ->
                Surface(
                    modifier = Modifier.clickable { onSearch(term) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = term,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedStoryCard(
    article: Article,
    apiBaseUrl: String,
    cardSurface: Color,
    onOpen: () -> Unit,
    onSavedChange: () -> Unit,
) {
    val imageModel = article.heroImageModel(apiBaseUrl, widthPx = 360)
    val imageRequest = rememberHeroImageRequest(
        imageModel,
        widthPx = 360,
        heightPx = 210,
        placeholderUrl = article.heroThumbnailUrl(apiBaseUrl),
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(Dimens.CardRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = cardSurface,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
            ) {
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = article.headline,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                Text(
                    text = article.category.displayName,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = article.headline.sanitizeNewsText(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${article.publisher.name} · ${article.relativePublishedTime()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = article.feedSummaryText().orEmpty(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onSavedChange) {
                        Icon(
                            imageVector = if (article.isSaved) {
                                Icons.Outlined.Bookmark
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = if (article.isSaved) "Remove bookmark" else "Save",
                            tint = if (article.isSaved) feedAccentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
    onOpen: () -> Unit,
    onSavedChange: () -> Unit,
) {
    val imageModel = article.heroImageModel(apiBaseUrl, widthPx = 240)
    val imageRequest = rememberHeroImageRequest(imageModel, widthPx = 240, heightPx = 240)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(Dimens.CardRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = cardSurface,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(6.dp)),
            ) {
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = article.headline,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = article.headline.sanitizeNewsText(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${article.publisher.name} · ${article.relativePublishedTime()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    tint = if (article.isSaved) feedAccentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyDiscoverState(
    query: String,
    cardSurface: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
    ) {
        Text(
            text = if (query.isBlank()) {
                "No stories available yet."
            } else {
                "No stories for \"$query\". Try another topic."
            },
            modifier = Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

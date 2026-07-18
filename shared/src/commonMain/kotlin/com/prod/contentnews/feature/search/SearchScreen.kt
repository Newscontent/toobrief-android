package com.prod.contentnews.feature.search

import androidx.compose.foundation.background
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
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.feed.CategoryHeroPlaceholder
import com.prod.contentnews.ui.theme.FeedAccent
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.rememberHeroImageRequest
import com.prod.contentnews.util.relativePublishedTime

private val DiscoverTopics = listOf(
    "AI",
    "Tech",
    "Science",
    "Space",
    "Startups",
    "Jobs",
    "India",
    "World",
)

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
        )
    }
    val query by viewModel.currentQuery.collectAsState()
    val results by viewModel.results.collectAsState()
    val preferences by dependencies.preferencesRepository.preferences.collectAsState(UserNewsPreferences())
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()
    val featured = results.firstOrNull()
    val listArticles = if (featured == null) emptyList() else results.drop(1).take(12)

    LaunchedEffect(Unit) {
        dependencies.newsAnalytics.recordAdImpression("discover_dashboard")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    Icon(Icons.Filled.Search, contentDescription = null, tint = FeedAccent)
                },
                placeholder = { Text("Search news…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cardSurface,
                    unfocusedContainerColor = cardSurface,
                    focusedBorderColor = FeedAccent,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )
        }

        item {
            TopicChipRow(
                topics = DiscoverTopics,
                selected = query,
                onTopic = viewModel::setQuery,
            )
        }

        if (query.isBlank()) {
            item {
                Text(
                    text = "Mind Fuel lanes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Dopamine from learning — not infinite Reels.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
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

        item {
            Text(
                text = if (query.isBlank()) "Latest" else "Results",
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
                    onOpen = { onOpenArticle(featured.originalUrl) },
                    onSavedChange = { viewModel.setSaved(featured.id, !featured.isSaved) },
                )
            }
        }

        items(listArticles, key = { it.id }) { article ->
            DiscoverStoryRow(
                article = article,
                apiBaseUrl = dependencies.apiBaseUrl,
                cardSurface = cardSurface,
                onOpen = { onOpenArticle(article.originalUrl) },
                onSavedChange = { viewModel.setSaved(article.id, !article.isSaved) },
            )
        }

        if (results.isEmpty()) {
            item {
                EmptyDiscoverState(query = query, cardSurface = cardSurface)
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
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
                        shape = RoundedCornerShape(12.dp),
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
                modifier = Modifier.clickable {
                    onTopic(if (isSelected) "" else topic)
                },
                shape = RoundedCornerShape(999.dp),
                color = if (isSelected) FeedAccent else feedCardSurfaceColor(),
            ) {
                Text(
                    text = topic,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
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
    val imageModel = article.heroImageModel(apiBaseUrl)
    val imageRequest = rememberHeroImageRequest(imageModel, widthPx = 720, heightPx = 420)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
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
                    CategoryHeroPlaceholder(
                        category = article.category,
                        publisherName = article.publisher.name,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .height(72.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                            ),
                        ),
                )
                Text(
                    text = article.category.displayName,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .background(FeedAccent, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = article.headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
                        text = article.summary,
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
                            tint = if (article.isSaved) FeedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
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
    val imageModel = article.heroImageModel(apiBaseUrl)
    val imageRequest = rememberHeroImageRequest(imageModel, widthPx = 240, heightPx = 240)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
        color = cardSurface,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = article.headline,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    CategoryHeroPlaceholder(
                        category = article.category,
                        publisherName = article.publisher.name,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = article.headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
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
                    tint = if (article.isSaved) FeedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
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
        shape = RoundedCornerShape(14.dp),
        color = cardSurface,
    ) {
        Text(
            text = if (query.isBlank()) {
                "Open Feed and pull to refresh — stories will show up here."
            } else {
                "No stories for \"$query\". Try another topic."
            },
            modifier = Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

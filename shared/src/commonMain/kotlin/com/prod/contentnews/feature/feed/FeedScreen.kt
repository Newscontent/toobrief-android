package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.SubcomposeAsyncImage
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.ui.components.ArticleTrustPanel
import com.prod.contentnews.util.feedSummaryText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.relativePublishedTime
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: FeedViewModel = viewModel {
        FeedViewModel(
            observeTrustedFeed = dependencies.observeTrustedFeed,
            refreshNews = dependencies.refreshNews,
            saveArticle = dependencies.saveArticle,
        )
    }
    val articles by viewModel.feed.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val scrollToTopSignal by viewModel.scrollToTopSignal.collectAsState()
    val loadError by viewModel.loadError.collectAsState()
    val refreshMessage by viewModel.refreshMessage.collectAsState()
    val selectedTopic by viewModel.selectedTopic.collectAsState()
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(Unit) {
        viewModel.refreshIfStale()
    }

    LaunchedEffect(refreshMessage) {
        if (refreshMessage != null) {
            delay(3_500)
            viewModel.clearRefreshMessage()
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            refreshMessage?.let { message ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            FeedTopicStrip(
                topics = feedTopicLabels,
                selectedTopic = selectedTopic,
                onTopicSelected = viewModel::selectTopic,
            )

            when {
                isLoading && articles.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                articles.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                loadError -> {
                                    "Can't reach the news server. Check your connection and pull down to retry."
                                }
                                selectedTopic != "My Feed" -> {
                                    "No stories in $selectedTopic right now. Try another topic or pull down to refresh."
                                }
                                else -> {
                                    "No stories match your controls. Pull down to refresh."
                                }
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(24.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                else -> {
                    val pagerState = rememberPagerState(pageCount = { articles.size + 1 })
                    val lastPage = articles.size

                    LaunchedEffect(scrollToTopSignal, articles.firstOrNull()?.id, articles.size, selectedTopic) {
                        when {
                            articles.isEmpty() -> Unit
                            pagerState.currentPage > lastPage -> pagerState.scrollToPage(lastPage)
                            scrollToTopSignal > 0 -> {
                                pagerState.scrollToPage(0)
                            }
                        }
                    }

                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        when {
                            page == lastPage -> {
                                AllCaughtUpCard(
                                    onRefresh = viewModel::refresh,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            else -> {
                                val article = articles.getOrNull(page) ?: articles.last()
                                InshortsArticleCard(
                                    article = article,
                                    imageModel = article.heroImageModel(dependencies.apiBaseUrl),
                                    onOpen = { onOpenArticle(article.id) },
                                    onSavedChange = { saved -> viewModel.setSaved(article.id, saved) },
                                    onShare = { uriHandler.openUri(article.originalUrl) },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        topics.forEach { topic ->
            val selected = topic == selectedTopic
            AssistChip(
                onClick = { onTopicSelected(topic) },
                label = {
                    Text(
                        text = topic,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                },
            )
        }
    }
}

@Composable
private fun AllCaughtUpCard(
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text(
                text = "You're all caught up",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "You have read all the latest updates. Pull down or tap below when you want fresh stories.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
fun InshortsArticleCard(
    article: Article,
    imageModel: String?,
    onOpen: () -> Unit,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArticleHeroImage(
                imageModel = imageModel,
                headline = article.headline,
                categoryLabel = article.category.displayName,
                publisherLabel = article.publisher.name,
                publishedTimeLabel = article.relativePublishedTime(),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = article.category.displayName,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = article.publisher.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                ArticleTrustPanel(article = article)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = article.headline,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(14.dp))
                article.feedSummaryText()?.let { summaryText ->
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${article.relativePublishedTime()} / ${article.readingTimeMinutes} min read",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.outline,
                        fontSize = 13.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(10.dp))
                ArticleActionRow(
                    isSaved = article.isSaved,
                    onSavedChange = onSavedChange,
                    onShare = onShare,
                )
            }
            TapToReadBar(onClick = onOpen)
        }
    }
}

@Composable
private fun ArticleActionRow(
    isSaved: Boolean,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = { onSavedChange(!isSaved) },
            modifier = Modifier.weight(1f),
        ) {
            Text(if (isSaved) "Saved" else "Save")
        }
        OutlinedButton(
            onClick = onShare,
            modifier = Modifier.weight(1f),
        ) {
            Text("Share")
        }
    }
}

@Composable
private fun ArticleHeroImage(
    imageModel: String?,
    headline: String,
    categoryLabel: String,
    publisherLabel: String,
    publishedTimeLabel: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))) {
        if (imageModel.isNullOrBlank()) {
            CategoryImagePlaceholder(
                categoryLabel = categoryLabel,
                publisherLabel = publisherLabel,
            )
        } else {
            SubcomposeAsyncImage(
                model = imageModel,
                contentDescription = headline,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                },
                error = {
                    CategoryImagePlaceholder(
                        categoryLabel = categoryLabel,
                        publisherLabel = publisherLabel,
                    )
                },
            )
        }
        Text(
            text = publishedTimeLabel,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            ),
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
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = publisherLabel,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TapToReadBar(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.inverseSurface)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Read full story",
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.inverseOnSurface,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Text(
            text = "Open trusted source and context",
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
            ),
        )
    }
}

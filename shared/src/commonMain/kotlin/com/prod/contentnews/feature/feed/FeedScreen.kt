package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.SubcomposeAsyncImage
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.ui.theme.FeedAccent
import com.prod.contentnews.ui.theme.FeedCanvas
import com.prod.contentnews.ui.theme.FeedCardInk
import com.prod.contentnews.ui.theme.FeedCardMuted
import com.prod.contentnews.ui.theme.FeedCardSurface
import com.prod.contentnews.ui.theme.FeedTapBar
import com.prod.contentnews.ui.theme.FeedTopicMuted
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.relativePublishedTime
import com.prod.contentnews.util.shareArticle
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false,
) {
    val viewModel: FeedViewModel = viewModel {
        FeedViewModel(
            observeTrustedFeed = dependencies.observeTrustedFeed,
            refreshNews = dependencies.refreshNews,
            saveArticle = dependencies.saveArticle,
            preferencesRepository = dependencies.preferencesRepository,
        )
    }
    val articles by viewModel.feed.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val scrollToTopSignal by viewModel.scrollToTopSignal.collectAsState()
    val loadError by viewModel.loadError.collectAsState()
    val refreshMessage by viewModel.refreshMessage.collectAsState()
    val selectedTopic by viewModel.selectedTopic.collectAsState()
    val topicLabels by viewModel.topicLabels.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshIfStale()
    }

    LaunchedEffect(refreshMessage) {
        if (refreshMessage != null) {
            delay(3_500)
            viewModel.clearRefreshMessage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FeedCanvas),
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                refreshMessage?.let { message ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = FeedTapBar,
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
                    topics = topicLabels,
                    selectedTopic = selectedTopic,
                    onTopicSelected = viewModel::selectTopic,
                    expandedLayout = expandedLayout,
                )

                when {
                    isLoading && articles.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = FeedAccent)
                        }
                    }
                    articles.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Text(
                                    text = when {
                                        loadError -> "Can't reach the news server.\nCheck your connection."
                                        selectedTopic != "My Feed" ->
                                            "No stories in $selectedTopic right now.\nTry another topic or pull down to refresh."
                                        else -> "No stories match your controls.\nPull down to refresh."
                                    },
                                    style = MaterialTheme.typography.bodyLarge.copy(color = FeedTopicMuted),
                                    textAlign = TextAlign.Center,
                                )
                                if (loadError) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(onClick = viewModel::refresh) {
                                        Icon(
                                            Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val pagerState = rememberPagerState(pageCount = { articles.size + 1 })
                        val lastPage = articles.size

                        LaunchedEffect(scrollToTopSignal, articles.firstOrNull()?.id, articles.size, selectedTopic) {
                            when {
                                articles.isEmpty() -> Unit
                                pagerState.currentPage > lastPage -> pagerState.scrollToPage(lastPage)
                                scrollToTopSignal > 0 -> pagerState.scrollToPage(0)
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
                                        topicLabels = topicLabels.filter { it != "My Feed" && it != selectedTopic },
                                        onTopicSelected = { topic ->
                                            viewModel.selectTopic(topic)
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                    )
                                }
                                else -> {
                                    val article = articles.getOrNull(page) ?: articles.last()
                                    InshortsArticleCard(
                                        article = article,
                                        imageModel = article.heroImageModel(dependencies.apiBaseUrl),
                                        onOpen = { onOpenArticle(article.originalUrl) },
                                        onSavedChange = { saved -> viewModel.setSaved(article.id, saved) },
                                        onShare = { shareArticle(url = article.originalUrl, title = article.headline) },
                                        expandedLayout = expandedLayout,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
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
    modifier: Modifier = Modifier,
    expandedLayout: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(FeedCanvas)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        topics.forEach { topic ->
            val selected = topic == selectedTopic
            Text(
                text = topic,
                modifier = Modifier
                    .semantics { role = Role.Button }
                    .clickable { onTopicSelected(topic) }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) FeedAccent else FeedTopicMuted,
                    fontSize = if (expandedLayout) {
                        if (selected) 20.sp else 18.sp
                    } else {
                        if (selected) 15.sp else 14.sp
                    },
                ),
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllCaughtUpCard(
    onRefresh: () -> Unit,
    topicLabels: List<String>,
    onTopicSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = FeedCardSurface),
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
                    color = FeedCardInk,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "You've read all the latest updates. Pull down or tap below for fresh stories.",
                style = MaterialTheme.typography.bodyLarge.copy(color = FeedCardMuted),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(onClick = onRefresh) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refresh feed")
            }

            if (topicLabels.isNotEmpty()) {
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "Explore more topics",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = FeedCardMuted,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    topicLabels.take(8).forEach { topic ->
                        Surface(
                            modifier = Modifier
                                .semantics { role = Role.Button }
                                .clickable { onTopicSelected(topic) },
                            shape = RoundedCornerShape(999.dp),
                            color = FeedAccent.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = topic,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = FeedAccent,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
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
    expandedLayout: Boolean = false,
) {
    val headlineSize = if (expandedLayout) 30.sp else 20.sp
    val headlineLineHeight = if (expandedLayout) 38.sp else 26.sp
    val bodySize = if (expandedLayout) 23.sp else 16.sp
    val bodyLineHeight = if (expandedLayout) 35.sp else 25.sp
    val metaSize = if (expandedLayout) 16.sp else 12.sp

    // Dim read articles so unread ones stand out.
    val cardAlpha = if (article.isRead) 0.58f else 1f

    Card(
        modifier = modifier
            .fillMaxSize()
            .alpha(cardAlpha)
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = FeedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArticleHeroImage(
                imageModel = imageModel,
                headline = article.headline,
                categoryLabel = article.category.displayName,
                publisherLabel = article.publisher.name,
                isSaved = article.isSaved,
                onSavedChange = onSavedChange,
                onShare = onShare,
                imageContentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (expandedLayout) 0.62f else 0.5f),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(
                    text = article.headline,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = headlineSize,
                        lineHeight = headlineLineHeight,
                        color = FeedCardInk,
                    ),
                    maxLines = if (expandedLayout) 5 else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = article.feedBodyText(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = bodySize,
                        lineHeight = bodyLineHeight,
                        color = FeedCardMuted,
                    ),
                    maxLines = if (expandedLayout) 14 else 11,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(10.dp))
                // Footer: time | publisher | reading time
                Text(
                    text = buildString {
                        append(article.relativePublishedTime())
                        append("  |  ")
                        append(article.publisher.name)
                        if (article.readingTimeMinutes > 0) {
                            append("  ·  ")
                            append("${article.readingTimeMinutes} min read")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = FeedCardMuted,
                        fontSize = metaSize,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TapToReadBar(onClick = onOpen)
        }
    }
}

/**
 * Returns the article body text for the feed card.
 * Shows the real summary honestly — no padding filler.
 */
private fun Article.feedBodyText(): String {
    val cleanedSummary = summary
        .replace(Regex("\\s+"), " ")
        .trim()

    if (cleanedSummary.isNotBlank()) {
        return cleanedSummary.ensureSentenceEnding()
    }

    // Only when there is genuinely no summary (metadata-only articles) show a short honest note.
    return "Tap below to read the full story at ${publisher.name}."
}

private fun String.ensureSentenceEnding(): String =
    if (lastOrNull() in setOf('.', '!', '?')) this else "$this."

@Composable
private fun ArticleHeroImage(
    imageModel: String?,
    headline: String,
    categoryLabel: String,
    publisherLabel: String,
    isSaved: Boolean,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    imageContentScale: ContentScale,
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
                contentScale = imageContentScale,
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
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(FeedCardSurface)
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "News",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = FeedCardInk,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onSavedChange(!isSaved) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove bookmark" else "Bookmark article",
                        tint = FeedCardInk,
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share article",
                        tint = FeedCardInk,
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
                    color = FeedCardMuted,
                    fontWeight = FontWeight.Bold,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = FeedCardMuted.copy(alpha = 0.85f),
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
            .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
            .background(FeedTapBar)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Tap to read more",
            style = MaterialTheme.typography.titleMedium.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

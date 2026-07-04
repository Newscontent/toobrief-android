package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.ui.theme.FeedAccent
import com.prod.contentnews.ui.theme.FeedCanvas
import com.prod.contentnews.ui.theme.FeedCardInk
import com.prod.contentnews.ui.theme.FeedCardMuted
import com.prod.contentnews.ui.theme.FeedCardSurface
import com.prod.contentnews.ui.theme.FeedTapBar
import com.prod.contentnews.ui.theme.FeedTopicMuted
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.relativePublishedTime
import kotlinx.coroutines.delay
import kotlin.math.min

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
                    topics = feedTopicLabels,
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
                                style = MaterialTheme.typography.bodyLarge.copy(color = FeedTopicMuted),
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
                                        onShare = { uriHandler.openUri(article.originalUrl) },
                                        expandedLayout = expandedLayout,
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
                modifier = Modifier.clickable { onTopicSelected(topic) },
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

@Composable
private fun AllCaughtUpCard(
    onRefresh: () -> Unit,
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
                text = "You have read all the latest updates. Pull down or tap below when you want fresh stories.",
                style = MaterialTheme.typography.bodyLarge.copy(color = FeedCardMuted),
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
    expandedLayout: Boolean = false,
) {
    val headlineSize = if (expandedLayout) 30.sp else 20.sp
    val headlineLineHeight = if (expandedLayout) 38.sp else 26.sp
    val bodySize = if (expandedLayout) 23.sp else 16.sp
    val bodyLineHeight = if (expandedLayout) 35.sp else 25.sp
    val metaSize = if (expandedLayout) 16.sp else 12.sp

    Card(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = FeedCardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val maxImageHeight = maxHeight * if (expandedLayout) {
                FEED_IMAGE_MAX_HEIGHT_FRACTION_TABLET
            } else {
                FEED_IMAGE_MAX_HEIGHT_FRACTION_PHONE
            }

            Column(modifier = Modifier.fillMaxSize()) {
                ArticleHeroImage(
                    imageModel = imageModel,
                    headline = article.headline,
                    categoryLabel = article.category.displayName,
                    publisherLabel = article.publisher.name,
                    maxImageHeight = maxImageHeight,
                    modifier = Modifier.fillMaxWidth(),
                )
                FeedCardActionBar(
                    isSaved = article.isSaved,
                    onSavedChange = onSavedChange,
                    onShare = onShare,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = article.headline,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = headlineSize,
                            lineHeight = headlineLineHeight,
                            color = FeedCardInk,
                        ),
                        maxLines = if (expandedLayout) 4 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(if (expandedLayout) 10.dp else 8.dp))
                    Text(
                        text = article.feedBodyText(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            color = FeedCardMuted,
                        ),
                        maxLines = if (expandedLayout) 12 else 8,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = buildString {
                            append(article.relativePublishedTime())
                            append("  |  ")
                            append(article.publisher.name)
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
}

private fun Article.feedBodyText(): String {
    val cleanedSummary = summary
        .replace(Regex("\\s+"), " ")
        .trim()

    if (cleanedSummary.length >= FULL_FEED_COPY_TARGET_CHARS) {
        return cleanedSummary
    }

    val lead = if (cleanedSummary.isNotBlank()) {
        cleanedSummary.ensureSentenceEnding()
    } else {
        "This update is from ${publisher.name} in ${category.displayName}."
    }

    return buildString {
        append(lead)
        append(" This is a ${category.displayName} story reported by ${publisher.name}, ")
        append("with the key update shown here first so you can understand the news quickly while swiping. ")
        append("For the complete report, including full background, quotes, images, updates, and publisher context, ")
        append("tap below to open the original story from ${publisher.name}.")
    }.fillReadingSpace()
}

private fun String.ensureSentenceEnding(): String =
    if (lastOrNull() in setOf('.', '!', '?')) this else "$this."

private fun String.fillReadingSpace(): String {
    if (length >= FULL_FEED_COPY_TARGET_CHARS) return this
    return buildString {
        append(this@fillReadingSpace)
        append(" We keep this brief focused on the verified source instead of adding unconfirmed claims, ")
        append("so the next tap takes you directly to the complete article for every remaining detail.")
    }
}

private const val FULL_FEED_COPY_TARGET_CHARS = 520
private const val FEED_IMAGE_FALLBACK_ASPECT_RATIO = 16f / 9f
private const val FEED_IMAGE_MAX_HEIGHT_FRACTION_PHONE = 0.48f
private const val FEED_IMAGE_MAX_HEIGHT_FRACTION_TABLET = 0.56f

@Composable
private fun ArticleHeroImage(
    imageModel: String?,
    headline: String,
    categoryLabel: String,
    publisherLabel: String,
    maxImageHeight: Dp,
    modifier: Modifier = Modifier,
) {
    var aspectRatio by remember(imageModel) { mutableFloatStateOf(FEED_IMAGE_FALLBACK_ASPECT_RATIO) }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
    ) {
        val naturalHeight = maxWidth / aspectRatio
        val isHeightCapped = naturalHeight > maxImageHeight
        val imageHeight = min(naturalHeight, maxImageHeight)
        val contentScale = if (isHeightCapped) ContentScale.Fit else ContentScale.FillWidth

        if (imageModel.isNullOrBlank()) {
            CategoryImagePlaceholder(
                categoryLabel = categoryLabel,
                publisherLabel = publisherLabel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(imageHeight),
            )
        } else {
            val painter = rememberAsyncImagePainter(
                model = imageModel,
                onState = { state ->
                    if (state is AsyncImagePainter.State.Success) {
                        val width = state.result.image.width
                        val height = state.result.image.height
                        if (width > 0 && height > 0) {
                            aspectRatio = width.toFloat() / height.toFloat()
                        }
                    }
                },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(imageHeight)
                    .background(Color(0xFFE8EDF2)),
                contentAlignment = Alignment.Center,
            ) {
                when (painter.state) {
                    is AsyncImagePainter.State.Loading -> {
                        CircularProgressIndicator(color = FeedAccent)
                    }
                    is AsyncImagePainter.State.Error -> {
                        CategoryImagePlaceholder(
                            categoryLabel = categoryLabel,
                            publisherLabel = publisherLabel,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> {
                        Image(
                            painter = painter,
                            contentDescription = headline,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = contentScale,
                            alignment = Alignment.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedCardActionBar(
    isSaved: Boolean,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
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
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isSaved) "Saved" else "Save",
                    tint = FeedCardInk,
                )
            }
            IconButton(
                onClick = onShare,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Share",
                    tint = FeedCardInk,
                )
            }
        }
    }
}

@Composable
private fun CategoryImagePlaceholder(
    categoryLabel: String,
    publisherLabel: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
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

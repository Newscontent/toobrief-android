package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.SafeExternalUrl
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.postcardBriefText
import com.prod.contentnews.util.relativePublishedTime
import com.prod.contentnews.util.toFeedHeadlineDisplay

/** A quiet related-story row beneath the brief. */
@Composable
fun RelatedBriefsStrip(
    preview: Article?,
    thumbUrls: List<String>,
    onOpen: () -> Unit,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
    title: String = "Related briefs",
    fallbackSubtitle: String = "Same story, other angles",
    showExcerpt: Boolean = true,
) {
    if (preview == null && thumbUrls.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, ink.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                thumbUrls.take(2).forEach { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.15f)),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = ink.copy(alpha = 0.62f),
                        fontSize = 10.sp,
                        letterSpacing = 0.5.sp,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = preview?.headline?.toFeedHeadlineDisplay() ?: fallbackSubtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = ink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
        val previewBrief = preview?.postcardBriefText()?.takeIf { showExcerpt && it.isNotBlank() }
        if (previewBrief != null) {
            Text(
                text = previewBrief,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = ink.copy(alpha = 0.76f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                ),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
fun RelatedStoriesDeck(
    articles: List<Article>,
    apiBaseUrl: String,
    onDismiss: () -> Unit,
    onOpenBrief: (String) -> Unit,
    ink: Color = Color.White,
    accent: Color,
    cardSurface: Color = com.prod.contentnews.ui.theme.FeedCardSurfaceDark,
    scrim: Color = Color(0xE6140F10),
    deckTitle: String = "Related Stories",
) {
    if (articles.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { articles.size })
    val uriHandler = LocalUriHandler.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrim),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 20.dp, bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MORE ON THIS STORY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                            ),
                        )
                        Text(
                            text = deckTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = ink,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = ink,
                        )
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    key = { page -> articles[page].id },
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    pageSpacing = 10.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) { page ->
                    val article = articles[page]
                    val originalUrl = SafeExternalUrl.sanitizeBrowsable(article.originalUrl)
                    RelatedStoryPostcard(
                        article = article,
                        indexLabel = "${page + 1} / ${articles.size}",
                        apiBaseUrl = apiBaseUrl,
                        ink = ink,
                        accent = accent,
                        cardSurface = cardSurface,
                        onOpenBrief = { onOpenBrief(article.id) },
                        onReadOriginal = originalUrl?.let { url -> { uriHandler.openUri(url) } },
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (articles.size > 1) "Swipe for another angle" else "One related brief",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = ink.copy(alpha = 0.72f),
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        articles.take(8).indices.forEach { index ->
                            Box(
                                modifier = Modifier
                                    .width(if (pagerState.currentPage == index) 18.dp else 6.dp)
                                    .height(6.dp)
                                    .background(
                                        if (pagerState.currentPage == index) accent else ink.copy(alpha = 0.32f),
                                        RoundedCornerShape(6.dp),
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
private fun RelatedStoryPostcard(
    article: Article,
    indexLabel: String,
    apiBaseUrl: String,
    ink: Color,
    accent: Color,
    cardSurface: Color,
    onOpenBrief: () -> Unit,
    onReadOriginal: (() -> Unit)?,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        shape = RoundedCornerShape(20.dp),
        color = cardSurface,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.38f),
            ) {
                AsyncImage(
                    model = article.heroImageModel(apiBaseUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    text = indexLabel,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White),
                )
                Text(
                    text = article.category.displayName.uppercase(),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                    ),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(
                    text = "ANOTHER ANGLE  ·  $indexLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                    ),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = article.headline.toFeedHeadlineDisplay(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${article.publisher.name} · ${article.relativePublishedTime()}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = ink.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = article.postcardBriefText(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = ink.copy(alpha = 0.9f),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        ),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenBrief,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Open full brief", fontWeight = FontWeight.SemiBold)
                }
                if (onReadOriginal != null) {
                    Text(
                        text = "Read original source ↗",
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .align(Alignment.CenterHorizontally)
                            .clickable(onClick = onReadOriginal),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = accent,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

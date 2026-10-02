package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import com.prod.contentnews.util.feedBodyText
import com.prod.contentnews.util.heroImageModel
import com.prod.contentnews.util.relativePublishedTime
import com.prod.contentnews.util.toFeedHeadlineDisplay

/**
 * Compact bottom entry to Related Stories — TooBrief original (teal paper strip).
 */
@Composable
fun RelatedBriefsStrip(
    preview: Article?,
    thumbUrls: List<String>,
    onOpen: () -> Unit,
    ink: Color,
    accent: Color,
    surface: Color,
    modifier: Modifier = Modifier,
    title: String = "Related briefs",
    fallbackSubtitle: String = "Same story, other angles",
) {
    if (preview == null && thumbUrls.isEmpty()) return
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
        color = surface.copy(alpha = surface.alpha.coerceIn(0.22f, 0.48f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                thumbUrls.take(3).forEach { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.15f)),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                    ),
                )
                Text(
                    text = preview?.headline?.toFeedHeadlineDisplay()
                        ?: fallbackSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = ink,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                    ),
                    maxLines = 1,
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
    cardSurface: Color = Color(0xFF12181F),
    scrim: Color = Color(0xE612181F),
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
                .background(scrim)
                .clickable(onClick = onDismiss),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 28.dp, bottom = 20.dp)
                    .clickable(enabled = false, onClick = {}),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = deckTitle,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = ink,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                        ),
                    )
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
                    contentPadding = PaddingValues(horizontal = 28.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { page ->
                    val article = articles[page]
                    RelatedStoryPostcard(
                        article = article,
                        indexLabel = "${page + 1} / ${articles.size}",
                        apiBaseUrl = apiBaseUrl,
                        ink = ink,
                        accent = accent,
                        cardSurface = cardSurface,
                        onOpenBrief = { onOpenBrief(article.id) },
                        onReadOriginal = {
                            SafeExternalUrl.sanitizeBrowsable(article.originalUrl)?.let { url ->
                                uriHandler.openUri(url)
                            }
                        },
                    )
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
    onReadOriginal: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f),
        shape = RoundedCornerShape(20.dp),
        color = cardSurface,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f),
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
                    .weight(0.58f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = article.headline.toFeedHeadlineDisplay(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${article.publisher.name} · ${article.relativePublishedTime()}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = ink.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = article.feedBodyText(wordLimit = 55),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = ink.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    ),
                    maxLines = 7,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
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
                    Text("Open brief", fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = "Read original →",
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

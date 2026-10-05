package com.prod.contentnews.feature.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.feedAttributionLine
import com.prod.contentnews.util.feedBodyText
import com.prod.contentnews.util.toFeedHeadlineDisplay

/**
 * YouTube Shorts–style vertical clip: full-bleed video, overlay caption, tap mute.
 */
@Composable
fun VideoFeedPost(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    onOpen: () -> Unit,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var soundOn by remember(article.id) { mutableStateOf(false) }
    val latestOnOpen by rememberUpdatedState(onOpen)
    val pageAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
        label = "shortsPostSettle",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(pageAlpha)
            .background(Color.Black)
            .pointerInput(article.id) {
                detectTapGestures(
                    onDoubleTap = { latestOnOpen() },
                )
            },
    ) {
        ArticleHeroMedia(
            article = article,
            imageModel = imageModel,
            apiBaseUrl = apiBaseUrl,
            isActive = isActive,
            videoAutoplayEnabled = videoAutoplayEnabled,
            soundEnabled = soundOn,
            modifier = Modifier.fillMaxSize(),
        )

        // Bottom readability gradient (Shorts caption zone).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                ),
        )

        // Right-side Shorts actions.
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShortsActionButton(
                onClick = { soundOn = !soundOn },
                contentDescription = if (soundOn) "Mute" else "Unmute",
            ) {
                Icon(
                    imageVector = if (soundOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            ShortsActionButton(
                onClick = { onSavedChange(!article.isSaved) },
                contentDescription = if (article.isSaved) "Saved" else "Save",
            ) {
                Icon(
                    imageVector = if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            ShortsActionButton(
                onClick = onShare,
                contentDescription = "Share",
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Caption overlay — Shorts style.
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 72.dp, bottom = 18.dp)
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
                .clickable(onClick = latestOnOpen),
        ) {
            Text(
                text = article.publisher.name,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = article.headline.toFeedHeadlineDisplay(),
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                ),
            )
            val caption = article.feedBodyText().takeIf {
                it.isNotBlank() && !it.equals("Brief updating…", ignoreCase = true)
            }
            if (!caption.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = article.feedAttributionLine(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap caption for full brief",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 10.sp,
                ),
            )
        }
    }
}

@Composable
private fun ShortsActionButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f), CircleShape),
    ) {
        content()
    }
}

package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.sanitizeNewsText

/** Short-form video controls sit over the video, leaving the app navigation in place. */
@Composable
fun VideoFeedPost(
    article: Article,
    imageModel: String?,
    apiBaseUrl: String,
    isActive: Boolean,
    videoAutoplayEnabled: Boolean,
    soundOn: Boolean,
    onSoundChange: (Boolean) -> Unit,
    session: FeedVideoSession?,
    onOpen: () -> Unit,
    onNext: () -> Unit,
    onSavedChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(Color.Black)) {
        CompositionLocalProvider(
            LocalFeedVideoSession provides session,
            LocalVideoPlaybackActive provides (isActive && videoAutoplayEnabled),
        ) {
            ArticleHeroMedia(
                article = article, imageModel = imageModel, apiBaseUrl = apiBaseUrl,
                isActive = isActive, videoAutoplayEnabled = videoAutoplayEnabled,
                soundEnabled = soundOn, modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.9f)),
                    ),
                ),
        )

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 82.dp, bottom = 18.dp),
        ) {
            Text(
                article.publisher.name.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                article.headline.sanitizeNewsText(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = onOpen,
                modifier = Modifier.heightIn(min = 44.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.textButtonColors(containerColor = Color.White.copy(alpha = 0.18f)),
            ) {
                Text("Details", color = Color.White)
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VideoAction(
                icon = if (soundOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                label = if (soundOn) "Sound" else "Muted",
                description = if (soundOn) "Mute video" else "Unmute video",
                onClick = { onSoundChange(!soundOn) },
            )
            VideoAction(
                icon = if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                label = if (article.isSaved) "Saved" else "Save",
                description = if (article.isSaved) "Unsave video" else "Save video",
                onClick = { onSavedChange(!article.isSaved) },
            )
            VideoAction(
                icon = Icons.Outlined.Share,
                label = "Share",
                description = "Share video",
                onClick = onShare,
            )
            VideoAction(
                icon = Icons.Filled.KeyboardArrowDown,
                label = "Next",
                description = "Next video",
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun VideoAction(
    icon: ImageVector,
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.42f)),
        ) {
            Icon(icon, contentDescription = description, tint = Color.White)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(12.dp))
    }
}

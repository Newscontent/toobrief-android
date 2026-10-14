package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.ui.theme.FeedCardSurfaceDark
import com.prod.contentnews.ui.theme.FeedCardInkDark
import com.prod.contentnews.ui.theme.FeedCardMutedDark
import com.prod.contentnews.ui.theme.SparkOceanDark
import com.prod.contentnews.util.sanitizeNewsText

/** The YouTube viewport stays unobstructed; all app controls are below it. */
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
    Column(modifier.fillMaxSize().background(Color.Black)) {
        CompositionLocalProvider(
            LocalFeedVideoSession provides session,
            LocalVideoPlaybackActive provides (isActive && videoAutoplayEnabled),
        ) {
            ArticleHeroMedia(
                article = article, imageModel = imageModel, apiBaseUrl = apiBaseUrl,
                isActive = isActive, videoAutoplayEnabled = videoAutoplayEnabled,
                soundEnabled = soundOn, modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
        Surface(color = FeedCardSurfaceDark) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    article.publisher.name.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SparkOceanDark,
                    maxLines = 1,
                )
                Text(
                    article.headline.sanitizeNewsText(),
                    style = MaterialTheme.typography.titleSmall,
                    color = FeedCardInkDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // This strip also gives a reliable swipe surface outside native player controls.
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Read brief", color = SparkOceanDark)
                    }
                    IconButton(onClick = { onSoundChange(!soundOn) }, modifier = Modifier.size(48.dp)) {
                        Icon(if (soundOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = if (soundOn) "Mute video" else "Unmute video", tint = FeedCardMutedDark)
                    }
                    IconButton(onClick = { onSavedChange(!article.isSaved) }, modifier = Modifier.size(48.dp)) {
                        Icon(if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (article.isSaved) "Unsave video" else "Save video",
                            tint = if (article.isSaved) SparkOceanDark else FeedCardMutedDark)
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share video", tint = FeedCardMutedDark)
                    }
                    TextButton(onClick = onNext, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Next", color = SparkOceanDark)
                    }
                }
            }
        }
    }
}

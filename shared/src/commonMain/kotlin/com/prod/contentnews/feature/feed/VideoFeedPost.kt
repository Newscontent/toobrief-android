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
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.model.Article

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
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text(article.publisher.name, style = MaterialTheme.typography.labelMedium)
                // This strip also gives a reliable swipe surface outside native player controls.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { Text("Details") }
                    IconButton(onClick = { onSoundChange(!soundOn) }, modifier = Modifier.size(48.dp)) {
                        Icon(if (soundOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = if (soundOn) "Mute video" else "Unmute video")
                    }
                    IconButton(onClick = { onSavedChange(!article.isSaved) }, modifier = Modifier.size(48.dp)) {
                        Icon(if (article.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, contentDescription = if (article.isSaved) "Unsave video" else "Save video")
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share video")
                    }
                    TextButton(onClick = onNext, modifier = Modifier.heightIn(min = 48.dp)) { Text("Next") }
                }
            }
        }
    }
}

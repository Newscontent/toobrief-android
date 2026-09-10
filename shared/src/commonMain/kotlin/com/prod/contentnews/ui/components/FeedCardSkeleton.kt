package com.prod.contentnews.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.ui.theme.relativeLuminance

@Composable
fun FeedCardSkeleton(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "feed_skeleton")
    val shimmerX by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_x",
    )
    val dark = MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f
    val base = if (dark) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    }
    val highlight = if (dark) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shimmerX - 200f, 0f),
        end = Offset(shimmerX, 400f),
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(feedCanvasColor()),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val heroHeight = (maxHeight * if (maxHeight < 480.dp) 0.28f else 0.38f).coerceIn(72.dp, 360.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(Dimens.CardRadius))
                    .background(feedCardSurfaceColor()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
                        .background(brush),
                )
                Box(
                    modifier = Modifier.fillMaxWidth().height(Dimens.MinTouch)
                        .padding(horizontal = Dimens.CardPadding, vertical = 16.dp),
                ) {
                    SkeletonBar(brush = brush, modifier = Modifier.fillMaxWidth(0.3f).height(16.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.CardPadding, vertical = 14.dp),
                ) {
                    SkeletonBar(brush = brush, modifier = Modifier.fillMaxWidth().height(22.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeletonBar(brush = brush, modifier = Modifier.fillMaxWidth(0.92f).height(14.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    SkeletonBar(brush = brush, modifier = Modifier.fillMaxWidth(0.85f).height(14.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    SkeletonBar(brush = brush, modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
                    Spacer(modifier = Modifier.weight(1f))
                    SkeletonBar(brush = brush, modifier = Modifier.fillMaxWidth(0.45f).height(12.dp))
                }
                Box(modifier = Modifier.fillMaxWidth().height(64.dp).background(base))
            }
        }
    }
}

@Composable
private fun SkeletonBar(
    brush: Brush,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(brush),
    )
}

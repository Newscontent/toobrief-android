package com.prod.contentnews.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.ui.theme.TobMarkRed
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.sparkRewardColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Launcher / splash mark red — matches mipmap ic_launcher background. */
private val TooBriefLogoRed = TobMarkRed

/**
 * Spark Startup Ignition: TOB tile charges (scale), wordmark rises, Charge→Citron progress.
 */
@Composable
fun StartupLoadingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    durationMillis: Long = 1_000,
) {
    val progress = remember { Animatable(0f) }
    val logoRise = remember { Animatable(18f) }
    val logoAlpha = remember { Animatable(0f) }
    val markScale = remember { Animatable(0.82f) }
    val cappedDuration = durationMillis.coerceIn(800L, 1_200L)
    val canvas = feedCanvasColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    val citron = sparkRewardColor()

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoRise.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            markScale.animateTo(1.06f, tween(380, easing = FastOutSlowInEasing))
            markScale.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = cappedDuration.toInt(),
                easing = FastOutSlowInEasing,
            ),
        )
        delay(80)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvas),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    alpha = logoAlpha.value
                    translationY = logoRise.value
                },
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = markScale.value
                    scaleY = markScale.value
                },
            ) {
                TooBriefMark()
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "TooBrief",
                color = ink,
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Brief. Clear. Local.",
                color = muted,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(28.dp))
            IgnitionProgress(
                progress = progress.value,
                accent = accent,
                tip = citron,
                track = muted.copy(alpha = 0.22f),
                modifier = Modifier
                    .width(160.dp)
                    .height(3.dp),
            )
        }
    }
}

/** Matches the Play/home launcher mark: red tile + white TOB. */
@Composable
private fun TooBriefMark() {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TooBriefLogoRed),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "TOB",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
private fun IgnitionProgress(
    progress: Float,
    accent: Color,
    tip: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(track),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillWidth = size.width * clamped
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(accent, tip),
                        startX = 0f,
                        endX = size.width,
                    ),
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
                // Citron tip spark at the leading edge near completion
                if (clamped > 0.85f) {
                    drawCircle(
                        color = tip.copy(alpha = ((clamped - 0.85f) / 0.15f).coerceIn(0f, 1f)),
                        radius = size.height * 1.8f,
                        center = Offset(fillWidth.coerceAtMost(size.width), size.height / 2f),
                    )
                }
            }
        }
    }
}

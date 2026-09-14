package com.prod.contentnews.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Spark System micro-rewards — constructive dopamine (mastery), not confetti spam.
 * Skip burst animation when [reduceMotion] is true; color state still applies.
 */

@Composable
fun BriefSparkBurst(
    active: Boolean,
    modifier: Modifier = Modifier,
    color: Color = sparkRewardColor(),
    size: Dp = 28.dp,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    var playToken by remember { mutableStateOf(0) }
    var wasActive by remember { mutableStateOf(active) }
    LaunchedEffect(active) {
        if (active && !wasActive) playToken++
        wasActive = active
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(playToken) {
        if (playToken == 0 || reduceMotion) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
        progress.snapTo(0f)
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (progress.value > 0.01f) {
            Canvas(modifier = Modifier.size(size)) {
                val t = progress.value
                val radius = size.toPx() * (0.35f + 0.55f * t)
                val alpha = (1f - t).coerceIn(0f, 1f) * 0.85f
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                // Tiny radial sparks
                val sparkLen = size.toPx() * 0.22f * t
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                listOf(0f, 72f, 144f, 216f, 288f).forEach { deg ->
                    val rad = Math.toRadians(deg.toDouble())
                    val dx = kotlin.math.cos(rad).toFloat()
                    val dy = kotlin.math.sin(rad).toFloat()
                    drawLine(
                        color = color.copy(alpha = alpha),
                        start = Offset(cx + dx * radius * 0.55f, cy + dy * radius * 0.55f),
                        end = Offset(cx + dx * (radius * 0.55f + sparkLen), cy + dy * (radius * 0.55f + sparkLen)),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }
            }
        }
        content()
    }
}

@Composable
fun SavePulseRing(
    saved: Boolean,
    modifier: Modifier = Modifier,
    ringColor: Color = feedAccentColor(),
    size: Dp = 40.dp,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    var playToken by remember { mutableStateOf(0) }
    var wasSaved by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) {
        if (saved && !wasSaved) playToken++
        wasSaved = saved
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(playToken) {
        if (playToken == 0 || reduceMotion) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        progress.snapTo(0f)
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (progress.value > 0.01f) {
            Canvas(modifier = Modifier.size(size)) {
                val t = progress.value
                val radius = size.toPx() * (0.25f + 0.5f * t)
                drawCircle(
                    color = ringColor.copy(alpha = (1f - t) * 0.55f),
                    radius = radius,
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        content()
    }
}

/** Goal-gradient ease: progress appears to accelerate near the end (8–10 of 10). */
fun emberProgressVisual(raw: Float): Float {
    val t = raw.coerceIn(0f, 1f)
    val smooth = t * t * (3f - 2f * t)
    return if (t < 0.7f) 0.55f * t + 0.45f * smooth else smooth
}

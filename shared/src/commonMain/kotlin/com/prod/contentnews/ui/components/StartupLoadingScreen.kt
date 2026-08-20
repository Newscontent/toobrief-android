package com.prod.contentnews.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.ui.theme.BrandRed
import com.prod.contentnews.ui.theme.FeedTapBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SplashInk = Color(0xFF0B1520)
private val SplashInkLift = Color(0xFF132433)
private val SoftGlow = Color(0x330F766E)

/**
 * Cold-start splash with a liquid-fill “signal” loading button —
 * brand pulse + orbiting dots + ink fill progress.
 */
@Composable
fun StartupLoadingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    durationMillis: Long = 2_200,
) {
    val progress = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val buttonAlpha = remember { Animatable(0f) }
    val infinite = rememberInfiniteTransition(label = "startup")
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val orbit by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit",
    )
    val shimmer by infinite.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer",
    )

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }
        delay(180)
        launch {
            buttonAlpha.animateTo(1f, tween(420))
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = (durationMillis - 280).toInt().coerceAtLeast(800),
                easing = FastOutSlowInEasing,
            ),
        )
        delay(180)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SplashInk, SplashInkLift, SplashInk),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.38f
            drawCircle(color = SoftGlow, radius = size.minDimension * 0.28f * pulse, center = Offset(cx, cy))
            drawCircle(color = SoftGlow.copy(alpha = 0.18f), radius = size.minDimension * 0.42f, center = Offset(cx, cy))
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    alpha = logoAlpha.value
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                },
        ) {
            BrandMark(
                pulse = pulse,
                orbitDegrees = orbit,
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "EyeNewz",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "signal loading",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.sp,
            )
            Spacer(modifier = Modifier.height(40.dp))
            SignalLoadingButton(
                progress = progress.value,
                shimmer = shimmer,
                modifier = Modifier
                    .graphicsLayer { alpha = buttonAlpha.value }
                    .width(220.dp)
                    .height(54.dp),
            )
        }
    }
}

@Composable
private fun BrandMark(
    pulse: Float,
    orbitDegrees: Float,
) {
    Box(
        modifier = Modifier.size(108.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val ringRadius = size.minDimension * 0.42f
            drawCircle(
                color = BrandRed.copy(alpha = 0.35f),
                radius = ringRadius * pulse,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = BrandRed.copy(alpha = 0.18f),
                radius = ringRadius * 0.72f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx()),
            )
            val orbitRad = ringRadius * 0.88f
            for (i in 0 until 3) {
                val angle = (orbitDegrees + i * 120.0) / 180.0 * PI
                val x = cx + orbitRad * cos(angle).toFloat()
                val y = cy + orbitRad * sin(angle).toFloat()
                drawCircle(
                    color = if (i == 0) BrandRed else Color.White.copy(alpha = 0.85f),
                    radius = 4.5.dp.toPx(),
                    center = Offset(x, y),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(64.dp)
                .scale(pulse)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(BrandRed, Color(0xFF2DD4BF)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(34.dp)) {
                val stroke = 3.2.dp.toPx()
                drawCircle(
                    color = Color.White,
                    radius = size.minDimension * 0.38f,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawCircle(
                    color = Color.White,
                    radius = size.minDimension * 0.14f,
                )
            }
        }
    }
}

@Composable
private fun SignalLoadingButton(
    progress: Float,
    shimmer: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val label = when {
        clamped < 0.28f -> "Waking feed"
        clamped < 0.62f -> "Tuning signal"
        clamped < 0.92f -> "Almost there"
        else -> "Ready"
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(FeedTapBar.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillWidth = size.width * clamped
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(BrandRed, Color(0xFF14B8A6), BrandRed),
                    ),
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                )
                val shimmerX = size.width * shimmer
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.45f to Color.White.copy(alpha = 0.22f),
                            0.55f to Color.White.copy(alpha = 0.22f),
                            1f to Color.Transparent,
                        ),
                        startX = shimmerX - 60f,
                        endX = shimmerX + 60f,
                    ),
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                )
            }
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f),
                style = Stroke(width = 1.4.dp.toPx()),
                cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
            )
        }

        Text(
            text = label,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = 0.4.sp,
        )
    }
}

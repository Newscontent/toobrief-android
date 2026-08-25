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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.ui.theme.BrandRed
import com.prod.contentnews.ui.theme.FeedCanvasDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SplashInk = FeedCanvasDark
private val SplashInkLift = Color(0xFF132433)

/**
 * Brand entrance: EyeNewz wordmark fade+rise + thin teal progress.
 * Caps around 800–1200ms so cold start never feels stuck.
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
    val cappedDuration = durationMillis.coerceIn(800L, 1_200L)

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoRise.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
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
            .background(
                Brush.verticalGradient(
                    colors = listOf(SplashInk, SplashInkLift, SplashInk),
                ),
            ),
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
            TealEMark()
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "EyeNewz",
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            )
            Spacer(modifier = Modifier.height(28.dp))
            ThinTealProgress(
                progress = progress.value,
                modifier = Modifier
                    .width(160.dp)
                    .height(3.dp),
            )
        }
    }
}

@Composable
private fun TealEMark() {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(BrandRed),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "e",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ThinTealProgress(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.14f)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillWidth = size.width * clamped
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = BrandRed,
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
            }
        }
    }
}

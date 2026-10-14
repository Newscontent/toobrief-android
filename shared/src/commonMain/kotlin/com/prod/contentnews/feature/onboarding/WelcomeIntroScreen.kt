package com.prod.contentnews.feature.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.prod.contentnews.shared.generated.resources.Res
import com.prod.contentnews.shared.generated.resources.onboarding_editorial_1
import com.prod.contentnews.shared.generated.resources.onboarding_editorial_2
import com.prod.contentnews.ui.components.TobMark
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.SparkOcean
import com.prod.contentnews.ui.theme.FeedCanvasDark
import com.prod.contentnews.ui.theme.FeedCardMutedDark
import com.prod.contentnews.ui.theme.feedAccentColor
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val IntroBg = FeedCanvasDark
private val IntroMuted = FeedCardMutedDark
private val IntroPill = RoundedCornerShape(999.dp)

private data class WelcomePage(
    val image: DrawableResource,
    val title: String,
    val body: String,
    val cta: String,
)

/** Two original TooBrief intro pages — not a competitor clone. */
private val WelcomePages = listOf(
    WelcomePage(
        image = Res.drawable.onboarding_editorial_1,
        title = "News that fits in a minute",
        body = "TooBrief picks the stories that matter and turns them into clear, short briefs.",
        cta = "Next",
    ),
    WelcomePage(
        image = Res.drawable.onboarding_editorial_2,
        title = "Swipe up. Stay sharp.",
        body = "One story per screen. Swipe for the next brief — no clutter, no doomscroll chrome.",
        cta = "Get started",
    ),
)

@Composable
fun WelcomeIntroScreen(
    onFinished: () -> Unit,
    onRequestNotifications: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { WelcomePages.size })
    val scope = rememberCoroutineScope()
    val page = WelcomePages[pagerState.currentPage]
    val isLast = pagerState.currentPage == WelcomePages.lastIndex
    val accent = feedAccentColor()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IntroBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.ScreenHorizontal, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TobMark(size = 40.dp, cornerRadius = 10.dp)
                Text(
                    text = "TooBrief",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Skip",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(IntroPill)
                    .border(1.dp, Color.White.copy(alpha = 0.55f), IntroPill)
                    .clickable(onClick = onFinished)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { index ->
            val item = WelcomePages[index]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenHorizontal),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(item.image),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 12.dp)
                        .clip(RoundedCornerShape(Dimens.CardRadius)),
                    contentScale = ContentScale.Fit,
                )
                Text(
                    text = item.title,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = item.body,
                    color = IntroMuted,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.ScreenHorizontal)
                .padding(bottom = 20.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IntroPagerDots(
                count = WelcomePages.size,
                selected = pagerState.currentPage,
                accent = accent,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (isLast) {
                        onRequestNotifications?.invoke()
                        onFinished()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                shape = IntroPill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SparkOcean,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 128.dp),
            ) {
                Text(
                    text = page.cta,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun IntroPagerDots(
    count: Int,
    selected: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(if (active) 28.dp else 8.dp)
                    .clip(IntroPill)
                    .background(if (active) accent else Color.White.copy(alpha = 0.28f)),
            )
        }
    }
}

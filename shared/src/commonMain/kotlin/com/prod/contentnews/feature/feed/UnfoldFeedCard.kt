package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.prod.contentnews.core.model.SharePostcard
import com.prod.contentnews.core.model.UnfoldSlide
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.FeedCardSurfaceDark
import com.prod.contentnews.ui.theme.SparkOceanDark

/**
 * Multi-slide Unfold interstitial — horizontal swipe inside the vertical feed.
 */
@Composable
fun UnfoldFeedCard(
    postcard: SharePostcard,
    modifier: Modifier = Modifier,
    ink: Color = Color.White,
    accent: Color = SparkOceanDark,
    cardSurface: Color = FeedCardSurfaceDark,
) {
    val slides = postcard.slides
    if (slides.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { slides.size })

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(20.dp),
        color = cardSurface,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SIGNAL",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${pagerState.currentPage + 1} / ${slides.size}",
                    style = MaterialTheme.typography.labelSmall.copy(color = ink.copy(alpha = 0.7f)),
                )
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                UnfoldSlidePage(
                    slide = slides[page],
                    ink = ink,
                    accent = accent,
                    fallbackImage = postcard.imageUrl,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                slides.indices.forEach { index ->
                    val active = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .then(Modifier.width(if (active) 14.dp else 6.dp))
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (active) ink else ink.copy(alpha = 0.35f)),
                    )
                }
            }
            Text(
                text = "TooBrief",
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 14.dp),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = ink.copy(alpha = 0.55f),
                ),
            )
        }
    }
}

@Composable
private fun UnfoldSlidePage(
    slide: UnfoldSlide,
    ink: Color,
    accent: Color,
    fallbackImage: String,
) {
    val image = slide.imageUrl.ifBlank { fallbackImage }
    Box(modifier = Modifier.fillMaxSize()) {
        if (image.isNotBlank()) {
            AsyncImage(
                model = image,
                contentDescription = slide.headline,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.35f),
                                Color.Black.copy(alpha = 0.75f),
                            ),
                        ),
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF4A2A25), FeedCardSurfaceDark),
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp)
                .heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = slide.label.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                ),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = slide.headline.ifBlank { "Signal" },
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                ),
            )
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 12.dp)
                    .height(2.dp)
                    .fillMaxWidth(0.22f)
                    .background(ink.copy(alpha = 0.85f)),
            )
            Text(
                text = slide.body,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = ink.copy(alpha = 0.92f),
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                ),
            )
        }
    }
}

package com.prod.contentnews.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsCategory

enum class SignalPrefFilter { All, Boosted, Muted }

fun InterestCard.isBoosted(selectedLabels: Set<String>): Boolean = label in selectedLabels

fun InterestCard.isMuted(hiddenCategories: Set<NewsCategory>): Boolean =
    categories.isNotEmpty() && categories.all { it in hiddenCategories }

@Composable
fun SignalPrefFilterRow(
    selected: SignalPrefFilter,
    onSelected: (SignalPrefFilter) -> Unit,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SignalPrefFilter.entries.forEach { filter ->
            val active = filter == selected
            Text(
                text = filter.name,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = 1.dp,
                        color = if (active) accent else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(20.dp),
                    )
                    .background(if (active) accent.copy(alpha = 0.12f) else Color.Transparent)
                    .clickable { onSelected(filter) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                ),
            )
        }
    }
}

@Composable
fun SignalInterestRow(
    card: InterestCard,
    boosted: Boolean,
    muted: Boolean,
    accent: Color,
    onBoost: () -> Unit,
    onMute: () -> Unit,
) {
    SignalTopicRow(
        label = card.label,
        boosted = boosted,
        muted = muted,
        accent = accent,
        onBoost = onBoost,
        onMute = onMute,
    )
}

@Composable
fun SignalTopicRow(
    label: String,
    boosted: Boolean,
    muted: Boolean,
    accent: Color,
    onBoost: () -> Unit,
    onMute: () -> Unit,
    boostLabel: String = "Boost",
    muteLabel: String = "Mute",
    boostedStatus: String = "Boosted · more in Mix",
    mutedStatus: String = "Muted · less in Mix",
    neutralStatus: String = "Neutral",
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                ),
            )
            val status = when {
                muted -> mutedStatus
                boosted -> boostedStatus
                else -> neutralStatus
            }
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
        SignalActionChip(
            label = boostLabel,
            active = boosted && !muted,
            accent = accent,
            onClick = onBoost,
        )
        Spacer(modifier = Modifier.width(8.dp))
        SignalActionChip(
            label = muteLabel,
            active = muted,
            accent = MaterialTheme.colorScheme.error,
            onClick = onMute,
        )
    }
}

@Composable
private fun SignalActionChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent else accent.copy(alpha = 0.1f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge.copy(
            color = if (active) Color.White else accent,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
        ),
    )
}

fun filteredSignalCards(
    filter: SignalPrefFilter,
    selectedLabels: Set<String>,
    hiddenCategories: Set<NewsCategory>,
): List<InterestCard> {
    val cards = InterestCard.onboardingCards
    return when (filter) {
        SignalPrefFilter.All -> cards
        SignalPrefFilter.Boosted -> cards.filter { it.isBoosted(selectedLabels) && !it.isMuted(hiddenCategories) }
        SignalPrefFilter.Muted -> cards.filter { it.isMuted(hiddenCategories) }
    }
}

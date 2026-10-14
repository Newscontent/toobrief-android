package com.prod.contentnews.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCardInkColor

enum class PersonalizeVote {
    None,
    Interested,
    NotInterested,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizeFeedSheet(
    visible: Boolean,
    initialInterested: Set<String>,
    initialNotInterested: Set<String>,
    onDismiss: () -> Unit,
    onSave: (interested: Set<String>, notInterested: Set<String>) -> Unit,
    onSkip: () -> Unit,
    onSignInHint: (() -> Unit)? = null,
    showSignInHint: Boolean = false,
) {
    if (!visible) return
    val accent = feedAccentColor()
    val ink = feedCardInkColor()
    val votes = remember(visible, initialInterested, initialNotInterested) {
        mutableStateMapOf<String, PersonalizeVote>().apply {
            InterestCard.onboardingCards.forEach { card ->
                this[card.label] = when {
                    card.label in initialInterested -> PersonalizeVote.Interested
                    card.label in initialNotInterested -> PersonalizeVote.NotInterested
                    else -> PersonalizeVote.None
                }
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Personalize Your Feed",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    ),
                )
                TextButton(onClick = onSkip) {
                    Text("Skip", color = ink.copy(alpha = 0.65f))
                }
            }
            Text(
                text = "Tap 👍 or 👎 on topics. We’ll tune your feed on this device.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = ink.copy(alpha = 0.72f),
                    lineHeight = 22.sp,
                ),
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            InterestCard.onboardingCards.forEach { card ->
                if (card == InterestCard.Trending) return@forEach
                val vote = votes[card.label] ?: PersonalizeVote.None
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = card.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                        ),
                    )
                    VoteChip(
                        selected = vote == PersonalizeVote.Interested,
                        accent = accent,
                        onClick = {
                            votes[card.label] = if (vote == PersonalizeVote.Interested) {
                                PersonalizeVote.None
                            } else {
                                PersonalizeVote.Interested
                            }
                        },
                        icon = { tint ->
                            Icon(Icons.Outlined.ThumbUp, contentDescription = "Interested", tint = tint, modifier = Modifier.size(18.dp))
                        },
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    VoteChip(
                        selected = vote == PersonalizeVote.NotInterested,
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            votes[card.label] = if (vote == PersonalizeVote.NotInterested) {
                                PersonalizeVote.None
                            } else {
                                PersonalizeVote.NotInterested
                            }
                        },
                        icon = { tint ->
                            Icon(Icons.Outlined.ThumbDown, contentDescription = "Not interested", tint = tint, modifier = Modifier.size(18.dp))
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    val interested = votes.filterValues { it == PersonalizeVote.Interested }.keys
                    val notInterested = votes.filterValues { it == PersonalizeVote.NotInterested }.keys
                    onSave(interested, notInterested)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
            ) {
                Text("Save and Continue", fontWeight = FontWeight.SemiBold)
            }
            if (showSignInHint && onSignInHint != null) {
                TextButton(
                    onClick = onSignInHint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Sign in to keep interests on other devices",
                        textAlign = TextAlign.Center,
                        color = ink.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun VoteChip(
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val bg = if (selected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant
    val tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon(tint)
    }
}

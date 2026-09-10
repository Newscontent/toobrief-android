package com.prod.contentnews.feature.ritual

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.model.DAILY_RITUAL_BADGE_DAYS
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.settings.GoogleSignInButton

private val MindFuelGoals = listOf(
    "Stay sharp every morning",
    "Build a learning habit",
    "Cut noise — keep what matters",
    "Finish your day in minutes, not hours",
)

@Composable
fun RitualGateScreen(
    authRepository: AuthRepository,
    feedCardSurface: Color,
    feedCardInk: Color,
    modifier: Modifier = Modifier,
) {
    var signInMessage by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier.fillMaxSize().background(feedCardSurface)
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        RitualHeading(title = "Mind Fuel", subtitle = "Your daily reading", ink = feedCardInk)
        Text(
            text = "$DAILY_RITUAL_GOAL briefs. A little more perspective, every day.",
            style = MaterialTheme.typography.titleLarge,
            color = feedCardInk,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Your reading streak", style = MaterialTheme.typography.titleMedium, color = feedCardInk)
        Text("Sign in to Mind Fuel", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GoogleSignInButton(
            authRepository = authRepository,
            onResult = { result ->
                signInMessage = if (result.isSuccess) null else result.errorMessage ?: "Sign-in cancelled"
            },
            modifier = Modifier.fillMaxWidth(),
        )
        signInMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun RitualOnboardingScreen(
    feedCardSurface: Color,
    feedCardInk: Color,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedGoal by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier.fillMaxSize().background(feedCardSurface)
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        RitualHeading(title = "Mind Fuel", subtitle = "Your reading goal", ink = feedCardInk)
        Text("What brings you here?", style = MaterialTheme.typography.titleLarge, color = feedCardInk)
        Column(modifier = Modifier.selectableGroup()) {
            MindFuelGoals.forEach { goal ->
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .selectable(selected = selectedGoal == goal, role = Role.RadioButton, onClick = { selectedGoal = goal })
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = selectedGoal == goal, onClick = null)
                    Text(goal, style = MaterialTheme.typography.bodyLarge, color = feedCardInk, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        Button(
            onClick = { selectedGoal?.let(onComplete) },
            enabled = selectedGoal != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text("Start Mind Fuel", modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
        }
    }
}

@Composable
fun RitualDashboardScreen(
    preferences: UserNewsPreferences,
    feedCardSurface: Color,
    feedCardInk: Color,
    onStartReading: () -> Unit,
    modifier: Modifier = Modifier,
    todayIso: String,
    last7DayIsos: List<Pair<String, String>>,
    onShareWrapped: () -> Unit = {},
    onInviteFriends: () -> Unit = {},
) {
    val learned = preferences.learnedCountToday.coerceIn(0, DAILY_RITUAL_GOAL)
    val goalDone = todayIso in preferences.ritualCompletedDays || learned >= DAILY_RITUAL_GOAL
    val streak = preferences.learnedStreakDays
    val wrapped = remember(preferences) { buildMindFuelWrapped(preferences) }
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxSize().background(feedCardSurface)
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        RitualHeading(title = "Mind Fuel", subtitle = "Your daily reading", ink = feedCardInk)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            ReadingStat(value = "$learned / $DAILY_RITUAL_GOAL", label = "Briefs today", modifier = Modifier.weight(1f))
            ReadingStat(value = "$streak", label = "Day streak", modifier = Modifier.weight(1f))
        }
        LinearProgressIndicator(
            progress = { learned.toFloat() / DAILY_RITUAL_GOAL },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = colors.primary,
            trackColor = colors.surfaceVariant,
        )
        Text(
            text = if (goalDone) "Today's reading complete" else "${DAILY_RITUAL_GOAL - learned} briefs remaining today",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Button(onClick = onStartReading, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(
                text = when {
                    goalDone -> "Keep exploring"
                    learned == 0 -> "Start reading"
                    else -> "Continue reading"
                },
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
        }
        HorizontalDivider(color = colors.outlineVariant)
        Text("This week", style = MaterialTheme.typography.titleMedium, color = feedCardInk)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            last7DayIsos.forEach { (label, iso) ->
                val completed = iso in preferences.ritualCompletedDays
                Column(
                    modifier = Modifier.weight(1f).semantics {
                        contentDescription = "$iso: ${if (completed) "complete" else "not complete"}"
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (completed) colors.primary else colors.outlineVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Text("Milestones", style = MaterialTheme.typography.titleMedium, color = feedCardInk)
        DAILY_RITUAL_BADGE_DAYS.forEach { days ->
            val unlocked = streak >= days
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    if (unlocked) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = if (unlocked) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Text("$days-day streak", style = MaterialTheme.typography.bodyLarge, color = feedCardInk, modifier = Modifier.weight(1f))
                Text(if (unlocked) "Unlocked" else "${days - streak} to go", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Text("${wrapped.cardsLearnedApprox} briefs in your weekly recap", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        OutlinedButton(onClick = onShareWrapped, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("Share weekly recap", modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        }
        TextButton(onClick = onInviteFriends, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("Invite friends", modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        }
        if (preferences.hasMindFuelForTwoBadge) {
            Text("Mind Fuel for 2 unlocked", style = MaterialTheme.typography.labelLarge, color = colors.primary)
        }
    }
}

@Composable
private fun RitualHeading(title: String, subtitle: String, ink: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.headlineMedium, color = ink)
    }
}

@Composable
private fun ReadingStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
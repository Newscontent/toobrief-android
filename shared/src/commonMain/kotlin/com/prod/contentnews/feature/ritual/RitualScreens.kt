package com.prod.contentnews.feature.ritual

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.model.DAILY_RITUAL_BADGE_DAYS
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.feature.settings.GoogleSignInButton
import com.prod.contentnews.ui.theme.FeedAccent
import com.prod.contentnews.ui.theme.FeedCardMuted
import com.prod.contentnews.ui.theme.FeedCanvasLight
import kotlinx.coroutines.delay

private data class MindFuelGoal(
    val id: String,
    val label: String,
    val emoji: String,
    val sceneTint: Color,
)

private val MindFuelGoals = listOf(
    MindFuelGoal(
        id = "informed",
        label = "Stay sharp every morning",
        emoji = "☀️☕",
        sceneTint = Color(0xFFFFEBEE),
    ),
    MindFuelGoal(
        id = "habit",
        label = "Build a learning habit",
        emoji = "📚✨",
        sceneTint = Color(0xFFFFF3E0),
    ),
    MindFuelGoal(
        id = "simplify",
        label = "Cut noise — keep what matters",
        emoji = "✅📰",
        sceneTint = Color(0xFFE8F5E9),
    ),
    MindFuelGoal(
        id = "time",
        label = "Finish your day in minutes, not hours",
        emoji = "🕙📱",
        sceneTint = Color(0xFFE3F2FD),
    ),
)

private val RitualSurface = FeedCanvasLight
private val RitualInkSoft = Color(0xFF3D3A36)
private val RitualCanvasTop = Color(0xFF1A1210)
private val RitualCanvasMid = Color(0xFF2A1814)
private val RitualCanvasBottom = Color(0xFF1C1412)
private val RitualAmber = Color(0xFFFFC857)
private val RitualAmberSoft = Color(0xFFFFE082)
private val RitualEmberStart = Color(0xFF14B8A6)
private val RitualEmberMid = Color(0xFF0F766E)
private val RitualEmberEnd = Color(0xFF134E4A)

private val RitualCanvasBrush = Brush.verticalGradient(
    colors = listOf(RitualCanvasTop, RitualCanvasMid, RitualCanvasBottom),
)

private val RitualEmberBrush = Brush.verticalGradient(
    colors = listOf(RitualEmberStart, RitualEmberMid, RitualEmberEnd),
)

@Composable
@Suppress("UNUSED_PARAMETER")
fun RitualGateScreen(
    authRepository: AuthRepository,
    feedCardSurface: Color,
    feedCardInk: Color,
    modifier: Modifier = Modifier,
) {
    var signInMessage by remember { mutableStateOf<String?>(null) }
    var showHero by remember { mutableStateOf(false) }
    var showStep1 by remember { mutableStateOf(false) }
    var showStep2 by remember { mutableStateOf(false) }
    var showCta by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showHero = true
        delay(90)
        showStep1 = true
        delay(80)
        showStep2 = true
        delay(80)
        showCta = true
    }

    val ctaPulse = rememberInfiniteTransition(label = "gateCtaPulse")
    val ctaScale by ctaPulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.015f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gateCtaScale",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(brush = RitualCanvasBrush)
            .verticalScroll(rememberScrollState()),
    ) {
        RitualEnter(
            visible = showHero,
            delayMs = 0,
        ) {
            RitualEmberHero(
                title = "Mind Fuel ⚡",
                subtitle = "EyeNewz Mind Fuel — 10 crisp briefs a day so learning sticks.",
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RitualEnter(visible = showStep1) {
                RitualStepCard(
                    step = "Step 1",
                    title = "Read today's briefs",
                    body = "Stories that matter, in about 100 words each.",
                    icon = "📖",
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            RitualEnter(visible = showStep2) {
                RitualStepCard(
                    step = "Step 2",
                    title = "Keep your streak",
                    body = "Hit 10 briefs daily and watch your streak grow.",
                    icon = "⚡",
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            RitualEnter(visible = showCta) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .border(
                                width = 1.dp,
                                color = RitualAmber.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .padding(14.dp),
                    ) {
                        Text(
                            text = "Sign in to unlock Mind Fuel ⚡ and keep your streak on this device.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = Color.White.copy(alpha = 0.85f),
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = ctaScale
                                scaleY = ctaScale
                            },
                    ) {
                        GoogleSignInButton(
                            authRepository = authRepository,
                            onResult = { result ->
                                signInMessage = when {
                                    result.isSuccess -> null
                                    !result.errorMessage.isNullOrBlank() -> result.errorMessage
                                    else -> "Sign-in cancelled"
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    signInMessage?.let { message ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = message,
                            color = RitualAmberSoft,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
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
    var step by remember { mutableStateOf(0) }
    var selectedGoalId by remember { mutableStateOf<String?>(null) }
    var showHero by remember { mutableStateOf(false) }
    var showStep1 by remember { mutableStateOf(false) }
    var showStep2 by remember { mutableStateOf(false) }
    var showCta by remember { mutableStateOf(false) }

    LaunchedEffect(step) {
        if (step == 0) {
            showHero = false
            showStep1 = false
            showStep2 = false
            showCta = false
            delay(16)
            showHero = true
            delay(90)
            showStep1 = true
            delay(80)
            showStep2 = true
            delay(80)
            showCta = true
        }
    }

    if (step == 0) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(brush = RitualCanvasBrush)
                .verticalScroll(rememberScrollState()),
        ) {
            RitualEnter(visible = showHero) {
                RitualEmberHero(
                    title = "Welcome to Mind Fuel ⚡",
                    subtitle = "Replace doomscroll with 8 minutes of Mind Fuel.",
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RitualEnter(visible = showStep1) {
                    RitualStepCard(
                        step = "Step 1",
                        title = "Read today's briefs",
                        body = "Top stories, plain language, one place.",
                        icon = "📖",
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                RitualEnter(visible = showStep2) {
                    RitualStepCard(
                        step = "Step 2",
                        title = "Build your streak",
                        body = "Come back daily — streaks only grow when you finish 10.",
                        icon = "⚡",
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                RitualEnter(visible = showCta) {
                    Button(
                        onClick = { step = 1 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RitualAmber,
                            contentColor = RitualCanvasTop,
                        ),
                    ) {
                        Text("Start Mind Fuel", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(RitualSurface)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "A few quick choices to shape your Mind Fuel.",
                style = MaterialTheme.typography.bodyMedium.copy(color = FeedCardMuted),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Why do you want Mind Fuel ⚡?",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = RitualInkSoft,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            MindFuelGoals.forEach { goal ->
                val selected = selectedGoalId == goal.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { selectedGoalId = goal.id },
                    shape = RoundedCornerShape(16.dp),
                    color = feedCardSurface,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) FeedAccent else FeedCardMuted.copy(alpha = 0.3f),
                    ),
                    shadowElevation = if (selected) 3.dp else 1.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GoalSceneTile(
                            emoji = goal.emoji,
                            tint = goal.sceneTint,
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = goal.label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = RitualInkSoft,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { step = 0 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FeedAccent,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Back")
                }
                Button(
                    onClick = {
                        val goal = MindFuelGoals.firstOrNull { it.id == selectedGoalId }
                        if (goal != null) onComplete(goal.label)
                    },
                    enabled = selectedGoalId != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = feedCardInk,
                        contentColor = Color.White,
                        disabledContainerColor = FeedCardMuted.copy(alpha = 0.35f),
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Next  >")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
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
    val progress = learned.toFloat() / DAILY_RITUAL_GOAL.toFloat()
    val remaining = (DAILY_RITUAL_GOAL - learned).coerceAtLeast(0)
    val goalDone = todayIso in preferences.ritualCompletedDays || learned >= DAILY_RITUAL_GOAL
    val streak = preferences.learnedStreakDays
    val nextBadge = DAILY_RITUAL_BADGE_DAYS.firstOrNull { streak < it }
    val wrapped = remember(preferences) { buildMindFuelWrapped(preferences) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A1210), Color(0xFF2A1814), Color(0xFF1C1412)),
                ),
            )
            .verticalScroll(rememberScrollState()),
    ) {
        // Hero brand block — full-bleed, not a donut clone
                Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF14B8A6), Color(0xFF0F766E), Color(0xFF134E4A)),
                    ),
                )
                .padding(horizontal = 22.dp, vertical = 28.dp),
        ) {
            Column {
                Text(
                    text = "EYENEWZ",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color.White.copy(alpha = 0.75f),
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Mind Fuel ⚡",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                    ),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (goalDone) {
                        "Tank full for today. Streak locked in."
                    } else if (learned == 0) {
                        "Charge up with $DAILY_RITUAL_GOAL briefs."
                    } else {
                        "$remaining left to fill today's tank."
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = Color.White.copy(alpha = 0.9f),
                    ),
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (streak > 0) "$streak" else "—",
                        style = MaterialTheme.typography.displayLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 72.sp,
                            lineHeight = 72.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.padding(bottom = 12.dp)) {
                        Text(
                            text = "DAY",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White.copy(alpha = 0.7f),
                                letterSpacing = 2.sp,
                            ),
                        )
                        Text(
                            text = "STREAK",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "$learned",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "/ $DAILY_RITUAL_GOAL today",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color.White.copy(alpha = 0.8f),
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                FuelTankBar(progress = progress.coerceIn(0f, 1f))
            }
        }

        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text(
                text = "This week’s charge",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WeekSparkTrail(
                days = last7DayIsos,
                completedDays = preferences.ritualCompletedDays,
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "Milestones",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Spacer(modifier = Modifier.height(10.dp))
            MilestoneLadder(
                streakDays = streak,
                nextBadge = nextBadge,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = if (goalDone) {
                    "You’re charged. Peek more stories or rest until tomorrow."
                } else {
                    "Double-tap any story to open the source. Keep reading to fill the tank."
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.72f),
                ),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onStartReading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFC857),
                    contentColor = Color(0xFF1A1210),
                ),
            ) {
                Text(
                    text = when {
                        learned == 0 -> "⚡  Ignite reading"
                        goalDone -> "⚡  Keep exploring"
                        else -> "⚡  Resume · $remaining left"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onShareWrapped,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            ) {
                Text(
                    text = "Share Mind Fuel Wrapped · ~${wrapped.cardsLearnedApprox}",
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onInviteFriends) {
                Text(
                    text = if (preferences.hasMindFuelForTwoBadge) {
                        "Mind Fuel for 2 unlocked · Invite more →"
                    } else {
                        "Invite 2 friends · unlock Mind Fuel for 2"
                    },
                    color = Color(0xFFFFC857),
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FuelTankBar(progress: Float) {
    val fill = when {
        progress <= 0f -> 0f
        else -> progress.coerceIn(0.05f, 1f)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.28f)),
    ) {
        if (fill > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = fill)
                    .height(18.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFFE082), Color(0xFFFFC857), Color.White),
                        ),
                    ),
            )
        }
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(9) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(10.dp)
                        .background(Color.Black.copy(alpha = 0.2f)),
                )
            }
        }
    }
}

@Composable
private fun WeekSparkTrail(
    days: List<Pair<String, String>>,
    completedDays: Set<String>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        days.forEachIndexed { index, (label, iso) ->
            val done = iso in completedDays
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(if (done) 36.dp else 28.dp)
                        .clip(CircleShape)
                        .background(
                            brush = if (done) {
                                Brush.verticalGradient(
                                    listOf(Color(0xFFFFC857), Color(0xFFFF6B3D)),
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(Color(0xFF3A2A26), Color(0xFF2A1E1B)),
                                )
                            },
                        )
                        .border(
                            width = 1.dp,
                            color = if (done) Color(0xFFFFE082) else Color.White.copy(alpha = 0.12f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (done) "⚡" else label,
                        fontSize = if (done) 14.sp else 11.sp,
                        color = if (done) Color(0xFF1A1210) else Color.White.copy(alpha = 0.45f),
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (index < days.lastIndex) {
                    // visual rhythm only via spacing; connectors omitted for clarity
                }
            }
        }
    }
}

@Composable
private fun MilestoneLadder(
    streakDays: Int,
    nextBadge: Int?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DAILY_RITUAL_BADGE_DAYS.forEach { days ->
            val unlocked = streakDays >= days
            val isNext = nextBadge == days
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (unlocked) Color(0xFFFFC857).copy(alpha = 0.18f)
                        else Color.White.copy(alpha = 0.06f),
                    )
                    .border(
                        width = 1.dp,
                        color = when {
                            unlocked -> Color(0xFFFFC857).copy(alpha = 0.55f)
                            isNext -> FeedAccent.copy(alpha = 0.55f)
                            else -> Color.White.copy(alpha = 0.08f)
                        },
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (days) {
                        3 -> "🔥"
                        7 -> "💫"
                        14 -> "🏆"
                        else -> "👑"
                    },
                    fontSize = 20.sp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$days-day charge",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = when {
                            unlocked -> "Unlocked"
                            isNext -> "${days - streakDays} day${if (days - streakDays == 1) "" else "s"} to go"
                            else -> "Locked"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color.White.copy(alpha = 0.55f),
                        ),
                    )
                }
                if (unlocked) {
                    Text(
                        text = "ON",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = Color(0xFFFFC857),
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun RitualEmberHero(
    title: String,
    subtitle: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(brush = RitualEmberBrush)
            .padding(horizontal = 22.dp, vertical = 28.dp),
    ) {
        Column {
            Text(
                text = "EYENEWZ",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = Color.White.copy(alpha = 0.75f),
                    letterSpacing = 3.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                ),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = Color.White.copy(alpha = 0.9f),
                ),
            )
        }
    }
}

@Composable
private fun RitualEnter(
    visible: Boolean,
    delayMs: Int = 0,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 420, delayMillis = delayMs)) +
            slideInVertically(
                animationSpec = tween(durationMillis = 420, delayMillis = delayMs),
                initialOffsetY = { it / 10 },
            ),
    ) {
        content()
    }
}

@Composable
private fun GoalSceneTile(
    emoji: String,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(tint, tint.copy(alpha = 0.65f)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = emoji, fontSize = 28.sp)
    }
}

@Composable
private fun RitualStepCard(
    step: String,
    title: String,
    body: String,
    icon: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        RitualAmber.copy(alpha = 0.45f),
                        FeedAccent.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.08f),
                    ),
                ),
                shape = RoundedCornerShape(20.dp),
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            RitualAmber.copy(alpha = 0.35f),
                            FeedAccent.copy(alpha = 0.28f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    color = RitualAmberSoft.copy(alpha = 0.4f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = icon, fontSize = 22.sp)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = RitualAmberSoft.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.65f),
                ),
            )
        }
    }
}

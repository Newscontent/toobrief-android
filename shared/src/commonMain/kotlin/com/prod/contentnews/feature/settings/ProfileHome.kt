package com.prod.contentnews.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.AuthResult
import com.prod.contentnews.core.auth.AuthUser
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.accentSoftColor
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.ui.theme.relativeLuminance

internal enum class ProfileDestination {
    Language,
    Notifications,
    Appearance,
    Reading,
    Feed,
    Legal,
}

@Composable
internal fun ProfileHomeContent(
    preferences: UserNewsPreferences,
    authUser: AuthUser?,
    authError: String?,
    authRepository: AuthRepository,
    interestLabels: Set<String>,
    unreadNotifications: Int,
    onAuthResult: (AuthResult) -> Unit,
    onSignOut: () -> Unit,
    onNavigate: (ProfileDestination) -> Unit,
    onShareApp: () -> Unit,
    onFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    val isDark = MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
            .padding(horizontal = Dimens.ScreenHorizontal),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        ProfileIdentityHero(
            authUser = authUser,
            authError = authError,
            authRepository = authRepository,
            preferences = preferences,
            onAuthResult = onAuthResult,
            onSignOut = onSignOut,
            isDark = isDark,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(16.dp))
        MindFuelProgressPanel(
            streakDays = preferences.learnedStreakDays,
            learnedToday = preferences.learnedCountToday,
            cardSurface = cardSurface,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(14.dp))
        BriefingMixPanel(
            interestLabels = interestLabels,
            city = preferences.city,
            cardSurface = cardSurface,
            ink = ink,
            muted = muted,
            accent = accent,
            onEdit = { onNavigate(ProfileDestination.Feed) },
        )
        Spacer(modifier = Modifier.height(20.dp))
        ProfileSectionLabel(text = "Preferences")
        Spacer(modifier = Modifier.height(8.dp))
        ProfileActionGrid(
            preferences = preferences,
            interestCount = interestLabels.size,
            unreadNotifications = unreadNotifications,
            onNavigate = onNavigate,
            cardSurface = cardSurface,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(20.dp))
        ProfileSectionLabel(text = "Support")
        Spacer(modifier = Modifier.height(8.dp))
        ProfileSupportRow(
            cardSurface = cardSurface,
            ink = ink,
            muted = muted,
            accent = accent,
            onFeedback = onFeedback,
            onShareApp = onShareApp,
            onLegal = { onNavigate(ProfileDestination.Legal) },
        )
        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun ProfileSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = feedCardMutedColor(),
        modifier = Modifier.padding(start = 2.dp),
    )
}

@Composable
private fun ProfileIdentityHero(
    authUser: AuthUser?,
    authError: String?,
    authRepository: AuthRepository,
    preferences: UserNewsPreferences,
    onAuthResult: (AuthResult) -> Unit,
    onSignOut: () -> Unit,
    isDark: Boolean,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val heroGradient = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0E1218), Color(0xFF121A22), Color(0xFF0B0D10)),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF1A2332), Color(0xFF243447), Color(0xFF1E2A3A)),
        )
    }
    val locationLabel = preferences.city?.takeIf { it.isNotBlank() }
        ?: preferences.region.displayName

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(heroGradient)
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.22f),
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(3.dp)
                .height(72.dp)
                .background(accent.copy(alpha = 0.85f)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 18.dp, top = 20.dp, bottom = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(
                    authUser = authUser,
                    accent = accent,
                    ink = Color.White,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = authUser?.displayName ?: "Reader",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = authUser?.email ?: "Sign in to sync across devices",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.72f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = locationLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (authUser == null) {
                Spacer(modifier = Modifier.height(14.dp))
                GoogleSignInButton(
                    authRepository = authRepository,
                    onResult = onAuthResult,
                )
                authError?.let { error ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = onSignOut,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(
                        text = "Sign out",
                        color = Color.White.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileAvatar(
    authUser: AuthUser?,
    accent: Color,
    ink: Color,
) {
    val ringBrush = Brush.sweepGradient(listOf(accent, accent.copy(alpha = 0.3f), accent))
    Box(
        modifier = Modifier
            .size(64.dp)
            .border(width = 2.dp, brush = ringBrush, shape = CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        val photoUrl = authUser?.photoUrl
        if (!photoUrl.isNullOrEmpty()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Profile photo",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                if (authUser != null) {
                    Text(
                        text = (authUser.displayName?.firstOrNull() ?: 'R').uppercaseChar().toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MindFuelProgressPanel(
    streakDays: Int,
    learnedToday: Int,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val progress = (learnedToday.coerceAtMost(DAILY_RITUAL_GOAL).toFloat() / DAILY_RITUAL_GOAL)
        .coerceIn(0f, 1f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cardSurface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mind Fuel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                    )
                    Text(
                        text = "Daily briefing goal",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$streakDays",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                    )
                    Text(
                        text = " day streak",
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "${learnedToday.coerceAtMost(DAILY_RITUAL_GOAL)}",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    ),
                )
                Text(
                    text = " / $DAILY_RITUAL_GOAL briefs",
                    style = MaterialTheme.typography.titleMedium,
                    color = muted,
                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.15f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BriefingMixPanel(
    interestLabels: Set<String>,
    city: String?,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
    onEdit: () -> Unit,
) {
    val cards = remember(interestLabels) {
        interestLabels.mapNotNull { InterestCard.fromLabel(it) }
    }
    val soft = accentSoftColor()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cardSurface,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Your interests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                    )
                    Text(
                        text = if (city.isNullOrBlank()) "Add city for local headlines" else city,
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Edit", color = accent, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (cards.isEmpty()) {
                Text(
                    text = "Pick 3–8 topics — your feed learns what you care about.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cards.forEach { card ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(soft)
                                .border(1.dp, accent.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = card.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileActionGrid(
    preferences: UserNewsPreferences,
    interestCount: Int,
    unreadNotifications: Int,
    onNavigate: (ProfileDestination) -> Unit,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val strings = LocalizedStrings.forLanguage(preferences.language)
    val tiles = listOf(
        ProfileTile(
            icon = Icons.Filled.Language,
            title = strings.language,
            detail = preferences.language.nativeName,
            destination = ProfileDestination.Language,
        ),
        ProfileTile(
            icon = Icons.Filled.Notifications,
            title = "Alerts",
            detail = buildString {
                append(if (preferences.notificationsEnabled) "On" else "Off")
                if (unreadNotifications > 0) append(" · $unreadNotifications new")
            },
            destination = ProfileDestination.Notifications,
        ),
        ProfileTile(
            icon = Icons.Filled.Palette,
            title = "Look",
            detail = "${preferences.themeMode.name} · ${preferences.textSize.name}",
            destination = ProfileDestination.Appearance,
        ),
        ProfileTile(
            icon = Icons.Filled.MenuBook,
            title = "Reading",
            detail = preferences.region.displayName,
            destination = ProfileDestination.Reading,
        ),
        ProfileTile(
            icon = Icons.Filled.Tune,
            title = "Interests",
            detail = if (interestCount == 0) "Set up" else "$interestCount picked",
            destination = ProfileDestination.Feed,
        ),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowTiles.forEach { tile ->
                    ProfileActionTile(
                        tile = tile,
                        modifier = Modifier.weight(1f),
                        cardSurface = cardSurface,
                        ink = ink,
                        muted = muted,
                        accent = accent,
                        onClick = { onNavigate(tile.destination) },
                    )
                }
                if (rowTiles.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private data class ProfileTile(
    val icon: ImageVector,
    val title: String,
    val detail: String,
    val destination: ProfileDestination,
)

@Composable
private fun ProfileActionTile(
    tile: ProfileTile,
    onClick: () -> Unit,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(96.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tile.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ProfileSupportRow(
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
    onFeedback: () -> Unit,
    onShareApp: () -> Unit,
    onLegal: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardSurface,
    ) {
        Column {
            ProfileSupportLink(
                icon = Icons.Outlined.MailOutline,
                label = "Send feedback",
                onClick = onFeedback,
                accent = accent,
                ink = ink,
                showDivider = true,
            )
            ProfileSupportLink(
                icon = Icons.Filled.Share,
                label = "Share EyeNewz",
                onClick = onShareApp,
                accent = accent,
                ink = ink,
                showDivider = true,
            )
            ProfileSupportLink(
                icon = Icons.Filled.Gavel,
                label = "Legal & privacy",
                onClick = onLegal,
                accent = accent,
                ink = ink,
                showDivider = false,
            )
        }
    }
}

@Composable
private fun ProfileSupportLink(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    accent: Color,
    ink: Color,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = feedCardMutedColor(),
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            )
        }
    }
}

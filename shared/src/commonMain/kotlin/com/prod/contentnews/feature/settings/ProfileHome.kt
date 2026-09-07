package com.prod.contentnews.feature.settings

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.AuthResult
import com.prod.contentnews.core.auth.AuthUser
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.ui.theme.lumenSerifFamily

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
    onRateApp: () -> Unit,
    onFeedback: () -> Unit,
    onOpenSettingsOverview: () -> Unit,
    onVideoWifiOnly: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    var confirmSignOut by remember { mutableStateOf(false) }
    var showDeleteInfo by remember { mutableStateOf(false) }
    val strings = LocalizedStrings.forLanguage(preferences.language)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
            .padding(horizontal = Dimens.ScreenHorizontal),
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        ProfileIdentityBlock(
            authUser = authUser,
            authError = authError,
            authRepository = authRepository,
            preferences = preferences,
            onAuthResult = onAuthResult,
            onEditProfile = { onNavigate(ProfileDestination.Feed) },
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(18.dp))
        ProfileQuickActions(
            onFeedback = onFeedback,
            onSettings = onOpenSettingsOverview,
            accent = accent,
            ink = ink,
            cardSurface = cardSurface,
        )
        Spacer(modifier = Modifier.height(14.dp))
        CompactStreakStrip(
            streakDays = preferences.learnedStreakDays,
            learnedToday = preferences.learnedCountToday,
            cardSurface = cardSurface,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(22.dp))
        ProfileSectionLabel(text = "Settings")
        Spacer(modifier = Modifier.height(8.dp))
        ProfileSettingsList(
            preferences = preferences,
            interestCount = interestLabels.size,
            unreadNotifications = unreadNotifications,
            languageLabel = strings.language,
            onNavigate = onNavigate,
            onVideoWifiOnly = onVideoWifiOnly,
            cardSurface = cardSurface,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(22.dp))
        ProfileSectionLabel(text = "Account")
        Spacer(modifier = Modifier.height(8.dp))
        ProfileAccountList(
            signedIn = authUser != null,
            cardSurface = cardSurface,
            ink = ink,
            muted = muted,
            onShareApp = onShareApp,
            onRateApp = onRateApp,
            onFeedback = onFeedback,
            onLegal = { onNavigate(ProfileDestination.Legal) },
            onSignOut = { confirmSignOut = true },
            onDeleteAccount = { showDeleteInfo = true },
        )
        Spacer(modifier = Modifier.height(32.dp))
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("You’ll stay signed out on this device until you sign in again.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                ) {
                    Text("Sign out", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text("Cancel", color = muted)
                }
            },
        )
    }
    if (showDeleteInfo) {
        AlertDialog(
            onDismissRequest = { showDeleteInfo = false },
            title = { Text("Delete account") },
            text = {
                Text(
                    "Account deletion will be available once the server endpoint is live. " +
                        "Email support@toobrief.com if you need help sooner.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showDeleteInfo = false }) {
                    Text("Got it", color = accent)
                }
            },
        )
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
private fun ProfileIdentityBlock(
    authUser: AuthUser?,
    authError: String?,
    authRepository: AuthRepository,
    preferences: UserNewsPreferences,
    onAuthResult: (AuthResult) -> Unit,
    onEditProfile: () -> Unit,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val serif = lumenSerifFamily()
    val locationLabel = preferences.city?.takeIf { it.isNotBlank() }
        ?: preferences.region.displayName

    Column(horizontalAlignment = Alignment.Start) {
        ProfileAvatar(
            authUser = authUser,
            accent = accent,
            size = 72.dp,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = authUser?.displayName ?: "Reader",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = serif,
                fontWeight = FontWeight.Bold,
                color = ink,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = authUser?.email ?: "Sign in to sync across devices",
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = locationLabel,
            style = MaterialTheme.typography.labelMedium,
            color = muted.copy(alpha = 0.9f),
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (authUser == null) {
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
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, muted.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onEditProfile)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Edit profile",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                )
            }
        }
    }
}

@Composable
private fun ProfileQuickActions(
    onFeedback: () -> Unit,
    onSettings: () -> Unit,
    accent: Color,
    ink: Color,
    cardSurface: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickActionChip(
            label = "Feedback",
            icon = Icons.Outlined.ChatBubbleOutline,
            onClick = onFeedback,
            filled = true,
            accent = accent,
            ink = ink,
            cardSurface = cardSurface,
            modifier = Modifier.weight(1f),
        )
        QuickActionChip(
            label = "Settings",
            icon = Icons.Outlined.Settings,
            onClick = onSettings,
            filled = false,
            accent = accent,
            ink = ink,
            cardSurface = cardSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    filled: Boolean,
    accent: Color,
    ink: Color,
    cardSurface: Color,
    modifier: Modifier = Modifier,
) {
    val bg = if (filled) accent.copy(alpha = 0.14f) else cardSurface
    val border = if (filled) accent.copy(alpha = 0.35f) else mutedBorder()
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (filled) accent else ink,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) accent else ink,
        )
    }
}

@Composable
private fun mutedBorder(): Color = feedCardMutedColor().copy(alpha = 0.28f)

@Composable
private fun CompactStreakStrip(
    streakDays: Int,
    learnedToday: Int,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val briefs = learnedToday.coerceAtMost(DAILY_RITUAL_GOAL)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cardSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.LocalFireDepartment,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "$streakDays-day streak · $briefs/$DAILY_RITUAL_GOAL briefs",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Mind Fuel",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
    }
}

@Composable
private fun ProfileSettingsList(
    preferences: UserNewsPreferences,
    interestCount: Int,
    unreadNotifications: Int,
    languageLabel: String,
    onNavigate: (ProfileDestination) -> Unit,
    onVideoWifiOnly: (Boolean) -> Unit,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardSurface,
    ) {
        Column {
            ProfileValueRow(
                icon = Icons.Filled.Language,
                title = languageLabel,
                value = preferences.language.nativeName,
                onClick = { onNavigate(ProfileDestination.Language) },
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = true,
            )
            ProfileValueRow(
                icon = Icons.Filled.Notifications,
                title = "Notifications",
                value = buildString {
                    append(if (preferences.notificationsEnabled) "On" else "Off")
                    if (unreadNotifications > 0) append(" · $unreadNotifications new")
                },
                onClick = { onNavigate(ProfileDestination.Notifications) },
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = true,
            )
            ProfileValueRow(
                icon = Icons.Filled.Palette,
                title = "Appearance",
                value = "${preferences.themeMode.name} · ${preferences.textSize.name}",
                onClick = { onNavigate(ProfileDestination.Appearance) },
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = true,
            )
            ProfileToggleRow(
                icon = Icons.Filled.MenuBook,
                title = "Wi‑Fi only video",
                subtitle = "Reading · data saver",
                checked = preferences.videoWifiOnly,
                onCheckedChange = onVideoWifiOnly,
                onRowClick = { onNavigate(ProfileDestination.Reading) },
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = true,
            )
            ProfileValueRow(
                icon = Icons.Filled.Tune,
                title = "Briefing interests",
                value = if (interestCount == 0) "Set up" else "$interestCount topics",
                onClick = { onNavigate(ProfileDestination.Feed) },
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = false,
            )
        }
    }
}

@Composable
private fun ProfileAccountList(
    signedIn: Boolean,
    cardSurface: Color,
    ink: Color,
    muted: Color,
    onShareApp: () -> Unit,
    onRateApp: () -> Unit,
    onFeedback: () -> Unit,
    onLegal: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardSurface,
    ) {
        Column {
            ProfileTextLink(label = "Share this app", onClick = onShareApp, ink = ink, showDivider = true)
            ProfileTextLink(label = "Rate this app", onClick = onRateApp, ink = ink, showDivider = true)
            ProfileTextLink(label = "Feedback", onClick = onFeedback, ink = ink, showDivider = true)
            ProfileTextLink(label = "Legal & privacy", onClick = onLegal, ink = ink, showDivider = true)
            if (signedIn) {
                ProfileTextLink(label = "Sign out", onClick = onSignOut, ink = ink, showDivider = true)
            }
            ProfileTextLink(
                label = "Delete account",
                onClick = onDeleteAccount,
                ink = MaterialTheme.colorScheme.error,
                showDivider = false,
            )
        }
    }
}

@Composable
private fun ProfileValueRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    accent: Color,
    ink: Color,
    muted: Color,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = muted,
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) ProfileHairline()
    }
}

@Composable
private fun ProfileToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onRowClick: () -> Unit,
    accent: Color,
    ink: Color,
    muted: Color,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onRowClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = ink,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = accent,
                    checkedThumbColor = Color.White,
                ),
            )
        }
        if (showDivider) ProfileHairline()
    }
}

@Composable
private fun ProfileTextLink(
    label: String,
    onClick: () -> Unit,
    ink: Color,
    showDivider: Boolean,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = ink,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
        if (showDivider) ProfileHairline(start = 16.dp)
    }
}

@Composable
private fun ProfileHairline(start: Dp = 52.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = start)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    )
}

@Composable
private fun ProfileAvatar(
    authUser: AuthUser?,
    accent: Color,
    size: Dp,
) {
    val ringBrush = Brush.sweepGradient(listOf(accent, accent.copy(alpha = 0.3f), accent))
    Box(
        modifier = Modifier
            .size(size)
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

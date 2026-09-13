package com.prod.contentnews.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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

internal enum class ProfileDestination {
    Language,
    Notifications,
    Appearance,
    Reading,
    Feed,
    FocusPacks,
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
    onOpenMindFuel: () -> Unit,
    onDeleteAccount: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    var confirmSignOut by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteBusy by remember { mutableStateOf(false) }
    var deleteMessage by remember { mutableStateOf<String?>(null) }
    val strings = LocalizedStrings.forLanguage(preferences.language)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(canvas)
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("TooBrief", style = MaterialTheme.typography.labelMedium, color = muted)
                Text(
                    "Profile",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ink,
                    modifier = Modifier.semantics { heading() },
                )
            }
            IconButton(onClick = onOpenSettingsOverview, modifier = Modifier.size(Dimens.MinTouch)) {
                Icon(Icons.Outlined.Settings, contentDescription = "All settings", tint = ink)
            }
        }
        ProfileIdentityBlock(
            authUser = authUser,
            authError = authError,
            authRepository = authRepository,
            preferences = preferences,
            onAuthResult = onAuthResult,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(20.dp))
        CompactStreakStrip(
            streakDays = preferences.learnedStreakDays,
            learnedToday = preferences.learnedCountToday,
            onOpenMindFuel = onOpenMindFuel,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(24.dp))
        ProfileSectionLabel(text = "Your preferences")
        Spacer(modifier = Modifier.height(8.dp))
        ProfileSettingsList(
            preferences = preferences,
            interestCount = interestLabels.size,
            unreadNotifications = unreadNotifications,
            languageLabel = strings.language,
            onNavigate = onNavigate,
            onVideoWifiOnly = onVideoWifiOnly,
            ink = ink,
            muted = muted,
            accent = accent,
        )
        Spacer(modifier = Modifier.height(22.dp))
        ProfileSectionLabel(text = "Support & account")
        Spacer(modifier = Modifier.height(8.dp))
        ProfileAccountList(
            signedIn = authUser != null,
            ink = ink,
            onShareApp = onShareApp,
            onRateApp = onRateApp,
            onFeedback = onFeedback,
            onLegal = { onNavigate(ProfileDestination.Legal) },
            onSignOut = { confirmSignOut = true },
            onDeleteAccount = { showDeleteConfirm = true },
        )
        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "TooBrief",
            style = MaterialTheme.typography.titleLarge,
            color = muted,
            modifier = Modifier.padding(vertical = 24.dp),
        )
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
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!deleteBusy) showDeleteConfirm = false },
            title = { Text("Delete account?") },
            text = {
                Text(
                    deleteMessage
                        ?: "This permanently deletes your synced preferences, Follow list, and rate-prompt state from TooBrief servers on this account.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (deleteBusy) return@TextButton
                        deleteBusy = true
                        onDeleteAccount?.invoke()
                        deleteMessage = "Deletion requested. Sign-in data cleared on this device."
                        deleteBusy = false
                        showDeleteConfirm = false
                    },
                ) {
                    Text(if (deleteBusy) "Deleting…" else "Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!deleteBusy) showDeleteConfirm = false }) {
                    Text("Cancel", color = muted)
                }
            },
        )
    }
}

@Composable
private fun ProfileSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(
            letterSpacing = 0.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = feedCardInkColor(),
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun ProfileIdentityBlock(
    authUser: AuthUser?,
    authError: String?,
    authRepository: AuthRepository,
    preferences: UserNewsPreferences,
    onAuthResult: (AuthResult) -> Unit,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val locationLabel = preferences.city?.takeIf { it.isNotBlank() }
        ?: preferences.region.displayName

    Column(horizontalAlignment = Alignment.Start) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileAvatar(authUser = authUser, accent = accent, size = 64.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = authUser?.displayName?.takeIf { it.isNotBlank() } ?: "Your reading space",
                    style = MaterialTheme.typography.titleLarge,
                    color = ink,
                )
                Text(
                    text = authUser?.email ?: "Guest reader",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = muted, modifier = Modifier.size(14.dp))
                    Text(locationLabel, style = MaterialTheme.typography.labelMedium, color = muted, modifier = Modifier.weight(1f))
                }
            }
        }
        if (authUser == null) {
            Spacer(modifier = Modifier.height(20.dp))
            GoogleSignInButton(
                authRepository = authRepository,
                onResult = onAuthResult,
                modifier = Modifier.fillMaxWidth(),
            )
            authError?.let { error ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun CompactStreakStrip(
    streakDays: Int,
    learnedToday: Int,
    onOpenMindFuel: () -> Unit,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val briefs = learnedToday.coerceIn(0, DAILY_RITUAL_GOAL)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Your reading", style = MaterialTheme.typography.titleMedium, color = ink, modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = onOpenMindFuel) {
                Text("Mind Fuel", style = MaterialTheme.typography.labelLarge)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${streakDays.coerceAtLeast(0)}", style = MaterialTheme.typography.headlineMedium, color = ink)
                Text("Day streak", style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("$briefs / $DAILY_RITUAL_GOAL", style = MaterialTheme.typography.headlineMedium, color = ink)
                Text("Briefs today", style = MaterialTheme.typography.bodySmall, color = muted)
            }
        }
        LinearProgressIndicator(
            progress = { briefs.toFloat() / DAILY_RITUAL_GOAL },
            modifier = Modifier.fillMaxWidth().height(4.dp),
            color = accent,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
        )
        Text(
            text = if (briefs == DAILY_RITUAL_GOAL) "Daily goal complete" else "${DAILY_RITUAL_GOAL - briefs} briefs to your daily goal",
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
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
    ink: Color,
    muted: Color,
    accent: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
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
            ProfileValueRow(
                icon = Icons.Filled.MenuBook,
                title = "Reading preferences",
                value = preferences.region.displayName,
                onClick = { onNavigate(ProfileDestination.Reading) },
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = true,
            )
            ProfileToggleRow(
                icon = Icons.Filled.MenuBook,
                title = "Wi-Fi only video",
                subtitle = if (preferences.videoWifiOnly) "Wi-Fi only" else "Wi-Fi and mobile data",
                checked = preferences.videoWifiOnly,
                onCheckedChange = onVideoWifiOnly,
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = true,
            )
            ProfileValueRow(
                icon = Icons.Filled.Tune,
                title = "Signal Preferences",
                value = if (interestCount == 0) "Set up" else "$interestCount topics",
                onClick = { onNavigate(ProfileDestination.Feed) },
                accent = accent,
                ink = ink,
                muted = muted,
                showDivider = true,
            )
            ProfileValueRow(
                icon = Icons.Filled.MenuBook,
                title = "Focus Packs",
                value = "Exam revision",
                onClick = { onNavigate(ProfileDestination.FocusPacks) },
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
    ink: Color,
    onShareApp: () -> Unit,
    onRateApp: () -> Unit,
    onFeedback: () -> Unit,
    onLegal: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
    ) {
        Column {
            ProfileTextLink(label = "Share TooBrief", icon = Icons.Outlined.Share, onClick = onShareApp, ink = ink, showDivider = true)
            ProfileTextLink(label = "Rate TooBrief", icon = Icons.Outlined.StarBorder, onClick = onRateApp, ink = ink, showDivider = true)
            ProfileTextLink(label = "Send feedback", icon = Icons.Outlined.ChatBubbleOutline, onClick = onFeedback, ink = ink, showDivider = true)
            ProfileTextLink(label = "Legal & privacy", icon = Icons.Outlined.PrivacyTip, onClick = onLegal, ink = ink, showDivider = signedIn)
            if (signedIn) {
                ProfileTextLink(label = "Sign out", icon = Icons.Outlined.Logout, onClick = onSignOut, ink = ink, showDivider = true)
                ProfileTextLink(
                    label = "Delete account",
                    icon = Icons.Outlined.DeleteOutline,
                    onClick = onDeleteAccount,
                    ink = MaterialTheme.colorScheme.error,
                    showDivider = false,
                )
            }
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
                .heightIn(min = 72.dp)
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileRowIcon(icon = icon, tint = muted)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = ink)
                Text(text = value, style = MaterialTheme.typography.bodyMedium, color = muted)
            }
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
    accent: Color,
    ink: Color,
    muted: Color,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileRowIcon(icon = icon, tint = muted)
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
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = accent,
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
        if (showDivider) ProfileHairline()
    }
}

@Composable
private fun ProfileTextLink(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    ink: Color,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProfileRowIcon(icon = icon, tint = ink)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = feedCardMutedColor(),
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) ProfileHairline()
    }
}

@Composable
private fun ProfileRowIcon(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier.size(36.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ProfileHairline(start: Dp = 52.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = start)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    )
}

@Composable
private fun ProfileAvatar(
    authUser: AuthUser?,
    accent: Color,
    size: Dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant, shape = CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        val photoUrl = authUser?.photoUrl
        if (!photoUrl.isNullOrEmpty()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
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

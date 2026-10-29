package com.prod.contentnews.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.LocalFireDepartment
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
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
import com.prod.contentnews.core.model.displayNameForFollowedPublisher
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.emberProgressVisual
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.ui.theme.sparkRewardColor

internal enum class ProfileDestination {
    Language,
    Notifications,
    Appearance,
    Reading,
    Feed,
    FocusPacks,
    Legal,
}

private val ProfilePanelRadius = RoundedCornerShape(Dimens.CardRadius)
private val ProfileChipRadius = RoundedCornerShape(12.dp)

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
    onOpenSaved: () -> Unit,
    onUnfollowPublisher: (String) -> Unit,
    onManageInterests: () -> Unit,
    onDeleteAccount: (((com.prod.contentnews.core.auth.AuthResult) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    val citron = sparkRewardColor()
    var confirmSignOut by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteBusy by remember { mutableStateOf(false) }
    var deleteMessage by remember { mutableStateOf<String?>(null) }
    val strings = LocalizedStrings.forLanguage(preferences.language)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(canvas),
    ) {
        ProfileHeroHeader(
            authUser = authUser,
            preferences = preferences,
            onOpenSettings = onOpenSettingsOverview,
            ink = ink,
            muted = muted,
            accent = accent,
            canvas = canvas,
            cardSurface = cardSurface,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (authUser == null) {
                ProfileSignInPanel(
                    authRepository = authRepository,
                    authError = authError,
                    onAuthResult = onAuthResult,
                    ink = ink,
                    muted = muted,
                    cardSurface = cardSurface,
                )
            }

            ProfileGroupedPanel(
                title = "Your library",
                muted = muted,
                cardSurface = cardSurface,
            ) {
                ProfileValueRow(
                    icon = Icons.Filled.Bookmark,
                    title = "Saved stories",
                    value = "Revisit the briefs you kept",
                    onClick = onOpenSaved,
                    accent = accent,
                    ink = ink,
                    muted = muted,
                    showDivider = false,
                )
            }

            ProfileMindFuelCard(
                streakDays = preferences.learnedStreakDays,
                learnedToday = preferences.learnedCountToday,
                onOpenMindFuel = onOpenMindFuel,
                ink = ink,
                muted = muted,
                accent = accent,
                citron = citron,
                cardSurface = cardSurface,
            )

            ProfileFollowingPanel(
                publisherIds = preferences.favoritePublisherIds,
                publisherNames = preferences.favoritePublisherNames,
                onUnfollow = onUnfollowPublisher,
                ink = ink,
                muted = muted,
                accent = accent,
                cardSurface = cardSurface,
            )

            ProfileInterestsPanel(
                interestLabels = interestLabels,
                onManageInterests = onManageInterests,
                ink = ink,
                muted = muted,
                accent = accent,
                cardSurface = cardSurface,
            )

            ProfileGroupedPanel(
                title = "Preferences",
                muted = muted,
                cardSurface = cardSurface,
            ) {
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
            }

            ProfileGroupedPanel(
                title = "Support",
                muted = muted,
                cardSurface = cardSurface,
            ) {
                ProfileAccountList(
                    signedIn = authUser != null,
                    ink = ink,
                    muted = muted,
                    onShareApp = onShareApp,
                    onRateApp = onRateApp,
                    onFeedback = onFeedback,
                    onLegal = { onNavigate(ProfileDestination.Legal) },
                    onSignOut = { confirmSignOut = true },
                    onDeleteAccount = { showDeleteConfirm = true },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "TooBrief",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ink.copy(alpha = 0.42f),
                    letterSpacing = 0.4.sp,
                )
                Text(
                    text = "Brief. Clear. Local.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted.copy(alpha = 0.85f),
                )
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("You'll stay signed out on this device until you sign in again.") },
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
                        ?: "This permanently deletes your TooBrief sign-in account, synced preferences and Follow list. Your Google account is unaffected. Local saved news remains until you clear app storage.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (deleteBusy) return@TextButton
                        deleteBusy = true
                        val delete = onDeleteAccount
                        if (delete == null) {
                            deleteBusy = false
                            deleteMessage = "Account deletion is temporarily unavailable."
                        } else delete { result ->
                            deleteBusy = false
                            if (result.isSuccess) showDeleteConfirm = false
                            else deleteMessage = result.errorMessage ?: "Could not finish deletion. Please retry."
                        }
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
private fun ProfileHeroHeader(
    authUser: AuthUser?,
    preferences: UserNewsPreferences,
    onOpenSettings: () -> Unit,
    ink: Color,
    muted: Color,
    accent: Color,
    canvas: Color,
    cardSurface: Color,
) {
    val locationLabel = listOfNotNull(
        preferences.city?.takeIf { it.isNotBlank() },
        preferences.state?.takeIf { it.isNotBlank() },
    ).joinToString(", ").ifBlank { preferences.region.displayName }
    val displayName = authUser?.displayName?.takeIf { it.isNotBlank() } ?: "Your reading space"
    val subtitle = authUser?.email ?: "Guest · Mind Fuel for India"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.14f),
                        accent.copy(alpha = 0.05f),
                        canvas,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "YOUR READING SPACE",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(cardSurface.copy(alpha = 0.85f)),
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = "All settings", tint = ink)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProfileAvatar(authUser = authUser, accent = accent, size = 72.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(cardSurface.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = locationLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSignInPanel(
    authRepository: AuthRepository,
    authError: String?,
    onAuthResult: (AuthResult) -> Unit,
    ink: Color,
    muted: Color,
    cardSurface: Color,
) {
    ProfilePanel(cardSurface = cardSurface) {
        Text(
            text = "Sign in or register",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ink,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Sync Follows, interests, and your Mind Fuel streak across devices.",
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
        )
        Spacer(modifier = Modifier.height(14.dp))
        GoogleSignInButton(
            authRepository = authRepository,
            onResult = onAuthResult,
            modifier = Modifier.fillMaxWidth(),
        )
        authError?.let { error ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ProfileMindFuelCard(
    streakDays: Int,
    learnedToday: Int,
    onOpenMindFuel: () -> Unit,
    ink: Color,
    muted: Color,
    accent: Color,
    citron: Color,
    cardSurface: Color,
) {
    val briefs = learnedToday.coerceIn(0, DAILY_RITUAL_GOAL)
    val goalDone = briefs >= DAILY_RITUAL_GOAL
    val emberVisual = emberProgressVisual(briefs.toFloat() / DAILY_RITUAL_GOAL)
    val reward = if (goalDone) citron else accent

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ProfilePanelRadius)
            .background(cardSurface)
            .border(1.dp, accent.copy(alpha = 0.12f), ProfilePanelRadius)
            .clickable(onClick = onOpenMindFuel)
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(reward.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (goalDone) MaterialTheme.colorScheme.onTertiaryContainer else accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mind Fuel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                    )
                    Text(
                        text = if (goalDone) "Mind charged for today" else "Your daily reading ritual",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProfileStatTile(
                    value = "${streakDays.coerceAtLeast(0)}",
                    label = "Day streak",
                    valueColor = if (streakDays > 0) citron else ink,
                    muted = muted,
                    tileSurface = accent.copy(alpha = 0.06f),
                    modifier = Modifier.weight(1f),
                )
                ProfileStatTile(
                    value = "$briefs/$DAILY_RITUAL_GOAL",
                    label = "Briefs today",
                    valueColor = ink,
                    muted = muted,
                    tileSurface = accent.copy(alpha = 0.06f),
                    modifier = Modifier.weight(1f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(emberVisual.coerceIn(0.04f, 1f))
                            .height(6.dp)
                            .background(
                                Brush.horizontalGradient(listOf(accent, reward)),
                                RoundedCornerShape(3.dp),
                            ),
                    )
                }
                Text(
                    text = if (goalDone) {
                        "Daily goal complete — keep the spark going"
                    } else {
                        "${DAILY_RITUAL_GOAL - briefs} briefs to charge your mind"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                )
            }
        }
    }
}

@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    valueColor: Color,
    muted: Color,
    tileSurface: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tileSurface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = muted,
        )
    }
}

@Composable
private fun ProfileFollowingPanel(
    publisherIds: Set<String>,
    publisherNames: Map<String, String>,
    onUnfollow: (String) -> Unit,
    ink: Color,
    muted: Color,
    accent: Color,
    cardSurface: Color,
) {
    val followed = remember(publisherIds, publisherNames) {
        publisherIds.map { id ->
            id to displayNameForFollowedPublisher(id, publisherNames)
        }.sortedBy { it.second.lowercase() }
    }

    ProfilePanel(cardSurface = cardSurface) {
        ProfilePanelHeader(
            title = "Following",
            subtitle = if (followed.isEmpty()) {
                "Publishers you Follow"
            } else {
                "${followed.size} publisher${if (followed.size == 1) "" else "s"}"
            },
            ink = ink,
            muted = muted,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (followed.isEmpty()) {
            ProfileEmptyHint(
                text = "Tap Follow on a story — India Post and others will land here.",
                muted = muted,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                followed.forEach { (id, name) ->
                    Row(
                        modifier = Modifier
                            .clip(ProfileChipRadius)
                            .background(accent.copy(alpha = 0.10f))
                            .border(1.dp, accent.copy(alpha = 0.28f), ProfileChipRadius)
                            .clickable { onUnfollow(id) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "·",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            )
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "×",
                            style = MaterialTheme.typography.titleSmall,
                            color = muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileInterestsPanel(
    interestLabels: Set<String>,
    onManageInterests: () -> Unit,
    ink: Color,
    muted: Color,
    accent: Color,
    cardSurface: Color,
) {
    val interests = remember(interestLabels) { interestLabels.sorted() }

    ProfilePanel(cardSurface = cardSurface) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ProfilePanelHeader(
                    title = "Your interests",
                    subtitle = if (interests.isEmpty()) {
                        "Personalize your feed"
                    } else {
                        "${interests.size} topic${if (interests.size == 1) "" else "s"}"
                    },
                    ink = ink,
                    muted = muted,
                )
            }
            TextButton(onClick = onManageInterests) {
                Text(
                    text = if (interests.isEmpty()) "Add" else "Edit",
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (interests.isEmpty()) {
            ProfileEmptyHint(
                text = "Choose topics you care about — Exam, AI, Careers, and more.",
                muted = muted,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                interests.forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier
                            .clip(ProfileChipRadius)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileGroupedPanel(
    title: String,
    muted: Color,
    cardSurface: Color,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp,
            color = muted,
            modifier = Modifier.padding(start = 4.dp),
        )
        ProfilePanel(cardSurface = cardSurface, contentPadding = 4.dp) {
            content()
        }
    }
}

@Composable
private fun ProfilePanel(
    cardSurface: Color,
    contentPadding: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ProfilePanelRadius)
            .background(cardSurface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                ProfilePanelRadius,
            )
            .padding(contentPadding),
    ) {
        content()
    }
}

@Composable
private fun ProfilePanelHeader(
    title: String,
    subtitle: String,
    ink: Color,
    muted: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
    }
}

@Composable
private fun ProfileEmptyHint(
    text: String,
    muted: Color,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = muted,
        lineHeight = 20.sp,
    )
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

@Composable
private fun ProfileAccountList(
    signedIn: Boolean,
    ink: Color,
    muted: Color,
    onShareApp: () -> Unit,
    onRateApp: () -> Unit,
    onFeedback: () -> Unit,
    onLegal: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    Column {
        ProfileTextLink(label = "Share TooBrief", icon = Icons.Outlined.Share, onClick = onShareApp, ink = ink, muted = muted, showDivider = true)
        ProfileTextLink(label = "Rate TooBrief", icon = Icons.Outlined.StarBorder, onClick = onRateApp, ink = ink, muted = muted, showDivider = true)
        ProfileTextLink(label = "Send feedback", icon = Icons.Outlined.ChatBubbleOutline, onClick = onFeedback, ink = ink, muted = muted, showDivider = true)
        ProfileTextLink(label = "Legal & privacy", icon = Icons.Outlined.PrivacyTip, onClick = onLegal, ink = ink, muted = muted, showDivider = signedIn)
        if (signedIn) {
            ProfileTextLink(label = "Sign out", icon = Icons.Outlined.Logout, onClick = onSignOut, ink = ink, muted = muted, showDivider = true)
            ProfileTextLink(
                label = "Delete account",
                icon = Icons.Outlined.DeleteOutline,
                onClick = onDeleteAccount,
                ink = MaterialTheme.colorScheme.error,
                muted = muted,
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
                .heightIn(min = 64.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileRowIcon(icon = icon, tint = accent)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = ink)
                Text(text = value, style = MaterialTheme.typography.bodyMedium, color = muted)
            }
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
                .heightIn(min = 64.dp)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileRowIcon(icon = icon, tint = accent)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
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
    muted: Color,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProfileRowIcon(icon = icon, tint = ink)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = muted,
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) ProfileHairline()
    }
}

@Composable
private fun ProfileRowIcon(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ProfileHairline(start: Dp = 64.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = start, end = 12.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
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
            .border(width = 2.5.dp, color = accent.copy(alpha = 0.35f), shape = CircleShape)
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
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.08f)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (authUser != null) {
                    Text(
                        text = (authUser.displayName?.firstOrNull() ?: 'R').uppercaseChar().toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
    }
}

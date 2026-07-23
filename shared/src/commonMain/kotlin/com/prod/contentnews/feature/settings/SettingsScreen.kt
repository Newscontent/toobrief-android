package com.prod.contentnews.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.prod.contentnews.AppDependencies
import com.prod.contentnews.core.auth.AuthRepository
import com.prod.contentnews.core.auth.AuthResult
import com.prod.contentnews.core.auth.AuthUser
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.AppThemeMode
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.TextSizePreference
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.ui.theme.BrandRed
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.FeedAccent
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor

private enum class ProfileSubScreen {
    Appearance,
    Reading,
    Feed,
    Legal,
}

@Composable
fun SettingsRoute(
    dependencies: AppDependencies,
    onOpenArticle: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showNotificationInbox by remember { mutableStateOf(false) }
    var showNotificationSettings by remember { mutableStateOf(false) }
    var subScreen by remember { mutableStateOf<ProfileSubScreen?>(null) }

    val nestedOpen = showNotificationSettings || showNotificationInbox || subScreen != null
    com.prod.contentnews.PlatformBackHandler(enabled = nestedOpen) {
        when {
            showNotificationSettings -> showNotificationSettings = false
            showNotificationInbox -> showNotificationInbox = false
            else -> subScreen = null
        }
    }

    if (showNotificationSettings) {
        NotificationSettingsRoute(
            dependencies = dependencies,
            onBack = { showNotificationSettings = false },
            modifier = modifier,
        )
        return
    }
    if (showNotificationInbox) {
        NotificationInboxRoute(
            dependencies = dependencies,
            onBack = { showNotificationInbox = false },
            onManage = {
                showNotificationInbox = false
                showNotificationSettings = true
            },
            onOpenArticle = { articleId ->
                showNotificationInbox = false
                onOpenArticle(articleId)
            },
            modifier = modifier,
        )
        return
    }

    val viewModel: SettingsViewModel = viewModel {
        SettingsViewModel(
            preferencesRepository = dependencies.preferencesRepository,
            authRepository = dependencies.authRepository,
        )
    }
    val preferences by viewModel.preferences.collectAsState(initial = UserNewsPreferences())
    val authUser by viewModel.authUser.collectAsState(initial = null)
    var authError by remember { mutableStateOf<String?>(null) }
    val uriHandler = LocalUriHandler.current
    val canvas = feedCanvasColor()
    val cardSurface = feedCardSurfaceColor()

    when (subScreen) {
        ProfileSubScreen.Appearance -> {
            AppearanceSettingsRoute(
                preferences = preferences,
                onThemeMode = viewModel::setThemeMode,
                onTextSize = viewModel::setTextSize,
                onBack = { subScreen = null },
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.Reading -> {
            ReadingPreferencesRoute(
                preferences = preferences,
                onRegion = viewModel::setRegion,
                onLanguage = viewModel::setLanguage,
                onVideoWifiOnly = viewModel::setVideoWifiOnly,
                onBack = { subScreen = null },
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.Feed -> {
            FeedPreferencesRoute(
                viewModel = viewModel,
                preferences = preferences,
                onBack = { subScreen = null },
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        ProfileSubScreen.Legal -> {
            LegalSettingsRoute(
                onBack = { subScreen = null },
                onOpenUri = { uriHandler.openUri(it) },
                modifier = modifier,
                canvas = canvas,
                cardSurface = cardSurface,
            )
            return
        }
        null -> Unit
    }

    val unreadCount by dependencies.notificationInbox.notifications.collectAsState(initial = emptyList())
    val unread = unreadCount.count { !it.isRead }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
            .padding(horizontal = Dimens.ScreenHorizontal),
        verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Text(
                text = "Profile",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
            )
        }

        item {
            AccountHeader(
                authUser = authUser,
                authError = authError,
                authRepository = viewModel.authRepository,
                onAuthResult = { result ->
                    authError = if (result.isSuccess) null else result.errorMessage
                },
                onSignOut = viewModel::signOut,
                cardSurface = cardSurface,
            )
        }

        item {
            QuickStatsCard(
                streakDays = preferences.learnedStreakDays,
                learnedToday = preferences.learnedCountToday,
                cardSurface = cardSurface,
            )
        }

        item {
            ProfileSection(title = "Settings", cardSurface = cardSurface) {
                ProfileNavRow(
                    icon = Icons.Filled.Notifications,
                    title = "Notifications",
                    subtitle = buildString {
                        append("Inbox · ")
                        append(if (preferences.notificationsEnabled) "On" else "Off")
                        if (unread > 0) append(" · $unread new")
                    },
                    onClick = { showNotificationInbox = true },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Palette,
                    title = "Appearance",
                    subtitle = "${preferences.themeMode.name} · ${preferences.textSize.name}",
                    onClick = { subScreen = ProfileSubScreen.Appearance },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.MenuBook,
                    title = "Reading preferences",
                    subtitle = "${preferences.region.displayName} · ${preferences.language.displayName}",
                    onClick = { subScreen = ProfileSubScreen.Reading },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Tune,
                    title = "Feed preferences",
                    subtitle = "Topics & filters",
                    onClick = { subScreen = ProfileSubScreen.Feed },
                    showDivider = false,
                )
            }
        }

        item {
            ProfileSection(title = "About", cardSurface = cardSurface) {
                ProfileNavRow(
                    icon = Icons.Outlined.MailOutline,
                    title = "Send feedback",
                    subtitle = "support@eyenewz.com",
                    onClick = {
                        uriHandler.openUri("mailto:support@eyenewz.com?subject=EyeNewz%20feedback")
                    },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Share,
                    title = "Share EyeNewz",
                    subtitle = "Invite a friend",
                    onClick = {
                        com.prod.contentnews.platform.shareText(
                            title = "EyeNewz",
                            text = "Mind Fuel for India — AI, careers & current affairs in minutes.\nhttps://eyenewz.com",
                        )
                    },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Gavel,
                    title = "Legal",
                    subtitle = "Privacy, terms & report",
                    onClick = { subScreen = ProfileSubScreen.Legal },
                    showDivider = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSettingsRoute(
    preferences: UserNewsPreferences,
    onThemeMode: (AppThemeMode) -> Unit,
    onTextSize: (TextSizePreference) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Appearance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
        ) {
            ProfileSection(title = "Theme & text", cardSurface = cardSurface) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedControl(
                        values = AppThemeMode.entries.toList(),
                        selected = preferences.themeMode,
                        label = { it.name },
                        onSelected = onThemeMode,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Text size",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedControl(
                        values = TextSizePreference.entries.toList(),
                        selected = preferences.textSize,
                        label = { it.name },
                        onSelected = onTextSize,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingPreferencesRoute(
    preferences: UserNewsPreferences,
    onRegion: (NewsRegion) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onVideoWifiOnly: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Reading preferences") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                ProfileSection(title = "Region", cardSurface = cardSurface) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "Affects local news on Discover",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OptionPills(
                            values = NewsRegion.entries.toList(),
                            selected = preferences.region,
                            label = { it.displayName },
                            onSelected = onRegion,
                        )
                    }
                }
            }
            item {
                ProfileSection(title = "Language", cardSurface = cardSurface) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        OptionPills(
                            values = AppLanguage.entries.toList(),
                            selected = preferences.language,
                            label = { it.displayName },
                            onSelected = onLanguage,
                        )
                    }
                }
            }
            item {
                ProfileSection(title = "Video", cardSurface = cardSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouch)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wi-Fi only autoplay",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (preferences.videoWifiOnly) {
                                    "Videos play on Wi-Fi only"
                                } else {
                                    "Videos can use mobile data"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = preferences.videoWifiOnly,
                            onCheckedChange = onVideoWifiOnly,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = FeedAccent,
                                checkedThumbColor = Color.White,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedPreferencesRoute(
    viewModel: SettingsViewModel,
    preferences: UserNewsPreferences,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    var publisherId by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Feed preferences") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Text(
                    text = "Topics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
                Text(
                    text = "Boost or hide categories in your feed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                )
            }
            items(viewModel.localPriorityCategories, key = { it.name }) { category ->
                TopicPreferenceRow(
                    category = category,
                    preferences = preferences,
                    cardSurface = cardSurface,
                    onInterested = { interested ->
                        viewModel.setFavoriteTopic(category.displayName, interested)
                        if (interested) viewModel.setCategoryHidden(category, false)
                    },
                    onHidden = { hidden ->
                        viewModel.setCategoryHidden(category, hidden)
                        if (hidden) viewModel.setFavoriteTopic(category.displayName, false)
                    },
                )
            }
            item {
                ProfileSection(title = "Block publishers & keywords", cardSurface = cardSurface) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "Hide exact matches from your feed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        BlockInput(
                            value = publisherId,
                            onValueChange = { publisherId = it },
                            label = "Publisher name",
                            onAdd = {
                                viewModel.blockPublisher(publisherId)
                                publisherId = ""
                            },
                        )
                        ChipList(
                            values = preferences.blockedPublisherIds,
                            onRemove = viewModel::unblockPublisher,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        BlockInput(
                            value = keyword,
                            onValueChange = { keyword = it },
                            label = "Keyword",
                            onAdd = {
                                viewModel.blockKeyword(keyword)
                                keyword = ""
                            },
                        )
                        ChipList(
                            values = preferences.blockedKeywords,
                            onRemove = viewModel::unblockKeyword,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LegalSettingsRoute(
    onBack: () -> Unit,
    onOpenUri: (String) -> Unit,
    modifier: Modifier = Modifier,
    canvas: Color,
    cardSurface: Color,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = { Text("Legal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal),
        ) {
            ProfileSection(title = "Policies", cardSurface = cardSurface) {
                ProfileNavRow(
                    icon = Icons.Filled.Security,
                    title = "Privacy policy",
                    onClick = { onOpenUri(LegalUrls.PRIVACY_POLICY) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Article,
                    title = "Terms of service",
                    onClick = { onOpenUri(LegalUrls.TERMS_OF_SERVICE) },
                    showDivider = true,
                )
                ProfileNavRow(
                    icon = Icons.Filled.Gavel,
                    title = "Report content",
                    subtitle = "Request a takedown",
                    onClick = { onOpenUri(LegalUrls.CONTENT_TAKEDOWN) },
                    showDivider = false,
                )
            }
        }
    }
}

@Composable
private fun QuickStatsCard(
    streakDays: Int,
    learnedToday: Int,
    cardSurface: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CardRadius),
        color = cardSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatChip(
                icon = Icons.Filled.LocalFireDepartment,
                value = streakDays.toString(),
                label = if (streakDays == 1) "day streak" else "day streak",
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(36.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            )
            StatChip(
                icon = Icons.Filled.MenuBook,
                value = "${learnedToday.coerceAtMost(DAILY_RITUAL_GOAL)}/$DAILY_RITUAL_GOAL",
                label = "learned today",
            )
        }
    }
}

@Composable
private fun StatChip(
    icon: ImageVector,
    value: String,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = FeedAccent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AccountHeader(
    authUser: AuthUser?,
    authError: String?,
    authRepository: AuthRepository,
    onAuthResult: (AuthResult) -> Unit,
    onSignOut: () -> Unit,
    cardSurface: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CardRadius),
        color = cardSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        if (authUser == null) {
            Column(
                modifier = Modifier.padding(Dimens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Sign in to sync settings across devices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                GoogleSignInButton(
                    authRepository = authRepository,
                    onResult = onAuthResult,
                )
                authError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(Dimens.CardPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val photoUrl = authUser.photoUrl
                if (!photoUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "Profile photo",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(BrandRed.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = (authUser.displayName?.firstOrNull() ?: 'U').uppercaseChar().toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrandRed,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = authUser.displayName ?: "Signed in",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = authUser.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = onSignOut,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Text("Sign out", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSection(
    title: String,
    cardSurface: Color,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.CardRadius),
            color = cardSurface,
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouch)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = FeedAccent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 52.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun <T> SegmentedControl(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        values.forEach { value ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) FeedAccent else Color.Transparent)
                    .clickable { onSelected(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(value),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> OptionPills(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.forEach { value ->
            val isSelected = value == selected
            Surface(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clickable { onSelected(value) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) FeedAccent else MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = label(value),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TopicPreferenceRow(
    category: NewsCategory,
    preferences: UserNewsPreferences,
    cardSurface: Color,
    onInterested: (Boolean) -> Unit,
    onHidden: (Boolean) -> Unit,
) {
    val interested = category.displayName in preferences.favoriteTopics
    val hidden = category in preferences.hiddenCategories
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.ChipRadius),
        color = cardSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = when {
                        interested -> "Boosted"
                        hidden -> "Hidden"
                        else -> "Default"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        interested -> FeedAccent
                        hidden -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Surface(
                modifier = Modifier.clickable { onInterested(!interested) },
                shape = RoundedCornerShape(8.dp),
                color = if (interested) FeedAccent else MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = if (interested) "Liked" else "Like",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (interested) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = { onHidden(!hidden) },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp),
            ) {
                Text(
                    text = if (hidden) "Show" else "Hide",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun BlockInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onAdd: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(Dimens.FieldRadius),
        )
        Button(
            onClick = onAdd,
            enabled = value.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = FeedAccent),
            shape = RoundedCornerShape(Dimens.FieldRadius),
            modifier = Modifier.heightIn(min = Dimens.MinTouch),
        ) {
            Text("Add")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipList(
    values: Set<String>,
    onRemove: (String) -> Unit,
) {
    if (values.isEmpty()) return
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.sorted().forEach { value ->
            Surface(
                modifier = Modifier.clickable { onRemove(value) },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = "$value  ×",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

object LegalUrls {
    const val PRIVACY_POLICY = "https://eyenewz.com/privacy"
    const val TERMS_OF_SERVICE = "https://eyenewz.com/terms"
    const val CONTENT_TAKEDOWN = "mailto:legal@eyenewz.com?subject=EyeNewz%20takedown"
}

package com.prod.contentnews.feature.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prod.contentnews.core.localization.LocalizedStrings
import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.ui.theme.Dimens
import com.prod.contentnews.ui.theme.feedAccentColor
import com.prod.contentnews.ui.theme.feedCanvasColor
import com.prod.contentnews.ui.theme.feedCardInkColor
import com.prod.contentnews.ui.theme.feedCardMutedColor
import com.prod.contentnews.ui.theme.feedCardSurfaceColor
import com.prod.contentnews.util.formatRelativeTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackHomeRoute(
    repository: FeedbackRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var composing by remember { mutableStateOf(false) }
    var composeError by remember { mutableStateOf<String?>(null) }
    val items by repository.items.collectAsState(initial = emptyList())
    val canvas = feedCanvasColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val strings = LocalizedStrings.forLanguage(AppLanguage.English)

    com.prod.contentnews.PlatformBackHandler(enabled = composing) {
        composing = false
    }

    if (composing) {
        FeedbackComposeScreen(
            onClose = { composing = false },
            onSubmit = { type, body, attachmentUri ->
                scope.launch {
                    runCatching {
                        repository.submit(type, body, attachmentUri)
                    }.onSuccess {
                        composing = false
                        snackbarHostState.showSnackbar(strings.feedbackSavedLocally)
                    }.onFailure { err ->
                        composeError = err.message?.takeIf { it.isNotBlank() }
                            ?: "Could not send feedback. Try again."
                    }
                }
            },
            submitError = composeError,
            onClearError = { composeError = null },
            strings = strings,
            modifier = modifier,
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.feedback,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                },
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(canvas)
                    .padding(horizontal = Dimens.ScreenHorizontal, vertical = 16.dp),
            ) {
                Button(
                    onClick = {
                        composeError = null
                        composing = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(
                        text = strings.newFeedback,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
    ) { padding ->
        if (items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = strings.feedbackEmptyTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.feedbackEmptyBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    horizontal = Dimens.ScreenHorizontal,
                    vertical = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    FeedbackListRow(item = item, ink = ink, muted = muted, accent = accent)
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun FeedbackListRow(
    item: FeedbackItem,
    ink: Color,
    muted: Color,
    accent: Color,
) {
    val surface = feedCardSurfaceColor()
    val typeLabel = FeedbackType.entries.find { it.name == item.type }?.label ?: item.type
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            Text(
                text = formatRelativeTime(item.createdAtEpochMs),
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.body,
            style = MaterialTheme.typography.bodyMedium,
            color = ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (!item.attachmentUri.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Attachment included",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackComposeScreen(
    onClose: () -> Unit,
    onSubmit: (FeedbackType, String, String?) -> Unit,
    strings: com.prod.contentnews.core.localization.AppStrings,
    submitError: String? = null,
    onClearError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val canvas = feedCanvasColor()
    val ink = feedCardInkColor()
    val muted = feedCardMutedColor()
    val accent = feedAccentColor()
    var type by remember { mutableStateOf<FeedbackType?>(null) }
    var body by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf<String?>(null) }
    var typeMenuOpen by remember { mutableStateOf(false) }
    val canSubmit = type != null && body.trim().length >= 8

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = canvas,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.sendFeedback,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                },
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(canvas)
                    .padding(horizontal = Dimens.ScreenHorizontal, vertical = 16.dp),
            ) {
                Button(
                    onClick = {
                        onClearError()
                        val selected = type ?: return@Button
                        onSubmit(selected, body, attachmentUri)
                    },
                    enabled = canSubmit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canSubmit) accent else muted.copy(alpha = 0.35f),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = muted.copy(alpha = 0.25f),
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    ),
                ) {
                    Text(
                        text = strings.submitFeedback,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.feedbackType,
                style = MaterialTheme.typography.labelLarge,
                color = muted,
            )
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, muted.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { typeMenuOpen = true }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = type?.label ?: "Select",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (type == null) muted else ink,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = muted,
                    )
                }
                DropdownMenu(
                    expanded = typeMenuOpen,
                    onDismissRequest = { typeMenuOpen = false },
                ) {
                    FeedbackType.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                type = option
                                typeMenuOpen = false
                            },
                            trailingIcon = {
                                if (type == option) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = accent)
                                }
                            },
                        )
                    }
                }
            }

            Text(
                text = strings.yourFeedback,
                style = MaterialTheme.typography.labelLarge,
                color = muted,
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it.take(2000) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp),
                placeholder = { Text("What should we know?", color = muted) },
                shape = RoundedCornerShape(12.dp),
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        attachmentUri = if (attachmentUri == null) {
                            "local://attachment-stub"
                        } else {
                            null
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.AttachFile,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (attachmentUri == null) {
                        strings.attachMedia
                    } else {
                        "Media attached ┬╖ tap to remove"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                )
            }

            HorizontalDivider(color = muted.copy(alpha = 0.2f))
            if (!submitError.isNullOrBlank()) {
                Text(
                    text = submitError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = "Your note goes to the TooBrief team inbox.",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

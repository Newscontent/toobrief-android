package com.prod.contentnews.platform

import androidx.compose.runtime.Composable

/**
 * Returns a lambda that requests OS notification permission (Android 13+).
 * [onResult] is invoked with whether permission is granted (true on pre-13 / iOS no-op).
 */
@Composable
expect fun rememberNotificationPermissionRequester(
    onResult: (granted: Boolean) -> Unit,
): () -> Unit

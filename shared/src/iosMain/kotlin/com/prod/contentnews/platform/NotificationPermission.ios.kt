package com.prod.contentnews.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

@Composable
actual fun rememberNotificationPermissionRequester(
    onResult: (granted: Boolean) -> Unit,
): () -> Unit {
    val callback = rememberUpdatedState(onResult)
    return remember {
        { callback.value(true) }
    }
}

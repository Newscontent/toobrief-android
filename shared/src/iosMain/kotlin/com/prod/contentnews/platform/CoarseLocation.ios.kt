package com.prod.contentnews.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberCoarseLocationRequester(
    onResult: (city: String?, state: String?) -> Unit,
): () -> Unit = remember {
    { onResult(null, null) }
}

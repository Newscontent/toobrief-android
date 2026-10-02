package com.prod.contentnews.platform

import androidx.compose.runtime.Composable

/** One-shot coarse location → city/state strings (no continuous tracking). */
@Composable
expect fun rememberCoarseLocationRequester(
    onResult: (city: String?, state: String?) -> Unit,
): () -> Unit

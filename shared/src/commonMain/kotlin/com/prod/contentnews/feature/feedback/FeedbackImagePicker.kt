package com.prod.contentnews.feature.feedback

import androidx.compose.runtime.Composable

/**
 * Returns a launcher that opens the platform image picker.
 * [onPicked] receives a local URI/path string, or null if cancelled / unsupported.
 */
@Composable
expect fun rememberFeedbackImagePicker(onPicked: (String?) -> Unit): () -> Unit

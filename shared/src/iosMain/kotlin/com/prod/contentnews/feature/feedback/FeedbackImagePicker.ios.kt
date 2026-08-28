package com.prod.contentnews.feature.feedback

import androidx.compose.runtime.Composable

@Composable
actual fun rememberFeedbackImagePicker(onPicked: (String?) -> Unit): () -> Unit {
    // Stub until Photos picker is wired on iOS.
    return { onPicked(null) }
}

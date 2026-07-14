package com.prod.contentnews.util

import androidx.compose.runtime.Composable

@Composable
expect fun rememberVideoAutoplayEnabled(videoWifiOnly: Boolean): Boolean

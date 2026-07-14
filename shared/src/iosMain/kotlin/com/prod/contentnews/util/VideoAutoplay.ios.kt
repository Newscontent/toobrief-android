package com.prod.contentnews.util

import androidx.compose.runtime.Composable

@Composable
actual fun rememberVideoAutoplayEnabled(videoWifiOnly: Boolean): Boolean = !videoWifiOnly

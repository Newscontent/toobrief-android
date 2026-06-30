package com.prod.contentnews

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController

fun MainViewController() = ComposeUIViewController {
    val dependencies = remember { createIosAppDependencies() }
    App(dependencies)
}

package com.prod.contentnews.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Network.nw_interface_type_wifi
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.Network.nw_path_uses_interface_type
import platform.darwin.dispatch_get_main_queue

/**
 * Watches the current network path so "autoplay on Wi-Fi only" is honoured.
 *
 * Kotlin/Native does not expose Apple's Objective-C `NWPathMonitor` class — only the
 * underlying C `nw_path_monitor_*` API — so this is written against that. The monitor
 * is pinned to the main queue because the update handler writes Compose state, which
 * must not happen off the main thread.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberVideoAutoplayEnabled(videoWifiOnly: Boolean): Boolean {
    if (!videoWifiOnly) return true
    var onWifi by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val monitor = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(monitor) { path ->
            onWifi = nw_path_get_status(path) == nw_path_status_satisfied &&
                nw_path_uses_interface_type(path, nw_interface_type_wifi)
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
        onDispose { nw_path_monitor_cancel(monitor) }
    }
    return onWifi
}

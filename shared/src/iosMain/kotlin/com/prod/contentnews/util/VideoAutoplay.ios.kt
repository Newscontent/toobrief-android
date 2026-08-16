package com.prod.contentnews.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Network.NWInterfaceTypeWifi
import platform.Network.NWPathMonitor
import platform.Network.NWPathStatusSatisfied
import platform.darwin.dispatch_queue_create

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberVideoAutoplayEnabled(videoWifiOnly: Boolean): Boolean {
    if (!videoWifiOnly) return true
    var onWifi by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val monitor = NWPathMonitor()
        val queue = dispatch_queue_create("eyenewz.wifi", null)
        monitor.pathUpdateHandler = { path ->
            onWifi = path.status == NWPathStatusSatisfied &&
                path.usesInterfaceType(NWInterfaceTypeWifi)
        }
        monitor.startWithQueue(queue)
        onDispose { monitor.cancel() }
    }
    return onWifi
}

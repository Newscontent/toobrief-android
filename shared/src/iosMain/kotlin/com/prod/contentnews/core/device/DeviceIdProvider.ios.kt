package com.prod.contentnews.core.device

actual class DeviceIdProvider {
    actual suspend fun deviceId(): String = "anonymous"
}

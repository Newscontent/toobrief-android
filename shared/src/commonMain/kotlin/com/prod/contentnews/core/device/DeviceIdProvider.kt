package com.prod.contentnews.core.device

expect class DeviceIdProvider {
    suspend fun deviceId(): String
}

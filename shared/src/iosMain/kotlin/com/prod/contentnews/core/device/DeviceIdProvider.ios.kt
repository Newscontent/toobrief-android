package com.prod.contentnews.core.device

import kotlin.concurrent.Volatile
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUUID

actual class DeviceIdProvider {
    @Volatile
    private var cachedDeviceId: String? = null

    actual suspend fun deviceId(): String {
        cachedDeviceId?.let { return it }
        val defaults = NSUserDefaults.standardUserDefaults
        val existing = defaults.stringForKey(DEVICE_ID_KEY)
            ?: defaults.stringForKey(LEGACY_DEVICE_ID_KEY)?.also {
                defaults.setObject(it, DEVICE_ID_KEY)
                defaults.removeObjectForKey(LEGACY_DEVICE_ID_KEY)
            }
        if (!existing.isNullOrBlank()) {
            cachedDeviceId = existing
            return existing
        }
        val created = NSUUID().UUIDString?.takeIf { it.isNotBlank() }
            ?: "ios-${kotlin.time.Clock.System.now().toEpochMilliseconds()}"
        defaults.setObject(created, DEVICE_ID_KEY)
        cachedDeviceId = created
        return created
    }

    private companion object {
        const val DEVICE_ID_KEY = "toobrief_device_id"
        const val LEGACY_DEVICE_ID_KEY = "eyenewz_device_id"
    }
}

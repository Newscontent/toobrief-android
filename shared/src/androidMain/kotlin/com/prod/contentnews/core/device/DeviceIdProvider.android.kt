package com.prod.contentnews.core.device

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.deviceIdentityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "device_identity",
)

private val DEVICE_ID_KEY = stringPreferencesKey("device_id")

actual class DeviceIdProvider(
    context: Context,
) {
    private val dataStore = context.applicationContext.deviceIdentityDataStore

    @Volatile
    private var cachedDeviceId: String? = null
    private val identityMutex = Mutex()

    actual suspend fun deviceId(): String = identityMutex.withLock {
        cachedDeviceId?.let { return@withLock it }
        val resolved = dataStore.data
            .map { preferences -> preferences[DEVICE_ID_KEY] }
            .first()
        if (!resolved.isNullOrBlank()) {
            cachedDeviceId = resolved
            return@withLock resolved
        }
        val created = UUID.randomUUID().toString()
        dataStore.edit { preferences ->
            preferences[DEVICE_ID_KEY] = created
        }
        cachedDeviceId = created
        created
    }

    suspend fun rotateIdentity() = identityMutex.withLock {
        val next = UUID.randomUUID().toString()
        dataStore.edit { it[DEVICE_ID_KEY] = next }
        cachedDeviceId = next
    }
}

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

    actual suspend fun deviceId(): String {
        cachedDeviceId?.let { return it }
        val resolved = dataStore.data
            .map { preferences -> preferences[DEVICE_ID_KEY] }
            .first()
        if (!resolved.isNullOrBlank()) {
            cachedDeviceId = resolved
            return resolved
        }
        val created = UUID.randomUUID().toString()
        dataStore.edit { preferences ->
            preferences[DEVICE_ID_KEY] = created
        }
        cachedDeviceId = created
        return created
    }
}

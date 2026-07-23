package com.prod.contentnews.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prod.contentnews.core.domain.NotificationInboxRepository
import com.prod.contentnews.core.model.InboxNotification
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.notificationInboxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notification_inbox",
)

class DataStoreNotificationInboxRepository(
    context: Context,
) : NotificationInboxRepository {
    private val dataStore = context.applicationContext.notificationInboxDataStore
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val notifications: Flow<List<InboxNotification>> =
        dataStore.data
            .catch { throwable ->
                if (throwable is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw throwable
                }
            }
            .map { preferences ->
                decodeList(preferences[Keys.inboxJson])
            }

    override suspend fun add(notification: InboxNotification) {
        dataStore.edit { preferences ->
            val current = decodeList(preferences[Keys.inboxJson])
            val withoutDup = current.filterNot { it.id == notification.id }
            val next = (listOf(notification) + withoutDup).take(MAX_ITEMS)
            preferences[Keys.inboxJson] = json.encodeToString(
                ListSerializer(InboxNotification.serializer()),
                next,
            )
        }
    }

    override suspend fun markRead(id: String) {
        dataStore.edit { preferences ->
            val current = decodeList(preferences[Keys.inboxJson])
            val next = current.map { item ->
                if (item.id == id) item.copy(isRead = true) else item
            }
            preferences[Keys.inboxJson] = json.encodeToString(
                ListSerializer(InboxNotification.serializer()),
                next,
            )
        }
    }

    override suspend fun clearAll() {
        dataStore.edit { preferences ->
            preferences[Keys.inboxJson] = "[]"
        }
    }

    private fun decodeList(raw: String?): List<InboxNotification> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(InboxNotification.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private object Keys {
        val inboxJson = stringPreferencesKey("inbox_json")
    }

    private companion object {
        const val MAX_ITEMS = 100
    }
}

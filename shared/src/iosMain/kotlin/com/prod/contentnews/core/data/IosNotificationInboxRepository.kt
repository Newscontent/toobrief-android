package com.prod.contentnews.core.data

import com.prod.contentnews.core.domain.NotificationInboxRepository
import com.prod.contentnews.core.model.InboxNotification
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import platform.Foundation.NSUserDefaults

class IosNotificationInboxRepository : NotificationInboxRepository {
    private val defaults = NSUserDefaults.standardUserDefaults
    private val items = MutableStateFlow(load())

    override val notifications: Flow<List<InboxNotification>> = items

    override suspend fun add(notification: InboxNotification) {
        val withoutDup = items.value.filterNot { it.id == notification.id }
        persist((listOf(notification) + withoutDup).take(MAX_ITEMS))
    }

    override suspend fun markRead(id: String) {
        persist(
            items.value.map { item ->
                if (item.id == id) item.copy(isRead = true) else item
            },
        )
    }

    override suspend fun clearAll() {
        persist(emptyList())
    }

    private fun persist(next: List<InboxNotification>) {
        items.value = next
        runCatching {
            defaults.setObject(
                json.encodeToString(ListSerializer(InboxNotification.serializer()), next),
                INBOX_KEY,
            )
        }
    }

    private fun load(): List<InboxNotification> {
        val raw = defaults.stringForKey(INBOX_KEY)
            ?: defaults.stringForKey(LEGACY_INBOX_KEY)?.also {
                defaults.setObject(it, INBOX_KEY)
                defaults.removeObjectForKey(LEGACY_INBOX_KEY)
            }
            ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(InboxNotification.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val INBOX_KEY = "toobrief_notification_inbox_json"
        const val LEGACY_INBOX_KEY = "eyenewz_notification_inbox_json"
        const val MAX_ITEMS = 100
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

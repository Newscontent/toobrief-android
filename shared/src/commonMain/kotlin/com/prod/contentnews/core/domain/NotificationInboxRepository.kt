package com.prod.contentnews.core.domain

import com.prod.contentnews.core.model.InboxNotification
import kotlinx.coroutines.flow.Flow

interface NotificationInboxRepository {
    val notifications: Flow<List<InboxNotification>>

    suspend fun add(notification: InboxNotification)

    suspend fun markRead(id: String)

    suspend fun clearAll()
}

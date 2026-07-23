package com.prod.contentnews.core.model

import kotlinx.serialization.Serializable

@Serializable
data class InboxNotification(
    val id: String,
    val title: String,
    val body: String,
    val articleId: String = "",
    val imageUrl: String = "",
    val receivedAtEpochMillis: Long,
    val isRead: Boolean = false,
)

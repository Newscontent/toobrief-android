package com.prod.contentnews.feature.feedback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.Clock

/**
 * In-memory fallback (iOS / tests). Android uses DataStore persistence.
 */
class InMemoryFeedbackRepository : FeedbackRepository {
    private val state = MutableStateFlow<List<FeedbackItem>>(emptyList())

    override val items: Flow<List<FeedbackItem>> = state.asStateFlow()

    override suspend fun submit(
        type: FeedbackType,
        body: String,
        attachmentUri: String?,
    ): FeedbackItem {
        val now = Clock.System.now().toEpochMilliseconds()
        val item = FeedbackItem(
            id = "fb-$now-${body.hashCode().toUInt()}",
            type = type.name,
            body = body.trim(),
            attachmentUri = attachmentUri,
            createdAtEpochMs = now,
            status = "local",
        )
        state.update { current -> (listOf(item) + current).take(MAX_ITEMS) }
        return item
    }

    private companion object {
        const val MAX_ITEMS = 50
    }
}

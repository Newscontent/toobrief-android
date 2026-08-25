package com.prod.contentnews.feature.feedback

import kotlinx.coroutines.flow.Flow

/**
 * Local-first feedback store. Swap [submit] to call POST /v1/feedback later
 * without changing the compose UI.
 */
interface FeedbackRepository {
    val items: Flow<List<FeedbackItem>>

    suspend fun submit(
        type: FeedbackType,
        body: String,
        attachmentUri: String? = null,
    ): FeedbackItem
}

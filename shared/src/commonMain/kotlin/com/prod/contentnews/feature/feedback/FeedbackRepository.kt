package com.prod.contentnews.feature.feedback

import kotlinx.coroutines.flow.Flow

/**
 * Device-local feedback store. Shape is intentional so a future
 * `POST /v1/feedback` implementation can replace persistence without UI rewrites.
 */
interface FeedbackRepository {
    val items: Flow<List<FeedbackItem>>

    suspend fun submit(
        type: FeedbackType,
        body: String,
        attachmentUri: String? = null,
    ): FeedbackItem
}

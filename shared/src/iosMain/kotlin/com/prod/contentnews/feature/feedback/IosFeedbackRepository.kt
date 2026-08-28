package com.prod.contentnews.feature.feedback

import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.Clock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import platform.Foundation.NSUserDefaults

class IosFeedbackRepository : FeedbackRepository {
    private val defaults = NSUserDefaults.standardUserDefaults
    private val state = MutableStateFlow(load())

    override val items: Flow<List<FeedbackItem>> = state

    override suspend fun submit(
        type: FeedbackType,
        body: String,
        attachmentUri: String?,
    ): FeedbackItem {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Feedback body required" }
        val item = FeedbackItem(
            id = "fb-${Clock.System.now().toEpochMilliseconds()}-${Random.nextInt(1000, 9999)}",
            type = type.name,
            body = trimmed,
            attachmentUri = attachmentUri?.takeIf { it.isNotBlank() },
            createdAtEpochMs = Clock.System.now().toEpochMilliseconds(),
            status = "local",
        )
        persist((listOf(item) + state.value).take(MAX_ITEMS))
        return item
    }

    private fun persist(next: List<FeedbackItem>) {
        state.value = next
        runCatching {
            defaults.setObject(
                json.encodeToString(ListSerializer(FeedbackItem.serializer()), next),
                KEY,
            )
        }
    }

    private fun load(): List<FeedbackItem> {
        val raw = defaults.stringForKey(KEY) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(FeedbackItem.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY = "eyenewz_feedback_items_json"
        const val MAX_ITEMS = 100
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

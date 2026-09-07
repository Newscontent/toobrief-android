package com.prod.contentnews.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prod.contentnews.feature.feedback.FeedbackItem
import com.prod.contentnews.feature.feedback.FeedbackRepository
import com.prod.contentnews.feature.feedback.FeedbackType
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.feedbackDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_feedback",
)

class DataStoreFeedbackRepository(
    context: Context,
    private val deviceIdProvider: suspend () -> String = { "anonymous" },
    private val remoteSubmit: (suspend (
        deviceId: String,
        type: String,
        body: String,
        attachmentUri: String?,
    ) -> String?)? = null,
) : FeedbackRepository {
    private val dataStore = context.applicationContext.feedbackDataStore
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val items: Flow<List<FeedbackItem>> =
        dataStore.data
            .catch { throwable ->
                if (throwable is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw throwable
                }
            }
            .map { preferences ->
                decodeList(preferences[Keys.feedbackJson])
            }

    override suspend fun submit(
        type: FeedbackType,
        body: String,
        attachmentUri: String?,
    ): FeedbackItem {
        val trimmed = body.trim()
        val deviceId = deviceIdProvider().ifBlank { "anonymous" }
        val remote = remoteSubmit
        val serverId = if (remote != null) {
            remote(deviceId, type.name, trimmed, attachmentUri)
                ?: error("Could not reach TooBrief. Check your connection and try again.")
        } else {
            null
        }
        val now = Clock.System.now().toEpochMilliseconds()
        val item = FeedbackItem(
            id = serverId ?: UUID.randomUUID().toString(),
            type = type.name,
            body = trimmed,
            attachmentUri = attachmentUri,
            createdAtEpochMs = now,
            status = if (serverId != null) "submitted" else "local",
        )
        dataStore.edit { preferences ->
            val current = decodeList(preferences[Keys.feedbackJson])
            val next = (listOf(item) + current).take(MAX_ITEMS)
            preferences[Keys.feedbackJson] = json.encodeToString(
                ListSerializer(FeedbackItem.serializer()),
                next,
            )
        }
        return item
    }

    private fun decodeList(raw: String?): List<FeedbackItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(FeedbackItem.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private object Keys {
        val feedbackJson = stringPreferencesKey("feedback_json")
    }

    private companion object {
        const val MAX_ITEMS = 50
    }
}
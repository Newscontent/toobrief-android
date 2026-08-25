package com.prod.contentnews.feature.feed

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedLoadErrorsTest {
    @Test
    fun neverExposesApiKeySetupInstructions() {
        val message = formatFeedLoadError(
            "News server rejected the app API key (401). Set NEWS_API_KEY in local.properties",
        )
        assertFalse(message.contains("local.properties", ignoreCase = true))
        assertFalse(message.contains("NEWS_API_KEY", ignoreCase = true))
    }

    @Test
    fun mapsRoomMigrationToActionableMessage() {
        val message = formatFeedLoadError("Room cannot verify the data integrity")
        assertTrue(message.contains("cache", ignoreCase = true))
    }
}

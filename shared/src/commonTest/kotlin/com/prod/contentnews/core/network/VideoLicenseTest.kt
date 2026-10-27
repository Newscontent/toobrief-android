package com.prod.contentnews.core.network

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoLicenseTest {
    @Test
    fun youtubeEmbedLicenseIsSupportedAsMetadata() {
        val license = Json.decodeFromString<ContentLicense>("\"YouTubeEmbed\"")
        assertEquals(ContentLicense.YouTubeEmbed, license)
        assertEquals("MetadataOnly", license.toClientRightsDetail())
    }
}

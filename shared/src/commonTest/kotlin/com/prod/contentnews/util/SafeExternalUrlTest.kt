package com.prod.contentnews.util

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SafeExternalUrlTest {
    @Test
    fun allowsHttpsPublisherLinks() {
        assertTrue(SafeExternalUrl.isSafeBrowsableUrl("https://www.thehindu.com/news/article"))
    }

    @Test
    fun rejectsJavascriptScheme() {
        assertFalse(SafeExternalUrl.isSafeBrowsableUrl("javascript:alert(1)"))
    }

    @Test
    fun rejectsIntentScheme() {
        assertFalse(SafeExternalUrl.isSafeBrowsableUrl("intent://evil#Intent;scheme=https;end"))
    }

    @Test
    fun rejectsPrivateHosts() {
        assertFalse(SafeExternalUrl.isSafeMediaUrl("https://127.0.0.1/image.jpg"))
        assertFalse(SafeExternalUrl.isSafeMediaUrl("https://192.168.0.10/image.jpg"))
    }

    @Test
    fun allowsMailtoLinks() {
        assertTrue(SafeExternalUrl.isSafeBrowsableUrl("mailto:support@toobrief.com"))
    }

    @Test
    fun allowsYouTubeEmbedNavigation() {
        assertTrue(SafeExternalUrl.isAllowedYouTubeEmbedNavigation("https://www.youtube.com/embed/abc123"))
        assertFalse(SafeExternalUrl.isAllowedYouTubeEmbedNavigation("https://evil.example/phish"))
    }
}

package com.prod.contentnews.util

import com.prod.contentnews.core.model.*
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoEligibilityTest {
    private val video = Article(id="clip", headline="A complete publisher news video headline", summary="A publisher news clip is available.",
        originalUrl="https://www.youtube.com/shorts/abcdefghijk", publisher=Publisher("source","Source","https://example.com"),
        publishedAtEpochMillis=1, category=NewsCategory.WorldNews, readingTimeMinutes=1, mediaType="video",
        videoUrl="https://www.youtube.com/shorts/abcdefghijk", summaryOrigin="video_metadata", videoDurationMs=180_000)
    @Test fun cachedUnknownClipsCannotReturnToThePublishedVideoQueue() {
        assertTrue(video.hasLaunchReadyVideo())
        assertFalse(video.copy(summaryOrigin=null).hasLaunchReadyVideo())
        assertFalse(video.copy(videoDurationMs=null).hasLaunchReadyVideo())
        assertFalse(video.copy(videoDurationMs=180_001).hasLaunchReadyVideo())
        assertFalse(video.copy(contentLanguage="hi").hasLaunchReadyVideo())
    }
    @Test fun directPreviewLimitsAreSeparate() {
        val direct=video.copy(videoUrl="https://example.com/clip.mp4",summaryOrigin="blink70",videoDurationMs=15_000)
        assertTrue(direct.hasLaunchReadyVideo())
        assertFalse(direct.copy(videoDurationMs=15_001).hasLaunchReadyVideo())
    }
    @Test fun withdrawnGeneratedClaimsAreNotFeedContent() {
        val held=video.copy(mediaType="image",summaryOrigin="editorial_withdrawn",summary="This brief is under editorial review.")
        assertFalse(held.hasFeedReadyBrief())
        assertTrue(held.feedBodyText().contains("editorial review"))
    }
}

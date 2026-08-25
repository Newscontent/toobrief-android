package com.prod.contentnews.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedHubTest {
    @Test
    fun englishStripStartsWithTrending() {
        val labels = FeedHub.stripLabelsForFeed(emptySet(), AppLanguage.English)
        assertEquals(FeedHub.TRENDING_LABEL, labels.first())
        assertFalse("New AI Models" in labels)
        val videosIndex = labels.indexOf(FeedHub.VIDEOS_LABEL)
        assertTrue(videosIndex >= 0)
        assertTrue(labels.indexOf(FeedHub.Local.displayName) > videosIndex)
        assertTrue(labels.indexOf(FeedHub.World.displayName) > videosIndex)
        assertTrue(FeedHub.HowToUseAi.displayName in labels)
    }

    @Test
    fun legacyNewAiModelsNameMapsToTechnology() {
        assertEquals(FeedHub.Technology, FeedHub.fromDisplayName("New AI Models"))
        assertEquals(FeedHub.Technology, FeedHub.fromDisplayName("Technology"))
        assertEquals(FeedHub.HowToUseAi, FeedHub.fromDisplayName("AI Learning"))
        assertEquals(FeedHub.HowToUseAi, FeedHub.fromDisplayName("How to Use AI"))
    }

    @Test
    fun technologyHubGroupsDeviceAndPlatformLanes() {
        assertTrue(NewsCategory.Technology in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Gadgets in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Internet in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Telecom in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Automotive in FeedHub.Technology.categories)
    }
}

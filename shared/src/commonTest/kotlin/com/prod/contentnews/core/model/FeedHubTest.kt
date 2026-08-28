package com.prod.contentnews.core.model

import com.prod.contentnews.feature.feed.buildFeedTopicLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedHubTest {
    @Test
    fun englishStripMatchesProductCategories() {
        val labels = FeedHub.stripLabelsForFeed(emptySet(), AppLanguage.English)
        assertEquals(
            listOf(
                FeedHub.TRENDING_LABEL,
                FeedHub.DailyRitual.displayName,
                FeedHub.General.displayName,
                FeedHub.EntertainmentNews.displayName,
                FeedHub.Sports.displayName,
                FeedHub.Technology.displayName,
                FeedHub.PoliticsNews.displayName,
            ),
            labels,
        )
        assertFalse("Videos" in labels)
        assertFalse("Local" in labels)
        assertFalse("India" in labels)
        assertFalse("World" in labels)
        assertFalse("Policy" in labels)
        assertFalse("More" in labels)
    }

    @Test
    fun legacyNewAiModelsNameMapsToTechnology() {
        assertEquals(FeedHub.Technology, FeedHub.fromDisplayName("New AI Models"))
        assertEquals(FeedHub.Technology, FeedHub.fromDisplayName("Technology"))
        assertEquals(FeedHub.HowToUseAi, FeedHub.fromDisplayName("AI Learning"))
        assertEquals(FeedHub.HowToUseAi, FeedHub.fromDisplayName("How to Use AI"))
        assertEquals(FeedHub.PoliticsNews, FeedHub.fromDisplayName("Policy"))
        assertEquals(FeedHub.EntertainmentNews, FeedHub.fromDisplayName("Cinema"))
        assertEquals(FeedHub.BusinessNews, FeedHub.fromDisplayName("Money"))
        assertEquals(FeedHub.Technology, FeedHub.fromDisplayName(FeedHub.TECH_AND_AI_LABEL))
    }

    @Test
    fun technologyHubGroupsDeviceAndPlatformLanes() {
        assertTrue(NewsCategory.Technology in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Gadgets in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Internet in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Telecom in FeedHub.Technology.categories)
        assertTrue(NewsCategory.Automotive in FeedHub.Technology.categories)
        assertTrue(NewsCategory.ArtificialIntelligence in FeedHub.techAndAiCategories)
        assertTrue(NewsCategory.Technology in FeedHub.techAndAiCategories)
    }

    @Test
    fun buildFeedTopicLabelsDoesNotAppendMore() {
        val labels = buildFeedTopicLabels(
            favoriteTopics = emptySet(),
            showAllTopics = false,
            language = AppLanguage.English,
            region = NewsRegion.India,
        )
        assertFalse("More" in labels)
        assertEquals(7, labels.size)
    }
}

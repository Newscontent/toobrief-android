package com.prod.contentnews.feature.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.DiscoverCategory
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.RssTier
import com.prod.contentnews.core.network.VernacularRssCatalog
import com.prod.contentnews.core.model.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeedTopicFilterTest {
    @Test
    fun discoverChipLoadsBackendCategoryQuery() {
        val query = feedQueryForTopic(DiscoverCategory.Cybersecurity.label)
        assertEquals(NewsCategory.Cybersecurity.name, query.categories)
        assertEquals("image", query.contentType)
    }

    @Test
    fun aiLearningUsesHowToUseAiCategoriesNotMediaStackBucket() {
        val query = feedQueryForTopic(DiscoverCategory.AiLearning.label)
        assertEquals(
            "${NewsCategory.Education.name},${NewsCategory.DeveloperTools.name}",
            query.categories,
        )
    }

    @Test
    fun gadgetsAutomotiveClimateTelecomAreMapped() {
        assertEquals(NewsCategory.Gadgets.name, feedQueryForTopic(DiscoverCategory.Gadgets.label).categories)
        assertEquals(NewsCategory.Automotive.name, feedQueryForTopic(DiscoverCategory.Automotive.label).categories)
        assertEquals(NewsCategory.Climate.name, feedQueryForTopic(DiscoverCategory.Climate.label).categories)
        assertEquals(NewsCategory.Telecom.name, feedQueryForTopic(DiscoverCategory.Telecom.label).categories)
    }

    @Test
    fun trendingHomeDoesNotSendACategoryFilter() {
        val query = feedQueryForTopic(FeedHub.TRENDING_LABEL)
        assertEquals("", query.categories)
        assertEquals("image", query.contentType)
    }

    @Test
    fun legacyMixAliasStillMapsToTrendingHomeQuery() {
        assertTrue(isTrendingHomeTopic("Mix"))
        assertTrue(isTrendingHomeTopic("For You"))
        assertEquals("", feedQueryForTopic("Mix").categories)
    }

    @Test
    fun vernacularFeedsHonorExplicitState() {
        val feeds = VernacularRssCatalog.feedsFor(
            language = AppLanguage.Telugu,
            city = null,
            state = "Telangana",
        )
        assertTrue(feeds.isNotEmpty())
    }

    @Test
    fun cityAwareFeedsPreferLocalSources() {
        val feeds = VernacularRssCatalog.feedsFor(AppLanguage.Kannada, "Bengaluru")
        assertTrue(feeds.size in 1..14)
        assertTrue(feeds.any { it.tier == RssTier.Local })
        val localCount = feeds.count { it.tier == RssTier.Local }
        val nationalCount = feeds.count { it.tier == RssTier.National }
        assertTrue(
            localCount >= nationalCount,
            "city-aware mix should prefer local over national ($localCount local vs $nationalCount national)",
        )
    }

    @Test
    fun localHubPrefersCityMatchedStories() {
        val prefs = UserNewsPreferences(
            region = NewsRegion.India,
            city = "Pune",
            state = "Maharashtra",
        )
        val pune = Article(
            id = "pune",
            headline = "Pune rain alert",
            summary = "Heavy rain in Pune.",
            originalUrl = "https://example.com/pune",
            publisher = Publisher("toi", "TOI", "https://example.com"),
            publishedAtEpochMillis = 1L,
            category = NewsCategory.DistrictNews,
            readingTimeMinutes = 1,
            imageUrl = "https://example.com/pune.jpg",
            geoScope = GeoScope.Hyperlocal,
            geoCity = "Pune",
            geoState = "Maharashtra",
            countryCode = "in",
        )
        val mumbai = Article(
            id = "mumbai",
            headline = "Mumbai traffic",
            summary = "Traffic jam in Mumbai.",
            originalUrl = "https://example.com/mumbai",
            publisher = Publisher("toi", "TOI", "https://example.com"),
            publishedAtEpochMillis = 1L,
            category = NewsCategory.DistrictNews,
            readingTimeMinutes = 1,
            imageUrl = "https://example.com/mumbai.jpg",
            geoScope = GeoScope.Local,
            geoCity = "Mumbai",
            geoState = "Maharashtra",
            countryCode = "in",
        )
        val filtered = filterArticlesByTopic(
            articles = listOf(mumbai, pune),
            topic = FeedHub.Local.displayName,
            preferences = prefs,
        )
        assertEquals("pune", filtered.first().id)
        assertTrue(filtered.any { it.id == "mumbai" })
    }
}

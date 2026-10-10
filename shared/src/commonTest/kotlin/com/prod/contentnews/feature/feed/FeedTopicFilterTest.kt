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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedTopicFilterTest {
    @Test
    fun primaryStripIsMediastackAligned() {
        val labels = buildFeedTopicLabels(
            favoriteTopics = emptySet(),
            showAllTopics = false,
            language = AppLanguage.English,
            region = NewsRegion.India,
        )
        assertEquals(FeedHub.primaryStripLabels, labels)
        assertTrue(FeedHub.TRENDING_LABEL in labels)
        assertTrue(FeedHub.DailyRitual.displayName in labels)
        assertFalse(FeedHub.VIDEOS_LABEL in labels)
        assertTrue(FeedHub.TRENDING_AI_LABEL in labels)
        assertTrue(FeedHub.ExamAndCurrentAffairs.displayName in labels)
        assertTrue(FeedHub.JobsAndCareers.displayName in labels)
        assertTrue(FeedHub.PoliticsNews.displayName in labels)
        assertTrue(FeedHub.Local.displayName !in labels)
        assertTrue(FeedHub.India.displayName !in labels)
        assertTrue(FeedHub.Money.displayName !in labels)
        assertTrue(FeedHub.TECH_AND_AI_LABEL !in labels)
        assertTrue("More" !in labels)
    }

    @Test
    fun techAndAiCombinesTechnologyAndAiCategories() {
        val query = feedQueryForTopic(FeedHub.TECH_AND_AI_LABEL)
        assertTrue(query.categories.contains(NewsCategory.Technology.name))
        assertTrue(query.categories.contains(NewsCategory.ArtificialIntelligence.name))
    }

    @Test
    fun trendingAiQueriesAiCategoriesOnly() {
        val query = feedQueryForTopic(FeedHub.TRENDING_AI_LABEL)
        assertTrue(query.categories.contains(NewsCategory.ArtificialIntelligence.name))
        assertTrue(query.categories.contains(NewsCategory.OpenAI.name))
        assertTrue(!query.categories.contains(NewsCategory.Gadgets.name))
    }

    @Test
    fun mediastackChipsMapToTooBriefCategories() {
        assertEquals(NewsCategory.DistrictNews.name, feedQueryForTopic(FeedHub.GENERAL_LABEL).categories)
        assertEquals(FeedHub.BusinessNews.categories.map { it.name }.toSet(), feedQueryForTopic(FeedHub.BUSINESS_LABEL).categories.split(',').toSet())
        assertEquals(FeedHub.HealthNews.categories.map { it.name }.toSet(), feedQueryForTopic(FeedHub.HEALTH_LABEL).categories.split(',').toSet())
        assertEquals(FeedHub.ScienceNews.categories.map { it.name }.toSet(), feedQueryForTopic(FeedHub.SCIENCE_LABEL).categories.split(',').toSet())
        assertEquals(NewsCategory.Sports.name, feedQueryForTopic(FeedHub.SPORTS_LABEL).categories)
    }

    @Test
    fun hotStripHubsRequestFullCategorySets() {
        val entertainment = feedQueryForTopic(FeedHub.ENTERTAINMENT_LABEL).categories
        assertTrue(entertainment.contains(NewsCategory.Entertainment.name))
        assertTrue(entertainment.contains(NewsCategory.Bollywood.name))

        val technology = feedQueryForTopic(FeedHub.TECHNOLOGY_LABEL).categories
        assertTrue(technology.contains(NewsCategory.Technology.name))
        assertTrue(technology.contains(NewsCategory.ArtificialIntelligence.name))

        val politics = feedQueryForTopic(FeedHub.POLITICS_LABEL).categories
        assertTrue(politics.contains(NewsCategory.GovernmentPolicies.name))
        assertTrue(politics.contains(NewsCategory.GovernmentSchemes.name))

        val jobs = feedQueryForTopic(FeedHub.JobsAndCareers.displayName).categories
        assertTrue(jobs.contains(NewsCategory.Jobs.name))
        assertTrue(jobs.contains(NewsCategory.Hiring.name))
    }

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

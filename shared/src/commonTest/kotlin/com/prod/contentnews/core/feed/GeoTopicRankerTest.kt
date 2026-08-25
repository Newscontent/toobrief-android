package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeoTopicRankerTest {
    @Test
    fun indiaUserSeesCityStoryBeforeWorldFinance() {
        val prefs = UserNewsPreferences(
            region = NewsRegion.India,
            city = "Pune",
            state = "Maharashtra",
            favoriteTopics = setOf("FinTech", "Finance"),
        )
        val local = article("local", "Pune metro extension opens", NewsCategory.DistrictNews, GeoScope.Local, "in")
        val national = article("nat", "Union Budget highlights", NewsCategory.GovernmentPolicies, GeoScope.National, "in")
        val world = article("world", "Fed holds rates", NewsCategory.Finance, GeoScope.World, "us")
        val ranked = GeoTopicRanker.rankForYou(listOf(world, national, local), prefs)
        assertEquals("local", ranked.first().id)
        assertTrue(ranked.map { it.id }.containsAll(listOf("local", "nat", "world")))
    }

    @Test
    fun localStoriesDoNotCrowdOutNationalForYou() {
        val prefs = UserNewsPreferences(
            region = NewsRegion.India,
            city = "Pune",
            state = "Maharashtra",
        )
        val locals = (1..12).map { index ->
            article("l$index", "Pune update $index", NewsCategory.DistrictNews, GeoScope.Local, "in")
        }
        val nationals = (1..8).map { index ->
            article("n$index", "India update $index", NewsCategory.GovernmentPolicies, GeoScope.National, "in")
        }
        val ranked = GeoTopicRanker.rankForYou(locals + nationals, prefs)
        val firstTwentyLocal = ranked.take(20).count {
            it.geoScope == GeoScope.Local || it.geoScope == GeoScope.Hyperlocal
        }
        assertTrue(
            firstTwentyLocal in 12..16,
            "near-you band should be ~70% of the first page when city is set, was $firstTwentyLocal",
        )
        assertTrue(ranked.take(20).any { it.geoScope == GeoScope.National })
    }

    @Test
    fun indiaWithCityBoostsNearYouShareOnFirstPage() {
        val prefs = UserNewsPreferences(
            region = NewsRegion.India,
            city = "Bengaluru",
            state = "Karnataka",
        )
        val locals = (1..15).map { index ->
            article("l$index", "Bengaluru update $index", NewsCategory.DistrictNews, GeoScope.Local, "in")
        }
        val nationals = (1..10).map { index ->
            article("n$index", "India update $index", NewsCategory.GovernmentPolicies, GeoScope.National, "in")
        }
        val worlds = (1..8).map { index ->
            article("w$index", "World update $index", NewsCategory.WorldNews, GeoScope.World, "global")
        }
        val ranked = GeoTopicRanker.rankForYou(locals + nationals + worlds, prefs)
        val nearCount = ranked.take(20).count {
            it.geoScope == GeoScope.Local || it.geoScope == GeoScope.Hyperlocal
        }
        val worldCount = ranked.take(20).count { it.geoScope == GeoScope.World }
        assertTrue(nearCount >= 13, "expected ~70% near-you with city set, was $nearCount")
        assertTrue(worldCount >= 2, "expected world news in the India mix, was $worldCount")
        assertTrue(ranked.take(20).any { it.geoScope == GeoScope.National })
    }

    @Test
    fun nvidiaTechDoesNotBuryPuneLocal() {
        val prefs = UserNewsPreferences(
            region = NewsRegion.India,
            city = "Pune",
            state = "Maharashtra",
            favoriteTopics = setOf("AI & Technology", "Technology"),
        )
        val locals = listOf(
            article("local-1", "Pune metro extension opens", NewsCategory.DistrictNews, GeoScope.Local, "in"),
            article("local-2", "Pune rain alert", NewsCategory.Weather, GeoScope.Hyperlocal, "in"),
            article("local-3", "Hadapsar flyover", NewsCategory.DistrictNews, GeoScope.Local, "in"),
        )
        val nvidia = (1..15).map { index ->
            article(
                id = "nv$index",
                headline = "NVIDIA GPU $index",
                category = NewsCategory.Technology,
                scope = GeoScope.World,
                country = "global",
                publisherId = "nvidia",
            )
        }
        val ranked = GeoTopicRanker.rankForYou(nvidia + locals, prefs)
        assertEquals(setOf("local-1", "local-2", "local-3"), ranked.take(3).map { it.id }.toSet())
        assertTrue(ranked.drop(3).any { it.publisher.id == "nvidia" })
        assertTrue(
            ranked.take(5).count { it.publisher.id == "nvidia" } <= 2,
            "NVIDIA should be capped at the start of For You",
        )
    }

    @Test
    fun usPackWithoutHyperlocalStillReturnsAFullFeed() {
        val prefs = UserNewsPreferences(region = NewsRegion.UnitedStates, city = "Austin")
        val national = article("us1", "Senate vote", NewsCategory.GovernmentPolicies, GeoScope.National, "us")
        val world = article("w1", "Global markets", NewsCategory.WorldNews, GeoScope.World, "global")
        val ranked = GeoTopicRanker.rankForYou(listOf(world, national), prefs)
        assertEquals(2, ranked.size)
    }

    private fun article(
        id: String,
        headline: String,
        category: NewsCategory,
        scope: GeoScope,
        country: String,
        publisherId: String = id,
    ): Article = Article(
        id = id,
        headline = headline,
        summary = headline,
        originalUrl = "https://example.com/$id",
        publisher = Publisher(id = publisherId, name = publisherId, homeUrl = "https://example.com"),
        publishedAtEpochMillis = 1_700_000_000_000,
        category = category,
        readingTimeMinutes = 1,
        imageUrl = "https://example.com/$id.jpg",
        geoScope = scope,
        countryCode = country,
    )
}

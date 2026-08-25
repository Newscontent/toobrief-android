package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrendingRankerTest {
    @AfterTest
    fun tearDown() {
        SessionDwellBoosts.clear()
    }

    @Test
    fun politicsAndLocalOutrankWorldFinance() {
        val now = 1_800_000_000_000L
        val prefs = UserNewsPreferences(region = NewsRegion.India, city = "Pune", state = "Maharashtra")
        val local = article(
            id = "local",
            headline = "Pune metro extension opens this week",
            category = NewsCategory.DistrictNews,
            scope = GeoScope.Local,
            publishedAt = now - 3_600_000,
            publisherId = "p1",
        )
        val politics = article(
            id = "pol",
            headline = "Cabinet clears new education scheme for states",
            category = NewsCategory.GovernmentPolicies,
            scope = GeoScope.National,
            publishedAt = now - 3_600_000,
            publisherId = "p2",
        )
        val cold = article(
            id = "cold",
            headline = "Quiet finance note from overseas markets",
            category = NewsCategory.Finance,
            scope = GeoScope.World,
            publishedAt = now - 48 * 3_600_000,
            publisherId = "p3",
        )
        val ranked = TrendingRanker.rank(
            articles = listOf(cold, local, politics),
            preferences = prefs,
            nowEpochMillis = now,
        )
        assertTrue(ranked.map { it.id }.containsAll(listOf("local", "pol", "cold")))
        assertEquals("local", ranked.first().id)
        assertTrue(ranked.indexOfFirst { it.id == "pol" } < ranked.indexOfFirst { it.id == "cold" })
    }

    @Test
    fun entertainmentStaysInTrendingMix() {
        val now = 1_800_000_000_000L
        val prefs = UserNewsPreferences(region = NewsRegion.India)
        val bollywood = article(
            id = "bwood",
            headline = "Big Bollywood release breaks weekend records",
            category = NewsCategory.Bollywood,
            scope = GeoScope.National,
            publishedAt = now - 2 * 3_600_000,
            publisherId = "film",
        )
        val hollywood = article(
            id = "hwood",
            headline = "Hollywood sequel tops global box office",
            category = NewsCategory.Entertainment,
            scope = GeoScope.World,
            publishedAt = now - 2 * 3_600_000,
            publisherId = "var",
        )
        val politics = article(
            id = "pol",
            headline = "Parliament debates new bill today",
            category = NewsCategory.GovernmentPolicies,
            scope = GeoScope.National,
            publishedAt = now - 2 * 3_600_000,
            publisherId = "toi",
        )
        val ranked = TrendingRanker.rank(
            articles = listOf(politics, bollywood, hollywood),
            preferences = prefs,
            nowEpochMillis = now,
        )
        assertTrue(ranked.any { it.id == "bwood" })
        assertTrue(ranked.any { it.id == "hwood" })
        assertTrue(ranked.any { it.id == "pol" })
    }

    @Test
    fun techIsExcludedFromTrendingHome() {
        val now = 1_800_000_000_000L
        val prefs = UserNewsPreferences(
            region = NewsRegion.India,
            favoriteTopics = setOf("AI & Technology", "Technology"),
        )
        val tech = article(
            id = "lwai",
            headline = "LWiAI Podcast Opus Gemini Hugging Face",
            category = NewsCategory.Technology,
            scope = GeoScope.World,
            publishedAt = now - 3_600_000,
            publisherId = "lwai",
        )
        val politics = article(
            id = "india",
            headline = "Cabinet clears new education scheme for states",
            category = NewsCategory.GovernmentPolicies,
            scope = GeoScope.National,
            publishedAt = now - 2 * 3_600_000,
            publisherId = "toi",
        )
        val ranked = TrendingRanker.rank(
            articles = listOf(tech, politics),
            preferences = prefs,
            nowEpochMillis = now,
        )
        assertEquals(listOf("india"), ranked.map { it.id })
        assertFalse(TrendingHomePolicy.belongsInTrendingHome(tech, prefs))
    }

    @Test
    fun mixLabelMigratesToTrendingInterestCard() {
        assertEquals(
            "Trending",
            com.prod.contentnews.core.model.InterestCard.fromLabel("Mix")?.label,
        )
        assertTrue(
            com.prod.contentnews.core.model.InterestCard.selectionSatisfiesMinimum(setOf("Mix")),
        )
    }

    @Test
    fun sessionDwellBoostRaisesCategoryHeat() {
        SessionDwellBoosts.recordDwell(NewsCategory.Bollywood, 8_000L)
        val boosts = SessionDwellBoosts.snapshot()
        assertTrue((boosts[NewsCategory.Bollywood.displayName] ?: 0f) > 0f)
    }

    private fun article(
        id: String,
        headline: String,
        category: NewsCategory,
        scope: GeoScope,
        publishedAt: Long,
        trending: Boolean = false,
        publisherId: String,
        tags: List<String> = emptyList(),
    ): Article = Article(
        id = id,
        headline = headline,
        summary = "Summary for $headline with enough words to look like a real brief for ranking tests.",
        originalUrl = "https://example.com/$id",
        publisher = Publisher(publisherId, publisherId, "https://example.com"),
        publishedAtEpochMillis = publishedAt,
        category = category,
        readingTimeMinutes = 1,
        imageUrl = "https://example.com/$id.jpg",
        tags = tags,
        geoScope = scope,
        isTrending = trending,
        countryCode = if (scope == GeoScope.World) "global" else "in",
    )
}

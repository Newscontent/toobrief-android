package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.NewsCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EnglishTechRssCatalogTest {
    @Test
    fun catalogHasFiftyDistinctEnglishTechFeeds() {
        val sources = EnglishTechRssCatalog.sources
        assertEquals(50, sources.size)
        assertEquals(50, sources.map { it.rssUrl }.distinct().size)
        assertTrue(sources.all { it.category == NewsCategory.Technology })
        assertTrue(sources.all { it.rssUrl.startsWith("https://") })
    }

    @Test
    fun rotatingLoadReturnsTenFeeds() {
        val first = EnglishTechRssCatalog.feedsForLoad(nowEpochMillis = 0L)
        val later = EnglishTechRssCatalog.feedsForLoad(nowEpochMillis = 900_000L)
        assertEquals(10, first.size)
        assertEquals(10, later.size)
        assertTrue(first.map { it.rssUrl }.toSet() != later.map { it.rssUrl }.toSet())
    }
}

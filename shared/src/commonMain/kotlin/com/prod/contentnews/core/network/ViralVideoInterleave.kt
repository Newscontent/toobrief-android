package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

internal val TECH_VIDEO_CATEGORIES: Set<NewsCategory> = setOf(
    NewsCategory.Technology,
    NewsCategory.Programming,
    NewsCategory.Cybersecurity,
    NewsCategory.Cloud,
    NewsCategory.DeveloperTools,
    NewsCategory.OpenSource,
    NewsCategory.ArtificialIntelligence,
    NewsCategory.MachineLearning,
)

fun interleaveViralAndTechVideos(articles: List<Article>): List<Article> {
    val pool = articles.filter { isNewsShortsEligible(it) }
    val tech = pool.filter { it.category in TECH_VIDEO_CATEGORIES }
    val news = pool.filter { it.category !in TECH_VIDEO_CATEGORIES }
    val out = ArrayList<Article>(pool.size)
    var newsIndex = 0
    var techIndex = 0
    while (newsIndex < news.size || techIndex < tech.size) {
        repeat(4) {
            if (newsIndex < news.size) {
                out.add(news[newsIndex])
                newsIndex++
            }
        }
        if (techIndex < tech.size) {
            out.add(tech[techIndex])
            techIndex++
        }
    }
    return out
}

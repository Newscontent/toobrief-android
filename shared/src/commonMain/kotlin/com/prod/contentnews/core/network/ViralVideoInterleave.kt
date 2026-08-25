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
    val tech = articles.filter { it.category in TECH_VIDEO_CATEGORIES }
    val viral = articles.filter { it.category !in TECH_VIDEO_CATEGORIES }
    val out = ArrayList<Article>(articles.size)
    var viralIndex = 0
    var techIndex = 0
    while (viralIndex < viral.size || techIndex < tech.size) {
        repeat(2) {
            if (viralIndex < viral.size) {
                out.add(viral[viralIndex])
                viralIndex++
            }
        }
        if (techIndex < tech.size) {
            out.add(tech[techIndex])
            techIndex++
        }
    }
    return out
}

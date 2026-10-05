package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.FeedHub
import com.prod.contentnews.core.model.NewsCategory

/** Daily knowledge briefs: topic membership plus a concrete learning signal for general news. */
object MindFuelPolicy {
    val categories = FeedHub.DailyRitual.categories
    private val knowledgeSignals = listOf(
        "research", "study", "scientist", "discovery", "technology", "artificial intelligence",
        "education", "university", "scholarship", "policy", "scheme", "parliament", "court",
        "constitution", "budget", "economy", "inflation", "gdp", "rbi", "treaty", "summit",
        "climate", "space", "mission", "health", "infrastructure", "regulation",
    )
    fun belongs(article: Article): Boolean {
        if (article.mediaType == "video" || article.category !in categories) return false
        if (article.category in ExamCurrentAffairsPolicy.primaryCategories) return true
        val text = "${article.headline} ${article.summary}".lowercase()
        return knowledgeSignals.any { it in text }
    }
}

package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory

/**
 * Exam & Current Affairs hub — distinct from Trending.
 *
 * Trending is broad non-tech news. Exam must stay on education + schemes/policy
 * and only admit general news when the headline is clearly exam/CA material.
 */
object ExamCurrentAffairsPolicy {
    val primaryCategories: Set<NewsCategory> = setOf(
        NewsCategory.Education,
        NewsCategory.GovernmentSchemes,
        NewsCategory.GovernmentPolicies,
    )

    /** Allowed as fill only when [looksLikeExamOrCurrentAffairs] is true. */
    val fillCategories: Set<NewsCategory> = setOf(
        NewsCategory.WorldNews,
        NewsCategory.DistrictNews,
        NewsCategory.Finance,
    )

    private val examSignals = listOf(
        "upsc", "ssc ", "ssc-", "neet", "jee ", "jee-", "cbse", "ncert",
        "board exam", "admit card", "current affairs", "civil services",
        "ias ", "ips ", "exam ", "syllabus", "scholarship", "ugc ",
        "polity", "constitution", "parliament", "lok sabha", "rajya sabha",
        "cabinet", "yojana", "scheme", "gdp", "rbi ", "monetary policy",
        "budget", "economic survey", "supreme court", "high court verdict",
        "election commission", "article 370", "gst council", "niti aayog",
        "unesco", "who ", "imf ", "world bank", "bilateral", "g20 ",
        "brics summit", "permanent seat", "security council",
    )

    fun isPrimaryCategory(category: NewsCategory): Boolean = category in primaryCategories

    fun looksLikeExamOrCurrentAffairs(article: Article): Boolean {
        if (isPrimaryCategory(article.category)) return true
        val haystack = "${article.headline} ${article.summary} ${article.whyItMatters.orEmpty()}"
            .lowercase()
        return examSignals.any { signal -> haystack.contains(signal) }
    }

    fun belongsInExamHub(article: Article): Boolean {
        if (article.mediaType == "video") return false
        if (isPrimaryCategory(article.category)) return true
        if (article.category in fillCategories) {
            return looksLikeExamOrCurrentAffairs(article)
        }
        return false
    }

    fun filterForExamHub(articles: List<Article>): List<Article> =
        articles.filter(::belongsInExamHub)
            .sortedByDescending { article ->
                when {
                    article.category == NewsCategory.Education -> 3
                    article.category == NewsCategory.GovernmentSchemes -> 2
                    article.category == NewsCategory.GovernmentPolicies -> 1
                    else -> 0
                }
            }
}

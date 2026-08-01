package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.sanitizeNewsText
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TrustSignal
import kotlinx.datetime.Clock

fun BackendArticleDto.asExternalModel(): Article {
    val nowMillis = Clock.System.now().toEpochMilliseconds()
    val safePublishedAt = publishedAtEpochMillis.coerceIn(0L, nowMillis)
    return Article(
        id = id,
        headline = headline.sanitizeNewsText(),
        summary = summary.sanitizeNewsText(),
        originalUrl = originalUrl,
        publisher = Publisher(
            id = publisherId,
            name = publisherName,
            homeUrl = publisherHomeUrl,
        ),
        publishedAtEpochMillis = safePublishedAt,
        category = category.toNewsCategoryOrFallback(),
        readingTimeMinutes = readingTimeMinutes,
        imageUrl = imageUrl,
        thumbnailUrl = thumbnailUrl ?: imageUrl,
        trustSignals = listOf(
            TrustSignal(
                label = "Source",
                detail = publisherName,
            ),
            TrustSignal(
                label = "Rights",
                detail = license.name,
            ),
            TrustSignal(
                label = "Locale",
                detail = "$language / $region",
            ),
        ),
        tags = tags,
        whyItMatters = whyItMatters?.sanitizeNewsText(),
        takeaways = takeaways.map { it.sanitizeNewsText() }.filter { it.isNotBlank() }.take(5),
        quizPrompt = quizPrompt?.sanitizeNewsText(),
        quizOptions = quizOptions.map { it.sanitizeNewsText() }.filter { it.isNotBlank() }.take(4),
        quizAnswerIndex = quizAnswerIndex,
        mediaType = mediaType,
        videoUrl = videoUrl,
        hostedVideoUrl = hostedVideoUrl,
        videoMimeType = videoMimeType,
        videoDurationMs = videoDurationMs?.toLong(),
        posterUrl = posterUrl ?: imageUrl,
        summaryOrigin = summaryOrigin?.trim()?.takeIf { it.isNotEmpty() },
        lede = lede?.sanitizeNewsText()?.takeIf { it.isNotEmpty() },
        recommendationReason = recommendationReason?.trim()?.takeIf { it.isNotEmpty() },
        recommendationLabel = recommendationLabel?.sanitizeNewsText()?.takeIf { it.isNotEmpty() },
    )
}

private fun String.toNewsCategoryOrFallback(): NewsCategory =
    runCatching { NewsCategory.valueOf(this) }.getOrElse {
        when (trim().lowercase()) {
            "ai", "artificial intelligence" -> NewsCategory.ArtificialIntelligence
            "ml", "machine learning" -> NewsCategory.MachineLearning
            "tech" -> NewsCategory.Technology
            "movies", "hollywood" -> NewsCategory.Entertainment
            "bollywood" -> NewsCategory.Bollywood
            "sports", "cricket" -> NewsCategory.Sports
            "schemes", "government" -> NewsCategory.GovernmentSchemes
            "jobs" -> NewsCategory.LocalJobs
            "local jobs" -> NewsCategory.LocalJobs
            else -> NewsCategory.Technology
        }
    }

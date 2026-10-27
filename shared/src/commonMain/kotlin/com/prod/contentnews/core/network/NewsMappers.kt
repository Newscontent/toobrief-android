package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.util.sanitizeNewsText
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TrustSignal
import kotlin.time.Clock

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
                detail = license.toClientRightsDetail(),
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
        contentLanguage = language.trim().ifBlank { "en" },
        geoScope = geoScope.toGeoScopeOrNull() ?: region.toGeoScopeFromRegion(),
        countryCode = countryCode?.trim()?.takeIf { it.isNotEmpty() } ?: region.trim().ifBlank { "global" },
        geoState = geoState?.trim()?.takeIf { it.isNotEmpty() },
        geoCity = geoCity?.trim()?.takeIf { it.isNotEmpty() },
        isTrending = isTrending,
        clusterId = clusterId?.trim()?.takeIf { it.isNotEmpty() },
        clusterSourceCount = clusterSourceCount.coerceAtLeast(1),
        isViralStack = isViralStack,
        stackTitle = stackTitle?.trim()?.takeIf { it.isNotEmpty() },
        stackThumbUrls = stackThumbUrls.filter { it.isNotBlank() }.take(3),
    )
}

internal fun ContentLicense.toClientRightsDetail(): String =
    when (this) {
        ContentLicense.LicensedSummary, ContentLicense.RssTeaser -> "RssTeaser"
        ContentLicense.MetadataOnly, ContentLicense.YouTubeEmbed -> "MetadataOnly"
        ContentLicense.PublicDomain -> "PublicDomain"
        ContentLicense.PublisherApi -> "PublisherApi"
    }

private fun String?.toGeoScopeOrNull(): GeoScope? {
    val raw = this?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return runCatching { GeoScope.valueOf(raw.replaceFirstChar { it.uppercase() }) }.getOrNull()
        ?: when (raw.lowercase()) {
            "hyperlocal" -> GeoScope.Hyperlocal
            "local" -> GeoScope.Local
            "national" -> GeoScope.National
            "world", "global", "international" -> GeoScope.World
            else -> null
        }
}

private fun String.toGeoScopeFromRegion(): GeoScope =
    if (trim().equals("global", ignoreCase = true)) GeoScope.World else GeoScope.National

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
            "gadgets", "gadgets & devices" -> NewsCategory.Gadgets
            "automotive", "automotive tech" -> NewsCategory.Automotive
            "climate", "climate & green tech" -> NewsCategory.Climate
            "telecom" -> NewsCategory.Telecom
            "fintech" -> NewsCategory.FinTech
            "healthtech", "healthtech & biotech" -> NewsCategory.HealthTech
            "industry", "industry & enterprise" -> NewsCategory.Industry
            "internet", "internet & social media" -> NewsCategory.Internet
            "ai policy", "ai & technology policy" -> NewsCategory.AiPolicy
            "india tech" -> NewsCategory.IndiaTech
            "education technology", "edtech" -> NewsCategory.Education
            else -> NewsCategory.Technology
        }
    }

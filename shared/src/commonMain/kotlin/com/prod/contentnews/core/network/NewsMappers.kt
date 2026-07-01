package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TrustSignal
import kotlinx.datetime.Clock

fun BackendArticleDto.asExternalModel(): Article {
    val nowMillis = Clock.System.now().toEpochMilliseconds()
    val safePublishedAt = publishedAtEpochMillis.coerceIn(0L, nowMillis)
    return Article(
        id = id,
        headline = headline,
        summary = summary,
        originalUrl = originalUrl,
        publisher = Publisher(
            id = publisherId,
            name = publisherName,
            homeUrl = publisherHomeUrl,
        ),
        publishedAtEpochMillis = safePublishedAt,
        category = category,
        readingTimeMinutes = readingTimeMinutes,
        imageUrl = imageUrl,
        trustSignals = listOf(
            TrustSignal(
                label = "Source",
                detail = publisherName,
            ),
            TrustSignal(
                label = "Rights",
                detail = license.name,
            ),
        ),
    )
}

package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TrustSignal

fun BackendArticleDto.asExternalModel(): Article =
    Article(
        id = id,
        headline = headline,
        summary = summary,
        originalUrl = originalUrl,
        publisher = Publisher(
            id = publisherId,
            name = publisherName,
            homeUrl = publisherHomeUrl,
        ),
        publishedAtEpochMillis = publishedAtEpochMillis,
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

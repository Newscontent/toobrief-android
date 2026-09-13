package com.prod.contentnews.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.util.sanitizeNewsText
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TrustSignal

@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey val id: String,
    val headline: String,
    val summary: String,
    val originalUrl: String,
    val publisherId: String,
    val publisherName: String,
    val publisherHomeUrl: String,
    val publishedAtEpochMillis: Long,
    val category: NewsCategory,
    val readingTimeMinutes: Int,
    val imageUrl: String?,
    val thumbnailUrl: String? = null,
    val isSaved: Boolean,
    val isRead: Boolean,
    val trustSignals: String,
    val feedRank: Int = 0,
    val tags: String = "",
    val whyItMatters: String? = null,
    val takeaways: String = "",
    val quizPrompt: String? = null,
    val quizOptions: String = "",
    val quizAnswerIndex: Int? = null,
    val mediaType: String = "image",
    val videoUrl: String? = null,
    val hostedVideoUrl: String? = null,
    val videoMimeType: String? = null,
    val videoDurationMs: Long? = null,
    val posterUrl: String? = null,
    val summaryOrigin: String? = null,
    val lede: String? = null,
    val contentLanguage: String = "en",
    val geoScope: String = GeoScope.National.name,
    val countryCode: String = "global",
    val geoState: String? = null,
    val geoCity: String? = null,
    val isTrending: Boolean = false,
    val clusterId: String? = null,
    val clusterSourceCount: Int = 1,
)

fun ArticleEntity.asExternalModel(): Article =
    Article(
        id = id,
        headline = headline.sanitizeNewsText(),
        summary = summary.sanitizeNewsText(),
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
        thumbnailUrl = thumbnailUrl ?: imageUrl,
        isSaved = isSaved,
        isRead = isRead,
        trustSignals = trustSignals.toTrustSignals(),
        tags = tags.toStringList(),
        whyItMatters = whyItMatters?.sanitizeNewsText(),
        takeaways = takeaways.toStringList(),
        quizPrompt = quizPrompt?.sanitizeNewsText(),
        quizOptions = quizOptions.toStringList(),
        quizAnswerIndex = quizAnswerIndex,
        mediaType = mediaType,
        videoUrl = videoUrl,
        hostedVideoUrl = hostedVideoUrl,
        videoMimeType = videoMimeType,
        videoDurationMs = videoDurationMs,
        posterUrl = posterUrl ?: imageUrl,
        summaryOrigin = summaryOrigin,
        lede = lede?.sanitizeNewsText(),
        contentLanguage = contentLanguage,
        geoScope = runCatching { GeoScope.valueOf(geoScope) }.getOrDefault(GeoScope.National),
        countryCode = countryCode,
        geoState = geoState,
        geoCity = geoCity,
        isTrending = isTrending,
        clusterId = clusterId,
        clusterSourceCount = clusterSourceCount.coerceAtLeast(1),
    )

fun Article.asEntity(existing: ArticleEntity? = null, feedRank: Int = existing?.feedRank ?: 0): ArticleEntity =
    ArticleEntity(
        id = id,
        headline = headline,
        summary = summary,
        originalUrl = originalUrl,
        publisherId = publisher.id,
        publisherName = publisher.name,
        publisherHomeUrl = publisher.homeUrl,
        publishedAtEpochMillis = publishedAtEpochMillis,
        category = category,
        readingTimeMinutes = readingTimeMinutes,
        imageUrl = imageUrl,
        thumbnailUrl = thumbnailUrl ?: imageUrl,
        isSaved = existing?.isSaved ?: isSaved,
        isRead = existing?.isRead ?: isRead,
        trustSignals = trustSignals.toStorageString(),
        feedRank = feedRank,
        tags = tags.toStorageList(),
        whyItMatters = whyItMatters,
        takeaways = takeaways.toStorageList(),
        quizPrompt = quizPrompt,
        quizOptions = quizOptions.toStorageList(),
        quizAnswerIndex = quizAnswerIndex,
        mediaType = mediaType,
        videoUrl = videoUrl,
        hostedVideoUrl = hostedVideoUrl,
        videoMimeType = videoMimeType,
        videoDurationMs = videoDurationMs,
        posterUrl = posterUrl ?: imageUrl,
        summaryOrigin = summaryOrigin,
        lede = lede,
        contentLanguage = contentLanguage,
        geoScope = geoScope.name,
        countryCode = countryCode,
        geoState = geoState,
        geoCity = geoCity,
        isTrending = isTrending,
        clusterId = clusterId ?: existing?.clusterId,
        clusterSourceCount = maxOf(clusterSourceCount, existing?.clusterSourceCount ?: 1),
    )

private fun List<TrustSignal>.toStorageString(): String =
    joinToString(separator = "\n") { signal ->
        "${signal.label.trim()}|${signal.detail.trim()}"
    }

private fun String.toTrustSignals(): List<TrustSignal> =
    lineSequence()
        .filter { it.isNotBlank() }
        .map { stored ->
            val parts = stored.split("|", limit = 2)
            TrustSignal(
                label = parts.getOrElse(0) { "" },
                detail = parts.getOrElse(1) { "" },
            )
        }
        .toList()

private fun List<String>.toStorageList(): String =
    joinToString(separator = "\n") { it.trim() }.trim()

private fun String.toStringList(): List<String> =
    lineSequence()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .toList()

package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.SharePostcard
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.serialization.Serializable

data class FeedPageResult(
    val articles: List<Article>,
    val nextCursor: String?,
    val withdrawnArticleIds: List<String> = emptyList(),
)

interface NewsRemoteDataSource {
    suspend fun latestArticles(
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
    ): List<Article> = fetchFeedPage(null, preferences, deviceId).articles

    suspend fun fetchFeedPage(
        cursor: String?,
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
        pageSize: Int = FEED_PAGE_SIZE,
        categories: String = "",
        contentType: String = "all",
        skipRssOverlay: Boolean = false,
    ): FeedPageResult

    suspend fun syncUserState(
        deviceId: String,
        preferences: UserNewsPreferences,
        firebaseIdToken: String? = null,
    ): UserSyncResponseDto? = null

    /** Wipe server-side account data (Play/App Store deletion). */
    suspend fun deleteAccount(
        deviceId: String,
        firebaseIdToken: String? = null,
    ): Boolean = false

    suspend fun searchArticles(
        query: String,
        preferences: UserNewsPreferences = UserNewsPreferences(),
        deviceId: String = "anonymous",
    ): List<Article>

    suspend fun fetchArticle(articleId: String): Article? = null

    /** Related briefs for the Related Stories postcard deck. */
    suspend fun fetchRelatedArticles(
        articleId: String,
        limit: Int = 8,
        languageTag: String? = null,
    ): List<Article> = emptyList()

    /** Same-cluster briefs from other publishers (viral stack deck). */
    suspend fun fetchStoryStack(
        articleId: String,
        limit: Int = 8,
    ): List<Article> = emptyList()

    suspend fun fetchActivePostcards(): List<SharePostcard> = emptyList()

    /**
     * Submits in-app feedback to the backend admin inbox.
     * Returns the server feedback id when accepted.
     */
    suspend fun submitFeedback(
        deviceId: String,
        type: String,
        body: String,
        attachmentUri: String? = null,
        platform: String = "android",
        appVersion: String = "",
        articleId: String = "",
    ): String? = null
}

const val FEED_PAGE_SIZE = 20

@Serializable
data class BackendArticleDto(
    val id: String,
    val headline: String,
    val summary: String,
    val originalUrl: String,
    val publisherId: String,
    val publisherName: String,
    val publisherHomeUrl: String,
    val publishedAtEpochMillis: Long,
    val category: String,
    val readingTimeMinutes: Int,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val license: ContentLicense = ContentLicense.RssTeaser,
    val language: String = "en",
    val region: String = "global",
    val tags: List<String> = emptyList(),
    val whyItMatters: String? = null,
    val takeaways: List<String> = emptyList(),
    val quizPrompt: String? = null,
    val quizOptions: List<String> = emptyList(),
    val quizAnswerIndex: Int? = null,
    val mediaType: String = "image",
    val videoUrl: String? = null,
    val hostedVideoUrl: String? = null,
    val videoMimeType: String? = null,
    val videoDurationMs: Int? = null,
    val posterUrl: String? = null,
    val summaryOrigin: String? = null,
    val lede: String? = null,
    val recommendationReason: String? = null,
    val recommendationLabel: String? = null,
    val geoScope: String? = null,
    val countryCode: String? = null,
    val geoState: String? = null,
    val geoCity: String? = null,
    val isTrending: Boolean = false,
    val clusterId: String? = null,
    val clusterSourceCount: Int = 1,
    val isViralStack: Boolean = false,
    val stackTitle: String? = null,
    val stackThumbUrls: List<String> = emptyList(),
)

@Serializable
data class StoryStackResponseDto(
    val stackTitle: String = "",
    val sourceCount: Int = 1,
    val articles: List<BackendArticleDto> = emptyList(),
    val generatedAtEpochMillis: Long = 0L,
)

@Serializable
data class FeedResponseDto(
    val articles: List<BackendArticleDto>,
    val nextCursor: String? = null,
    val generatedAtEpochMillis: Long,
    val withdrawnArticleIds: List<String> = emptyList(),
)

@Serializable
data class UserSyncRequestDto(
    val deviceId: String,
    val favoriteTopics: List<String> = emptyList(),
    val hiddenCategories: List<String> = emptyList(),
    val blockedPublisherIds: List<String> = emptyList(),
    val blockedKeywords: List<String> = emptyList(),
    val favoritePublisherIds: List<String> = emptyList(),
    val ratePromptCompleted: Boolean = false,
    val ratePromptSnoozeUntilEpochMs: Long = 0L,
    val ratePromptSnoozeCount: Int = 0,
    val language: String = "en",
    val region: String = "global",
    val city: String? = null,
    val state: String? = null,
    val firebaseIdToken: String? = null,
)

@Serializable
data class UserSyncResponseDto(
    val accepted: Boolean = false,
    val serverTimeEpochMillis: Long = 0L,
    val favoriteTopics: List<String> = emptyList(),
    val hiddenCategories: List<String> = emptyList(),
    val blockedPublisherIds: List<String> = emptyList(),
    val blockedKeywords: List<String> = emptyList(),
    val favoritePublisherIds: List<String> = emptyList(),
    val ratePromptCompleted: Boolean = false,
    val ratePromptSnoozeUntilEpochMs: Long = 0L,
    val ratePromptSnoozeCount: Int = 0,
    val language: String = "en",
    val region: String = "global",
    val city: String? = null,
)

@Serializable
data class SharePostcardDto(
    val id: String,
    val title: String,
    val imageUrl: String,
    val shareText: String = "",
    val ctaLabel: String = "Share App",
    val insertEveryN: Int = 35,
    val shareUrl: String = "",
    val postcardType: String = "share",
    val slides: List<UnfoldSlideDto> = emptyList(),
)

@Serializable
data class UnfoldSlideDto(
    val headline: String = "",
    val body: String = "",
    val imageUrl: String = "",
    val label: String = "SIGNAL",
)

@Serializable
data class ActivePostcardsResponseDto(
    val postcards: List<SharePostcardDto> = emptyList(),
)

fun SharePostcardDto.asExternalModel(apiBaseUrl: String = ""): SharePostcard {
    val base = apiBaseUrl.trimEnd('/')
    fun resolveUrl(url: String): String = when {
        url.startsWith("http://") || url.startsWith("https://") -> url
        url.startsWith("/") && base.isNotBlank() -> "$base$url"
        else -> url
    }
    val resolvedImage = resolveUrl(imageUrl)
    val resolvedShare = shareUrl.ifBlank {
        "https://toobrief.com/?utm_source=toobrief_app&utm_medium=postcard" +
            "&utm_campaign=share_app&utm_content=$id"
    }
    val kind = postcardType.ifBlank { "share" }
    val mappedSlides = slides.mapNotNull { slide ->
        val headline = slide.headline.trim()
        val body = slide.body.trim()
        if (headline.isEmpty() && body.isEmpty()) null
        else com.prod.contentnews.core.model.UnfoldSlide(
            headline = headline,
            body = body,
            imageUrl = resolveUrl(slide.imageUrl),
            label = slide.label.ifBlank { "SIGNAL" },
        )
    }
    return SharePostcard(
        id = id,
        title = title,
        imageUrl = resolvedImage,
        shareText = shareText.ifBlank {
            "TooBrief · Lumen — news made clear in under a minute.\n\n" +
                "Open TooBrief for today's briefs."
        },
        ctaLabel = ctaLabel.ifBlank { "Share on WhatsApp" },
        insertEveryN = insertEveryN.coerceIn(1, 60),
        shareUrl = resolvedShare,
        postcardType = kind,
        slides = mappedSlides,
    )
}

@Serializable
data class FeedbackSubmitRequestDto(
    val deviceId: String = "anonymous",
    val type: String,
    val body: String,
    val articleId: String = "",
    val attachmentUri: String? = null,
    val platform: String = "android",
    val appVersion: String = "",
)

@Serializable
data class FeedbackSubmitResponseDto(
    val accepted: Boolean = false,
    val id: String = "",
    val serverTimeEpochMillis: Long = 0L,
)

@Serializable
enum class ContentLicense {
    MetadataOnly,
    RssTeaser,
    /** Kept for API backward compatibility. Client must not display this as a licence. */
    LicensedSummary,
    PublicDomain,
    PublisherApi,
    YouTubeEmbed,
}

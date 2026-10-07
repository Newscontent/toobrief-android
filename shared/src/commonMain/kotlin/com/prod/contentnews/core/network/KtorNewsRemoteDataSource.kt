package com.prod.contentnews.core.network

import com.prod.contentnews.core.feed.TrendingRanker
import com.prod.contentnews.core.feed.TrendingHomePolicy
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.util.matchesPreferredLanguage
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess

class KtorNewsRemoteDataSource(
    private val baseUrl: String,
    private val apiKey: String = "",
    private val allowFakeFallback: Boolean = false,
    private val httpClient: io.ktor.client.HttpClient = createNewsHttpClient(apiKey),
    private val fallback: NewsRemoteDataSource = FakeNewsRemoteDataSource(),
) : NewsRemoteDataSource {
    override suspend fun fetchFeedPage(
        cursor: String?,
        preferences: UserNewsPreferences,
        deviceId: String,
        pageSize: Int,
        categories: String,
        contentType: String,
        skipRssOverlay: Boolean,
    ): FeedPageResult {
        // Client never pulls RSS. TooBrief feed = backend /v1/feed only
        // (server ingest may still use RSS/APIs — phones never see that).
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) {
            val articles = if (allowFakeFallback) {
                fallback.latestArticles(preferences, deviceId)
            } else {
                emptyList()
            }
            return polishApiFeedPage(
                FeedPageResult(articles = articles, nextCursor = null),
                preferences,
                categories,
                contentType,
            )
        }
        val apiPage = runCatching {
            val response = httpClient.get("$normalizedBase/v1/feed") {
                applyFeedParams(preferences, deviceId, pageSize, cursor, categories, contentType)
                // Soft hub switches pass skipRssOverlay=true — allow HTTP caching and skip
                // cache-busting so repeat taps are faster. Hard refresh keeps no-store.
                if (!skipRssOverlay) {
                    header(HttpHeaders.CacheControl, "no-cache, no-store")
                    header("Pragma", "no-cache")
                    parameter("_ts", kotlin.time.Clock.System.now().toEpochMilliseconds().toString())
                }
            }
            when (response.status.value) {
                401 -> error("News server rejected this app (401).")
            }
            if (!response.status.isSuccess()) {
                error("Feed request failed: ${response.status}")
            }
            val body = response.body<FeedResponseDto>()
            FeedPageResult(
                articles = body.articles.map { dto -> dto.asExternalModel() },
                nextCursor = body.nextCursor,
                withdrawnArticleIds = body.withdrawnArticleIds,
            )
        }.getOrElse { error ->
            if (allowFakeFallback) {
                FeedPageResult(
                    articles = fallback.latestArticles(preferences, deviceId),
                    nextCursor = null,
                )
            } else {
                throw IllegalStateException("Feed request failed.", error)
            }
        }
        return polishApiFeedPage(apiPage, preferences, categories, contentType)
    }

    override suspend fun syncUserState(
        deviceId: String,
        preferences: UserNewsPreferences,
        firebaseIdToken: String?,
    ): UserSyncResponseDto? {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank() || deviceId.isBlank()) return null
        return runCatching {
            val response = httpClient.post("$normalizedBase/v1/sync") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(
                    UserSyncRequestDto(
                        deviceId = deviceId,
                        favoriteTopics = preferences.favoriteTopics.toList(),
                        hiddenCategories = preferences.hiddenCategories.map { it.name },
                        blockedPublisherIds = preferences.blockedPublisherIds.toList(),
                        blockedKeywords = preferences.blockedKeywords.toList(),
                        favoritePublisherIds = preferences.favoritePublisherIds.toList(),
                        ratePromptCompleted = preferences.ratePromptCompleted,
                        ratePromptSnoozeUntilEpochMs = preferences.ratePromptSnoozeUntilEpochMs,
                        ratePromptSnoozeCount = preferences.ratePromptSnoozeCount,
                        language = preferences.language.languageTag,
                        region = preferences.region.code,
                        city = preferences.city,
                        state = preferences.state,
                        firebaseIdToken = firebaseIdToken?.takeIf { it.isNotBlank() },
                    ),
                )
            }
            if (!response.status.isSuccess()) return@runCatching null
            response.body<UserSyncResponseDto>()
        }.getOrNull()
    }

    override suspend fun deleteAccount(
        deviceId: String,
        firebaseIdToken: String?,
    ): Boolean {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank() || (deviceId.isBlank() && firebaseIdToken.isNullOrBlank())) return false
        return runCatching {
            val response = httpClient.post("$normalizedBase/v1/account/delete") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                contentType(ContentType.Application.Json)
                setBody(
                    mapOf(
                        "deviceId" to deviceId,
                        "firebaseIdToken" to (firebaseIdToken ?: ""),
                    ),
                )
            }
            response.status.isSuccess()
        }.getOrDefault(false)
    }

    override suspend fun searchArticles(
        query: String,
        preferences: UserNewsPreferences,
        deviceId: String,
    ): List<Article> {
        val normalizedBase = baseUrl.trimEnd('/')
        val needle = query.trim()
        if (normalizedBase.isBlank() || needle.isBlank()) {
            return emptyList()
        }
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/search") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                parameter("q", needle)
                parameter("pageSize", 50)
                if (preferences.hiddenCategories.isNotEmpty()) {
                    parameter(
                        "hiddenCategories",
                        preferences.hiddenCategories.joinToString(",") { category -> category.name },
                    )
                }
                if (preferences.blockedPublisherIds.isNotEmpty()) {
                    parameter(
                        "blockedPublisherIds",
                        preferences.blockedPublisherIds.joinToString(","),
                    )
                }
                parameter("language", preferences.language.languageTag)
                parameter("region", preferences.region.code)
                preferences.city?.trim()?.takeIf { it.isNotEmpty() }?.let { city ->
                    parameter("city", city)
                }
                preferences.state?.trim()?.takeIf { it.isNotEmpty() }?.let { state ->
                    parameter("state", state)
                }
                header(HttpHeaders.AcceptLanguage, preferences.language.acceptLanguageHeader())
            }
            when (response.status.value) {
                401 -> error("News server rejected this app (401).")
            }
            if (!response.status.isSuccess()) {
                error("Search request failed: ${response.status}")
            }
            val remote = response.body<FeedResponseDto>().articles
                .map { dto -> dto.asExternalModel() }
            remote.filter { article ->
                article.matchesPreferredLanguage(preferences.language)
            }
        }.getOrElse { error ->
            if (allowFakeFallback) {
                fallback.searchArticles(needle, preferences, deviceId)
            } else {
                throw error
            }
        }
    }

    override suspend fun fetchArticle(articleId: String): Article? {
        val normalizedBase = baseUrl.trimEnd('/')
        val id = articleId.trim()
        if (normalizedBase.isBlank() || id.isBlank()) return null
        return runCatching {
            val response = httpClient.get("$normalizedBase/api/v1/articles/$id") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
            }
            if (response.status.value == 404) return null
            if (!response.status.isSuccess()) {
                error("Article request failed: ${response.status}")
            }
            response.body<BackendArticleDto>().asExternalModel()
        }.getOrElse { error ->
            if (allowFakeFallback) {
                fallback.fetchArticle(id)
            } else {
                null
            }
        }
    }

    override suspend fun fetchRelatedArticles(
        articleId: String,
        limit: Int,
        languageTag: String?,
    ): List<Article> {
        val normalizedBase = baseUrl.trimEnd('/')
        val id = articleId.trim()
        if (normalizedBase.isBlank() || id.isBlank()) return emptyList()
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/articles/$id/related") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                parameter("limit", limit.coerceIn(1, 20))
                languageTag?.trim()?.takeIf { it.isNotEmpty() }?.let { tag ->
                    parameter("language", tag)
                }
            }
            if (!response.status.isSuccess()) {
                return emptyList()
            }
            val articles = response.body<FeedResponseDto>().articles.map { it.asExternalModel() }
            val tag = languageTag?.trim().orEmpty()
            if (tag.isEmpty()) {
                articles
            } else {
                val lang = com.prod.contentnews.core.model.AppLanguage.entries
                    .firstOrNull { it.languageTag.equals(tag, ignoreCase = true) }
                    ?: com.prod.contentnews.core.model.AppLanguage.entries
                        .firstOrNull { tag.startsWith(it.languageTag, ignoreCase = true) }
                if (lang == null) {
                    articles
                } else {
                    articles.filter { article -> article.matchesPreferredLanguage(lang) }
                }
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun fetchStoryStack(
        articleId: String,
        limit: Int,
    ): List<Article> {
        val normalizedBase = baseUrl.trimEnd('/')
        val id = articleId.trim()
        if (normalizedBase.isBlank() || id.isBlank()) return emptyList()
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/articles/$id/stack") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                parameter("limit", limit.coerceIn(1, 20))
            }
            if (!response.status.isSuccess()) {
                return emptyList()
            }
            response.body<StoryStackResponseDto>().articles.map { it.asExternalModel() }
                .distinctBy { article -> article.publisher.id }
        }.getOrDefault(emptyList())
    }

    override suspend fun fetchActivePostcards(): List<com.prod.contentnews.core.model.SharePostcard> {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) return emptyList()
        return runCatching {
            val response = httpClient.get("$normalizedBase/v1/postcards/active") {
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
            }
            if (!response.status.isSuccess()) {
                return emptyList()
            }
            response.body<ActivePostcardsResponseDto>().postcards
                .map { it.asExternalModel(normalizedBase) }
        }.getOrDefault(emptyList())
    }

    override suspend fun submitFeedback(
        deviceId: String,
        type: String,
        body: String,
        attachmentUri: String?,
        platform: String,
        appVersion: String,
        articleId: String,
    ): String? {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) return null
        return runCatching {
            val response = httpClient.post("$normalizedBase/api/v1/feedback") {
                contentType(ContentType.Application.Json)
                if (apiKey.isNotBlank()) {
                    header("X-API-Key", apiKey)
                }
                setBody(
                    FeedbackSubmitRequestDto(
                        deviceId = deviceId,
                        type = type,
                        body = body,
                        articleId = articleId,
                        attachmentUri = attachmentUri,
                        platform = platform,
                        appVersion = appVersion,
                    ),
                )
            }
            if (!response.status.isSuccess()) return null
            val payload = response.body<FeedbackSubmitResponseDto>()
            payload.id.takeIf { payload.accepted && it.isNotBlank() }
        }.getOrNull()
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyFeedParams(
        preferences: UserNewsPreferences,
        deviceId: String,
        pageSize: Int,
        cursor: String?,
        categories: String = "",
        contentType: String = "all",
    ) {
        if (apiKey.isNotBlank()) {
            header("X-API-Key", apiKey)
        }
        parameter("pageSize", pageSize)
        if (!cursor.isNullOrBlank()) {
            parameter("cursor", cursor)
        }
        if (preferences.hiddenCategories.isNotEmpty()) {
            parameter(
                "hiddenCategories",
                preferences.hiddenCategories.joinToString(",") { category -> category.name },
            )
        }
        if (preferences.blockedPublisherIds.isNotEmpty()) {
            parameter(
                "blockedPublisherIds",
                preferences.blockedPublisherIds.joinToString(","),
            )
        }
        if (preferences.blockedKeywords.isNotEmpty()) {
            parameter(
                "blockedKeywords",
                preferences.blockedKeywords.joinToString(","),
            )
        }
        parameter("language", preferences.language.languageTag)
        val categorySet = categories.split(",").filter { it.isNotBlank() }.toSet()
        val regionalCategories = setOf("DistrictNews", "Jobs", "Hiring", "RemoteWork", "Layoffs", "LocalJobs")
        val region = if (contentType == "video" || (categorySet.isNotEmpty() && !regionalCategories.containsAll(categorySet))) {
            "global"
        } else preferences.region.code
        parameter("region", region)
        preferences.city?.trim()?.takeIf { it.isNotEmpty() }?.let { city ->
            parameter("city", city)
        }
        preferences.state?.trim()?.takeIf { it.isNotEmpty() }?.let { state ->
            parameter("state", state)
        }
        header(HttpHeaders.AcceptLanguage, preferences.language.acceptLanguageHeader())
        if (deviceId.isNotBlank()) {
            parameter("deviceId", deviceId)
        }
        if (contentType == "video") {
            parameter("rankingVariant", "viral")
        } else if (categories.isNotBlank()) {
            parameter("category", categories)
            if (categorySet == com.prod.contentnews.core.feed.MindFuelPolicy.categories.map { it.name }.toSet()) {
                parameter("rankingVariant", "mind_fuel")
            }
        } else {
            parameter("rankingVariant", "trending")
        }
        if (contentType.isNotBlank() && contentType != "all") {
            parameter("contentType", contentType)
        }
    }

    /**
     * Light client polish only — no RSS. Ranking/filters for Trending + Videos.
     */
    private fun polishApiFeedPage(
        apiPage: FeedPageResult,
        preferences: UserNewsPreferences,
        categories: String,
        contentType: String,
    ): FeedPageResult {
        val languageMatched = apiPage.articles.filter { article ->
            article.matchesPreferredLanguage(preferences.language)
        }
        // Strict language: never mix other languages into the preferred feed.
        val matching = languageMatched
        if (contentType == "video") {
            // Trust server eligibility for API video pages — re-filtering with
            // isNewsShortsEligible empties pages and forces extra round-trips.
            // Keep ordering polish only; RSS overlay still uses isNewsShortsEligible.
            val videos = matching.filter { article ->
                article.mediaType == "video" && (!article.videoUrl.isNullOrBlank() || !article.hostedVideoUrl.isNullOrBlank())
            }
            val ordered = interleaveViralAndTechVideos(videos).ifEmpty { videos }
            return FeedPageResult(
                articles = ordered,
                nextCursor = if (ordered.isEmpty()) null else apiPage.nextCursor,
                withdrawnArticleIds = apiPage.withdrawnArticleIds,
            )
        }
        if (categories.isNotBlank()) {
            return FeedPageResult(
                articles = matching,
                nextCursor = apiPage.nextCursor,
                withdrawnArticleIds = apiPage.withdrawnArticleIds,
            )
        }
        val filtered = TrendingHomePolicy.filterForTrendingHome(matching, preferences)
        val preferred = filtered.filter { TrendingHomePolicy.isPreferredTrendingBand(it) }
        val ranked = TrendingRanker.rank(
            preferred.ifEmpty { filtered }.ifEmpty { matching },
            preferences,
        )
        return FeedPageResult(
            articles = ranked,
            nextCursor = apiPage.nextCursor,
            withdrawnArticleIds = apiPage.withdrawnArticleIds,
        )
    }
}

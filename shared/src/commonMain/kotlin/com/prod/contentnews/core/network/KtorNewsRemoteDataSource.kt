package com.prod.contentnews.core.network

import com.prod.contentnews.core.feed.TrendingRanker
import com.prod.contentnews.core.feed.TrendingHomePolicy
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.util.looksLikeEnglishContent
import com.prod.contentnews.util.matchesPreferredLanguage
import com.prod.contentnews.util.requiresEnglishBody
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
    private val vernacularRss = VernacularRssDataSource(httpClient)
    override suspend fun fetchFeedPage(
        cursor: String?,
        preferences: UserNewsPreferences,
        deviceId: String,
        pageSize: Int,
        categories: String,
        contentType: String,
    ): FeedPageResult {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank()) {
            val articles = if (allowFakeFallback) {
                fallback.latestArticles(preferences, deviceId)
            } else {
                emptyList()
            }
            return mergeRssPage(
                apiPage = FeedPageResult(articles = articles, nextCursor = null),
                preferences = preferences,
                cursor = cursor,
                contentType = contentType,
                categories = categories,
            )
        }
        val apiPage = runCatching {
            val response = httpClient.get("$normalizedBase/v1/feed") {
                applyFeedParams(preferences, deviceId, pageSize, cursor, categories, contentType)
                header(HttpHeaders.CacheControl, "no-cache, no-store")
                header("Pragma", "no-cache")
                // Bust intermediary caches so pull-to-refresh always hits latest server data.
                parameter("_ts", kotlin.time.Clock.System.now().toEpochMilliseconds().toString())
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
            )
        }.getOrElse { error ->
            if (allowFakeFallback) {
                FeedPageResult(
                    articles = fallback.latestArticles(preferences, deviceId),
                    nextCursor = null,
                )
            } else if (
                !preferences.language.usesLatinTypography ||
                EnglishTechRssCatalog.sources.isNotEmpty()
            ) {
                FeedPageResult(articles = emptyList(), nextCursor = null)
            } else {
                throw IllegalStateException("Feed request failed.", error)
            }
        }
        return mergeRssPage(apiPage, preferences, cursor, contentType, categories)
    }

    override suspend fun syncUserState(deviceId: String, preferences: UserNewsPreferences) {
        val normalizedBase = baseUrl.trimEnd('/')
        if (normalizedBase.isBlank() || deviceId.isBlank()) return
        runCatching {
            httpClient.post("$normalizedBase/v1/sync") {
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
                        language = preferences.language.languageTag,
                        region = preferences.region.code,
                        city = preferences.city,
                        state = preferences.state,
                    ),
                )
            }
        }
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
            mergeVernacularSearch(remote, needle, preferences)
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
        parameter("region", preferences.region.code)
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
        } else {
            parameter("rankingVariant", "trending")
        }
        if (contentType.isNotBlank() && contentType != "all") {
            parameter("contentType", contentType)
        }
    }

    private suspend fun mergeRssPage(
        apiPage: FeedPageResult,
        preferences: UserNewsPreferences,
        cursor: String?,
        contentType: String,
        categories: String = "",
    ): FeedPageResult {
        if (contentType == "video") {
            return mergeMixedVideoPage(apiPage, preferences, cursor)
        }
        val vernacularRaw = if (cursor.isNullOrBlank()) {
            when {
                !preferences.language.usesLatinTypography ->
                    runCatching { vernacularRss.load(preferences) }.getOrDefault(emptyList())
                preferences.region == NewsRegion.India ->
                    runCatching { vernacularRss.loadIndiaLocalForEnglish(preferences) }
                        .getOrDefault(emptyList())
                else -> emptyList()
            }
        } else {
            emptyList()
        }
        // English language = English (Latin) copy only. Never inject Hindi/Indic
        // local RSS into an English session.
        val vernacular = if (preferences.language.requiresEnglishBody()) {
            vernacularRaw.filter { article ->
                looksLikeEnglishContent(article.headline, article.summary)
            }
        } else {
            vernacularRaw
        }
        val matchingApi = apiPage.articles.filter { article ->
            article.matchesPreferredLanguage(preferences.language)
        }
        // Trending (blank categories): never pull English tech RSS into the home mix.
        // Technology hub: load tech RSS. If Trending inventory is thin after filtering
        // tech out, lean on vernacular India local + API — not LWiAI.
        val englishOverlay = if (cursor.isNullOrBlank() && preferences.language.usesLatinTypography) {
            val techLimit = when {
                isTechnologyCategoryQuery(categories) -> 32
                isTechnologyHubQuery(categories) -> 24
                else -> 0
            }
            if (techLimit == 0) {
                emptyList()
            } else {
                runCatching { vernacularRss.loadEnglishTech(preferences, limit = techLimit) }
                    .getOrDefault(emptyList())
            }
        } else {
            emptyList()
        }
        val mergedRaw = (vernacular + englishOverlay + matchingApi)
            .distinctBy { article -> article.originalUrl.lowercase() }
        val merged = if (categories.isBlank()) {
            val filtered = TrendingHomePolicy.filterForTrendingHome(mergedRaw, preferences)
            // Prefer civic/entertainment/local, but if that preferred band is empty,
            // keep any non-tech so Trending is not blank.
            val preferred = filtered.filter { TrendingHomePolicy.isPreferredTrendingBand(it) }
            preferred.ifEmpty { filtered }
        } else {
            mergedRaw
        }
        val ranked = if (categories.isBlank()) {
            TrendingRanker.rank(merged, preferences)
        } else {
            merged
        }
        return when {
            ranked.isNotEmpty() -> FeedPageResult(
                articles = ranked,
                nextCursor = if (matchingApi.isEmpty() && vernacular.isEmpty() && englishOverlay.isEmpty()) {
                    null
                } else {
                    apiPage.nextCursor
                },
            )
            categories.isBlank() && matchingApi.isNotEmpty() -> {
                // Last resort: API rows with tech stripped (ranker also strips tech).
                FeedPageResult(
                    articles = TrendingRanker.rank(matchingApi, preferences),
                    nextCursor = apiPage.nextCursor,
                )
            }
            categories.isBlank() && apiPage.articles.isNotEmpty() -> {
                FeedPageResult(
                    articles = TrendingRanker.rank(apiPage.articles, preferences),
                    nextCursor = apiPage.nextCursor,
                )
            }
            VernacularRssCatalog.feedsFor(
                preferences.language,
                preferences.city,
                preferences.state,
            ).isNotEmpty() -> {
                FeedPageResult(articles = emptyList(), nextCursor = null)
            }
            else -> apiPage
        }
    }

    private fun isTechnologyCategoryQuery(categories: String): Boolean {
        val categoryNames = categories.split(",").map { name -> name.trim() }.filter { it.isNotEmpty() }
        return categoryNames.size == 1 &&
            categoryNames.first().equals("Technology", ignoreCase = true)
    }

    private fun isTechnologyHubQuery(categories: String): Boolean {
        val categoryNames = categories.split(",").map { name -> name.trim() }.filter { it.isNotEmpty() }
        if (categoryNames.isEmpty()) return false
        return categoryNames.any { name ->
            TrendingHomePolicy.techCategories.any { tech ->
                tech.name.equals(name, ignoreCase = true) ||
                    tech.displayName.equals(name, ignoreCase = true)
            }
        } && categoryNames.none { name ->
            name.equals("GovernmentPolicies", ignoreCase = true) ||
                name.equals("DistrictNews", ignoreCase = true) ||
                name.equals("Entertainment", ignoreCase = true) ||
                name.equals("Bollywood", ignoreCase = true)
        }
    }

    private suspend fun mergeMixedVideoPage(
        apiPage: FeedPageResult,
        preferences: UserNewsPreferences,
        cursor: String?,
    ): FeedPageResult {
        val mixed = if (cursor.isNullOrBlank()) {
            runCatching { vernacularRss.loadMixedVideos(preferences, limit = 24) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val merged = (mixed + apiPage.articles)
            .filter { article -> article.mediaType == "video" && !article.videoUrl.isNullOrBlank() }
            .distinctBy { article -> article.originalUrl.lowercase() }
        return when {
            merged.isNotEmpty() -> FeedPageResult(
                articles = interleaveViralAndTechVideos(merged),
                nextCursor = if (apiPage.articles.isEmpty()) null else apiPage.nextCursor,
            )
            else -> apiPage
        }
    }

    private suspend fun mergeVernacularSearch(
        remote: List<Article>,
        query: String,
        preferences: UserNewsPreferences,
    ): List<Article> {
        val matchingRemote = remote.filter { article ->
            article.matchesPreferredLanguage(preferences.language)
        }
        if (preferences.language.usesLatinTypography) {
            val tech = runCatching { vernacularRss.loadEnglishTech(preferences, limit = 40) }
                .getOrDefault(emptyList())
                .filter { article ->
                    val haystack = "${article.headline} ${article.summary} ${article.publisher.name}"
                    haystack.contains(query, ignoreCase = true)
                }
            val merged = (tech + matchingRemote).distinctBy { it.originalUrl.lowercase() }
            return merged.ifEmpty { matchingRemote.ifEmpty { remote } }
        }
        val vernacular = runCatching { vernacularRss.load(preferences, limit = 40) }
            .getOrDefault(emptyList())
            .filter { article ->
                val haystack = "${article.headline} ${article.summary} ${article.publisher.name}"
                haystack.contains(query, ignoreCase = true)
            }
        val merged = (vernacular + matchingRemote).distinctBy { it.originalUrl.lowercase() }
        return merged.ifEmpty {
            if (VernacularRssCatalog.feedsFor(
                    preferences.language,
                    preferences.city,
                    preferences.state,
                ).isNotEmpty()) {
                emptyList()
            } else {
                remote
            }
        }
    }
}

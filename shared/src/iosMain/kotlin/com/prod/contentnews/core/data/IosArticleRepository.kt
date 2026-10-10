@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.prod.contentnews.core.data

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedLoadMoreResult
import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TrustSignal
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.FEED_PAGE_SIZE
import com.prod.contentnews.core.network.FeedPageResult
import com.prod.contentnews.util.hasFeedVisual
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

class IosArticleRepository(
    private val remoteFeedPage: suspend (
        String?,
        UserNewsPreferences,
        String,
        Int,
        String,
        String,
        Boolean,
    ) -> FeedPageResult,
    private val remoteSearch: suspend (String, UserNewsPreferences, String) -> List<Article>,
    private val remoteArticle: suspend (String) -> Article?,
    private val remoteSync: suspend (String, UserNewsPreferences) -> Unit,
    private val deviceIdProvider: suspend () -> String,
) : ArticleRepository {
    private val mutex = Mutex()
    private val articles = MutableStateFlow(loadCache())
    private val durableReadIds = linkedSetOf<String>().also { it.addAll(loadReadIds()) }
    private data class HubKey(val categories: String, val contentType: String, val language: String, val region: String, val city: String, val state: String)

    private var nextCursor: String? = null
    private var hasMore: Boolean = true
    private var activeHubKey: HubKey? = null
    private var lastPreferences = UserNewsPreferences()
    private val hubCursors = mutableMapOf<HubKey, String?>()
    private val hubHasMore = mutableMapOf<HubKey, Boolean>()
    // `synchronized` does not exist on Kotlin/Native. Copy-on-write behind
    // @Volatile keeps this readable from any thread without a lock.
    @kotlin.concurrent.Volatile
    private var protectedArticleIds: Set<String> = emptySet()

    private fun hubKey(query: FeedQuery, preferences: UserNewsPreferences): HubKey =
        HubKey(
            categories = query.categories.split(",").map { it.trim() }.sorted().joinToString(","),
            language = preferences.language.languageTag,
            region = preferences.region.code,
            city = preferences.city.orEmpty(),
            state = preferences.state.orEmpty(),
            contentType = query.contentType.trim().ifBlank { "image" },
        )

    private fun rememberHubCursor(key: HubKey, cursor: String?, more: Boolean) {
        hubCursors[key] = cursor
        hubHasMore[key] = more
        nextCursor = cursor
        hasMore = more
    }

    override fun feed(preferences: UserNewsPreferences): Flow<List<Article>> = articles

    override fun savedArticles(): Flow<List<Article>> =
        articles.map { list -> list.filter { it.isSaved } }

    override fun search(query: String, preferences: UserNewsPreferences): Flow<List<Article>> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return articles
        return flow {
            val deviceId = deviceIdProvider()
            val remote = remoteSearch(trimmed, preferences, deviceId)
            val existingById = articles.value.associateBy { it.id }
            val merged = remote.map { article ->
                val existing = existingById[article.id]
                article.copy(
                    isSaved = existing?.isSaved ?: article.isSaved,
                    isRead = existing?.isRead ?: article.isRead,
                )
            }
            if (merged.isNotEmpty()) {
                mutex.withLock {
                    val current = articles.value.associateBy { it.id }.toMutableMap()
                    merged.forEach { article -> current[article.id] = article }
                    persistLocked(current.values.toList())
                }
            }
            emit(merged)
        }
    }

    override fun article(id: String): Flow<Article?> =
        articles.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun ensureArticle(id: String): Article? {
        val trimmed = id.trim()
        if (trimmed.isBlank()) return null
        articles.value.firstOrNull { it.id == trimmed }?.let { return it }
        val remote = remoteArticle(trimmed) ?: return null
        mutex.withLock {
            val existing = articles.value.firstOrNull { it.id == remote.id }
            val merged = remote.copy(
                isSaved = existing?.isSaved ?: remote.isSaved,
                isRead = existing?.isRead ?: remote.isRead,
            )
            persistLocked(
                listOf(merged) + articles.value.filter { it.id != merged.id },
            )
            return merged
        }
    }

    override fun protectArticle(articleId: String) {
        val trimmed = articleId.trim()
        if (trimmed.isNotEmpty()) {
            protectedArticleIds = protectedArticleIds + trimmed
        }
    }

    override fun unprotectArticle(articleId: String) {
        protectedArticleIds = protectedArticleIds - articleId.trim()
    }

    override fun hasMoreFeed(query: FeedQuery): Boolean =
        hubHasMore[hubKey(query, lastPreferences)] ?: true

    override fun hasMoreFeed(): Boolean {
        val key = activeHubKey
        return if (key != null) hubHasMore[key] ?: false else hasMore
    }

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        lastPreferences = preferences
        val key = hubKey(query, preferences)
        if (query.activateHub) activeHubKey = key
        val existingIds = articles.value.map { it.id }.toSet()
        val readIds = mutex.withLock { durableReadIdsLocked() }
        val deviceId = deviceIdProvider()
        if (!query.skipRemoteSync) {
            remoteSync(deviceId, preferences)
        }
        val softPages = query.maxUnseenPages.coerceIn(1, UNSEEN_REFRESH_MAX_PAGES)
        // Inshorts-style: pull a deep unread stack (not just 3 pages / ~60 cards).
        val targetUnseen = (FEED_PAGE_SIZE * softPages).coerceAtMost(1_200)
        val unseen = collectUnseenArticles(
            preferences = preferences,
            deviceId = deviceId,
            query = query,
            readIds = readIds,
            targetCount = targetUnseen,
            maxPages = softPages,
            hubKey = key,
        ).ifEmpty {
            when {
                query.contentType == "video" -> collectUnseenArticles(
                    preferences = preferences,
                    deviceId = deviceId,
                    query = query,
                    readIds = emptySet(),
                    targetCount = FEED_PAGE_SIZE,
                    maxPages = softPages,
                    hubKey = key,
                )
                softPages < UNSEEN_REFRESH_MAX_PAGES -> collectUnseenArticles(
                    preferences = preferences,
                    deviceId = deviceId,
                    query = query,
                    readIds = readIds,
                    targetCount = FEED_PAGE_SIZE * 2,
                    maxPages = UNSEEN_REFRESH_MAX_PAGES,
                    hubKey = key,
                )
                else -> emptyList()
            }
        }
        val visibleCount = unseen.count { it.hasFeedVisual() }
        mutex.withLock {
            val keepIds = protectedArticleIds
            val kept = articles.value.filter { article ->
                article.isSaved || article.id in keepIds
            }
            val keptIds = kept.map { it.id }.toSet()
            val next = when {
                query.contentType == "video" && query.replaceLocalFeed -> {
                    val existingNonVideo = articles.value.filter { article ->
                        article.mediaType != "video" || article.isSaved || article.id in keepIds
                    }
                    val existingIdsKept = existingNonVideo.map { it.id }.toSet()
                    unseen.filter { it.id !in existingIdsKept } + existingNonVideo
                }
                query.replaceLocalFeed -> {
                    // Preserve Videos-hub inventory across Trending/category hard refresh.
                    val existingVideos = articles.value.filter { article ->
                        article.mediaType == "video" || article.isSaved || article.id in keepIds
                    }
                    val preserveIds = existingVideos.map { it.id }.toSet()
                    unseen.filter { it.id !in preserveIds } + existingVideos
                }
                else -> {
                    // Soft merge: keep all existing, upsert unseen by id.
                    val byId = articles.value.associateBy { it.id }.toMutableMap()
                    for (article in unseen) {
                        byId[article.id] = article
                    }
                    byId.values.toList()
                }
            }.map { article ->
                if (article.id in durableReadIds) article.copy(isRead = true) else article
            }
            // Never persist an empty wipe over a good cache.
            if (next.isNotEmpty()) {
                persistLocked(next)
            }
        }
        return FeedRefreshResult(
            newArticleCount = unseen.count { article -> article.id !in existingIds },
            totalSynced = visibleCount,
        )
    }

    override suspend fun loadMore(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedLoadMoreResult {
        lastPreferences = preferences
        val key = hubKey(query, preferences)
        if (query.activateHub) activeHubKey = key
        var cursor = hubCursors[key]
        var more = hubHasMore[key] ?: false
        if (!more || cursor.isNullOrBlank()) {
            rememberHubCursor(key, null, false)
            return FeedLoadMoreResult(appendedCount = 0, hasMore = false, exhausted = true)
        }
        val readIds = mutex.withLock { durableReadIdsLocked() }
        val deviceId = deviceIdProvider()
        val knownIds = articles.value.map { it.id }.toMutableSet()
        val knownKeys = articles.value.map { it.dedupeKey() }.toMutableSet()
        var appendedCount = 0
        var pagesFetched = 0
        while (pagesFetched < LOAD_MORE_MAX_PAGES && appendedCount == 0) {
            val pageCursor = cursor
            if (pageCursor.isNullOrBlank()) break
            pagesFetched++
            val page = remoteFeedPage(
                pageCursor,
                preferences,
                deviceId,
                FEED_PAGE_SIZE,
                query.categories,
                query.contentType,
                false,
            )
            cursor = page.nextCursor
            more = !page.nextCursor.isNullOrBlank()
            rememberHubCursor(key, cursor, more)
            val fresh = page.articles
                .asSequence()
                .filter { article -> article.passesCacheVisualFilter(query.contentType) }
                .filter { article -> article.id !in readIds }
                .filter { article -> article.id !in knownIds }
                .filter { article -> article.dedupeKey() !in knownKeys }
                .distinctBy { article -> article.dedupeKey() }
                .toList()
            if (fresh.isNotEmpty()) {
                mutex.withLock {
                    persistLocked(articles.value + fresh)
                }
                knownIds.addAll(fresh.map { it.id })
                knownKeys.addAll(fresh.map { it.dedupeKey() })
                appendedCount = fresh.size
                return FeedLoadMoreResult(
                    appendedCount = appendedCount,
                    hasMore = more,
                    exhausted = !more,
                )
            }
            if (!more) break
        }
        rememberHubCursor(key, cursor, more)
        return FeedLoadMoreResult(
            appendedCount = appendedCount,
            hasMore = more,
            exhausted = !more,
        )
    }

    override suspend fun setSaved(articleId: String, saved: Boolean) {
        mutex.withLock {
            persistLocked(
                articles.value.map { article ->
                    if (article.id == articleId) article.copy(isSaved = saved) else article
                },
            )
        }
    }

    override suspend fun markRead(articleId: String) {
        val trimmed = articleId.trim()
        if (trimmed.isEmpty()) return
        mutex.withLock {
            durableReadIds.add(trimmed)
            trimDurableReadIdsLocked()
            persistReadIdsLocked()
            persistLocked(
                articles.value.map { article ->
                    if (article.id == trimmed) article.copy(isRead = true) else article
                },
            )
        }
    }

    private fun durableReadIdsLocked(): Set<String> {
        // Backfill from article rows (upgrade path).
        articles.value.filter { it.isRead }.forEach { durableReadIds.add(it.id) }
        trimDurableReadIdsLocked()
        persistReadIdsLocked()
        return durableReadIds.toSet()
    }

    private fun trimDurableReadIdsLocked() {
        while (durableReadIds.size > MAX_DURABLE_READ_IDS) {
            durableReadIds.remove(durableReadIds.first())
        }
    }

    private fun persistReadIdsLocked() {
        runCatching {
            val encoded = json.encodeToString(
                ListSerializer(String.serializer()),
                durableReadIds.toList(),
            )
            (encoded as NSString).writeToFile(
                readIdsFilePath(),
                atomically = true,
                encoding = NSUTF8StringEncoding,
                error = null,
            )
        }
    }

    private fun loadReadIds(): List<String> {
        val path = readIdsFilePath()
        val raw = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private suspend fun collectUnseenArticles(
        preferences: UserNewsPreferences,
        deviceId: String,
        query: FeedQuery,
        readIds: Set<String>,
        targetCount: Int,
        maxPages: Int,
        hubKey: HubKey,
    ): List<Article> {
        val collected = ArrayList<Article>(targetCount)
        val collectedKeys = HashSet<String>()
        var cursor: String? = null
        var pagesFetched = 0
        while (collected.size < targetCount && pagesFetched < maxPages) {
            val page = remoteFeedPage(
                cursor,
                preferences,
                deviceId,
                FEED_PAGE_SIZE,
                query.categories,
                query.contentType,
                query.skipRssOverlay,
            )
            pagesFetched++
            cursor = page.nextCursor
            val more = !page.nextCursor.isNullOrBlank()
            rememberHubCursor(hubKey, cursor, more)
            for (article in page.articles) {
                if (!article.passesCacheVisualFilter(query.contentType)) continue
                if (article.id in readIds) continue
                val key = article.dedupeKey()
                if (!collectedKeys.add(key)) continue
                collected.add(article)
                if (collected.size >= targetCount) break
            }
            if (cursor.isNullOrBlank()) break
        }
        return collected
    }

    private fun persistLocked(next: List<Article>) {
        articles.value = next
        runCatching {
            val encoded = json.encodeToString(
                ListSerializer(CachedArticle.serializer()),
                next.map { it.toCached() },
            )
            (encoded as NSString).writeToFile(
                cacheFilePath(),
                atomically = true,
                encoding = NSUTF8StringEncoding,
                error = null,
            )
        }
    }

    private fun loadCache(): List<Article> {
        val path = cacheFilePath()
        val raw = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(CachedArticle.serializer()), raw)
                .map { it.toArticle() }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val UNSEEN_REFRESH_MAX_PAGES = 60
        const val LOAD_MORE_MAX_PAGES = 20
        const val MAX_DURABLE_READ_IDS = 5_000
        const val CACHE_FILE = "ios_articles_cache.json"
        const val READ_IDS_FILE = "ios_read_article_ids.json"
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun Article.passesCacheVisualFilter(contentType: String): Boolean =
            contentType == "video" ||
                !imageUrl.isNullOrBlank() ||
                !posterUrl.isNullOrBlank() ||
                !thumbnailUrl.isNullOrBlank() ||
                (mediaType == "video" && (!videoUrl.isNullOrBlank() || !hostedVideoUrl.isNullOrBlank()))

        fun cacheFilePath(): String = documentPath(CACHE_FILE)

        fun readIdsFilePath(): String = documentPath(READ_IDS_FILE)

        fun documentPath(fileName: String): String {
            val dirs = NSSearchPathForDirectoriesInDomains(
                NSDocumentDirectory,
                NSUserDomainMask,
                true,
            )
            val dir = dirs.firstOrNull() as? String ?: NSFileManager.defaultManager.currentDirectoryPath
            return "$dir/$fileName"
        }
    }
}

@Serializable
private data class CachedTrust(
    val label: String,
    val detail: String,
)

@Serializable
private data class CachedArticle(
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
    val isSaved: Boolean = false,
    val isRead: Boolean = false,
    val trustSignals: List<CachedTrust> = emptyList(),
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
    val videoDurationMs: Long? = null,
    val posterUrl: String? = null,
    val summaryOrigin: String? = null,
    val lede: String? = null,
    val recommendationReason: String? = null,
    val recommendationLabel: String? = null,
    val contentLanguage: String = "en",
    val geoScope: String = "National",
    val countryCode: String = "global",
    val geoState: String? = null,
    val geoCity: String? = null,
    val isTrending: Boolean = false,
    val clusterId: String? = null,
    val clusterSourceCount: Int = 1,
)

private fun Article.toCached(): CachedArticle = CachedArticle(
    id = id,
    headline = headline,
    summary = summary,
    originalUrl = originalUrl,
    publisherId = publisher.id,
    publisherName = publisher.name,
    publisherHomeUrl = publisher.homeUrl,
    publishedAtEpochMillis = publishedAtEpochMillis,
    category = category.name,
    readingTimeMinutes = readingTimeMinutes,
    imageUrl = imageUrl,
    thumbnailUrl = thumbnailUrl,
    isSaved = isSaved,
    isRead = isRead,
    trustSignals = trustSignals.map { CachedTrust(it.label, it.detail) },
    tags = tags,
    whyItMatters = whyItMatters,
    takeaways = takeaways,
    quizPrompt = quizPrompt,
    quizOptions = quizOptions,
    quizAnswerIndex = quizAnswerIndex,
    mediaType = mediaType,
    videoUrl = videoUrl,
    hostedVideoUrl = hostedVideoUrl,
    videoMimeType = videoMimeType,
    videoDurationMs = videoDurationMs,
    posterUrl = posterUrl,
    summaryOrigin = summaryOrigin,
    lede = lede,
    recommendationReason = recommendationReason,
    recommendationLabel = recommendationLabel,
    contentLanguage = contentLanguage,
    geoScope = geoScope.name,
    countryCode = countryCode,
    geoState = geoState,
    geoCity = geoCity,
    isTrending = isTrending,
    clusterId = clusterId,
    clusterSourceCount = clusterSourceCount,
)

private fun CachedArticle.toArticle(): Article = Article(
    id = id,
    headline = headline,
    summary = summary,
    originalUrl = originalUrl,
    publisher = Publisher(id = publisherId, name = publisherName, homeUrl = publisherHomeUrl),
    publishedAtEpochMillis = publishedAtEpochMillis,
    category = runCatching { NewsCategory.valueOf(category) }.getOrDefault(NewsCategory.Technology),
    readingTimeMinutes = readingTimeMinutes,
    imageUrl = imageUrl,
    thumbnailUrl = thumbnailUrl,
    isSaved = isSaved,
    isRead = isRead,
    trustSignals = trustSignals.map { TrustSignal(it.label, it.detail) },
    tags = tags,
    whyItMatters = whyItMatters,
    takeaways = takeaways,
    quizPrompt = quizPrompt,
    quizOptions = quizOptions,
    quizAnswerIndex = quizAnswerIndex,
    mediaType = mediaType,
    videoUrl = videoUrl,
    hostedVideoUrl = hostedVideoUrl,
    videoMimeType = videoMimeType,
    videoDurationMs = videoDurationMs,
    posterUrl = posterUrl,
    summaryOrigin = summaryOrigin,
    lede = lede,
    recommendationReason = recommendationReason,
    recommendationLabel = recommendationLabel,
    contentLanguage = contentLanguage,
    geoScope = runCatching { GeoScope.valueOf(geoScope) }.getOrDefault(GeoScope.National),
    countryCode = countryCode,
    geoState = geoState,
    geoCity = geoCity,
    isTrending = isTrending,
    clusterId = clusterId,
    clusterSourceCount = clusterSourceCount.coerceAtLeast(1),
)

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
    ) -> FeedPageResult,
    private val remoteSearch: suspend (String, UserNewsPreferences, String) -> List<Article>,
    private val remoteArticle: suspend (String) -> Article?,
    private val remoteSync: suspend (String, UserNewsPreferences) -> Unit,
    private val deviceIdProvider: suspend () -> String,
) : ArticleRepository {
    private val mutex = Mutex()
    private val articles = MutableStateFlow(loadCache())
    private val durableReadIds = linkedSetOf<String>().also { it.addAll(loadReadIds()) }
    private var nextCursor: String? = null
    private var hasMore: Boolean = true
    private var lastWrapEpochMs: Long = 0L
    // `synchronized` does not exist on Kotlin/Native. Copy-on-write behind
    // @Volatile keeps this readable from any thread without a lock.
    @kotlin.concurrent.Volatile
    private var protectedArticleIds: Set<String> = emptySet()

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

    override fun hasMoreFeed(): Boolean = hasMore

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        val existingIds = articles.value.map { it.id }.toSet()
        val readIds = mutex.withLock { durableReadIdsLocked() }
        val deviceId = deviceIdProvider()
        remoteSync(deviceId, preferences)
        val unseen = collectUnseenArticles(
            preferences = preferences,
            deviceId = deviceId,
            query = query,
            readIds = readIds,
            targetCount = FEED_PAGE_SIZE,
            maxPages = UNSEEN_REFRESH_MAX_PAGES,
        ).ifEmpty {
            if (existingIds.isEmpty()) {
                collectUnseenArticles(
                    preferences = preferences,
                    deviceId = deviceId,
                    query = query,
                    readIds = emptySet(),
                    targetCount = FEED_PAGE_SIZE,
                    maxPages = UNSEEN_REFRESH_MAX_PAGES,
                )
            } else {
                emptyList()
            }
        }
        val visibleCount = unseen.count { it.hasFeedVisual() }
        mutex.withLock {
            val keepIds = protectedArticleIds
            val kept = articles.value.filter { article ->
                article.isSaved || article.id in keepIds
            }
            val keptIds = kept.map { it.id }.toSet()
            val next = if (query.contentType == "video") {
                val existingNonVideo = articles.value.filter { article ->
                    article.mediaType != "video" || article.isSaved || article.id in keepIds
                }
                val existingIdsKept = existingNonVideo.map { it.id }.toSet()
                unseen.filter { it.id !in existingIdsKept } + existingNonVideo
            } else {
                unseen.filter { it.id !in keptIds } + kept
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
        val cursor = nextCursor
        if (!hasMore || cursor.isNullOrBlank()) {
            return wrapFromStart(preferences, query)
        }
        val readIds = mutex.withLock { durableReadIdsLocked() }
        val deviceId = deviceIdProvider()
        var appendedCount = 0
        repeat(2) {
            val pageCursor = nextCursor
            if (!hasMore || pageCursor.isNullOrBlank()) {
                return if (appendedCount > 0) {
                    FeedLoadMoreResult(appendedCount = appendedCount, hasMore = true)
                } else {
                    wrapFromStart(preferences, query)
                }
            }
            val page = remoteFeedPage(
                pageCursor,
                preferences,
                deviceId,
                FEED_PAGE_SIZE,
                query.categories,
                query.contentType,
            )
            nextCursor = page.nextCursor
            hasMore = !page.nextCursor.isNullOrBlank()
            val existingIds = articles.value.map { it.id }.toSet()
            val unread = page.articles
                .asSequence()
                .filter { article -> article.passesCacheVisualFilter(query.contentType) }
                .filter { article -> article.id !in readIds }
                .filter { article -> article.id !in existingIds }
                .distinctBy { article -> article.id }
                .toList()
            if (unread.isNotEmpty()) {
                mutex.withLock {
                    persistLocked(articles.value + unread)
                }
                appendedCount = unread.size
                if (!hasMore) hasMore = true
                return FeedLoadMoreResult(appendedCount = appendedCount, hasMore = true)
            }
            if (!hasMore) {
                return wrapFromStart(preferences, query)
            }
        }
        return if (hasMore) {
            FeedLoadMoreResult(appendedCount = 0, hasMore = true)
        } else {
            wrapFromStart(preferences, query)
        }
    }

    private suspend fun wrapFromStart(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedLoadMoreResult {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        if (now - lastWrapEpochMs < WRAP_COOLDOWN_MS) {
            hasMore = true
            nextCursor = null
            return FeedLoadMoreResult(appendedCount = 0, hasMore = true, loopToStart = true)
        }
        lastWrapEpochMs = now
        val deviceId = deviceIdProvider()
        val readIds = mutex.withLock { durableReadIdsLocked() }
        val page = remoteFeedPage(
            null,
            preferences,
            deviceId,
            FEED_PAGE_SIZE,
            query.categories,
            query.contentType,
        )
        nextCursor = page.nextCursor
        hasMore = true
        val existingIds = articles.value.map { it.id }.toSet()
        val candidates = page.articles
            .asSequence()
            .filter { article -> article.passesCacheVisualFilter(query.contentType) }
            .distinctBy { article -> article.id }
            .toList()
        val preferred = candidates.filter { article ->
            article.id !in readIds && article.id !in existingIds
        }
        val toAppend = when {
            preferred.isNotEmpty() -> preferred
            candidates.isNotEmpty() -> candidates
            else -> emptyList()
        }
        if (toAppend.isEmpty()) {
            nextCursor = null
            return FeedLoadMoreResult(appendedCount = 0, hasMore = true, loopToStart = true)
        }
        val onlyRequeueExisting = toAppend.all { it.id in existingIds } && preferred.isEmpty()
        mutex.withLock {
            val withoutDupes = articles.value.filter { article -> article.id !in toAppend.map { it.id }.toSet() }
            // Move re-queued stories to the end of the in-memory feed.
            persistLocked(withoutDupes + toAppend)
        }
        return FeedLoadMoreResult(
            appendedCount = toAppend.size,
            hasMore = true,
            loopToStart = onlyRequeueExisting,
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
    ): List<Article> {
        val collected = ArrayList<Article>(targetCount)
        val collectedIds = HashSet<String>()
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
            )
            pagesFetched++
            nextCursor = page.nextCursor
            hasMore = !page.nextCursor.isNullOrBlank()
            for (article in page.articles) {
                if (!article.passesCacheVisualFilter(query.contentType)) continue
                if (article.id in readIds) continue
                if (!collectedIds.add(article.id)) continue
                collected.add(article)
                if (collected.size >= targetCount) break
            }
            cursor = page.nextCursor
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
        const val UNSEEN_REFRESH_MAX_PAGES = 5
        const val MAX_DURABLE_READ_IDS = 5_000
        const val WRAP_COOLDOWN_MS = 3_000L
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
                (mediaType == "video" && !videoUrl.isNullOrBlank())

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
)

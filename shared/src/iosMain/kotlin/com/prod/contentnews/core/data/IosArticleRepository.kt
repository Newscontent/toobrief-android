package com.prod.contentnews.core.data

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedLoadMoreResult
import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.model.Article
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
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.concurrent.AtomicReference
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
    private var nextCursor: String? = null
    private var hasMore: Boolean = true
    private val protectedArticleIds = AtomicReference(emptySet<String>())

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
            protectedArticleIds.value = protectedArticleIds.value + trimmed
        }
    }

    override fun unprotectArticle(articleId: String) {
        protectedArticleIds.value = protectedArticleIds.value - articleId.trim()
    }

    override fun hasMoreFeed(): Boolean = hasMore

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        val existingIds = articles.value.map { it.id }.toSet()
        val readIds = articles.value.filter { it.isRead }.map { it.id }.toHashSet()
        val deviceId = deviceIdProvider()
        remoteSync(deviceId, preferences)
        val unseen = collectUnseenArticles(
            preferences = preferences,
            deviceId = deviceId,
            query = query,
            readIds = readIds,
            targetCount = FEED_PAGE_SIZE,
            maxPages = UNSEEN_REFRESH_MAX_PAGES,
        )
        val visibleCount = unseen.count { it.hasFeedVisual() }
        mutex.withLock {
            val keepIds = protectedArticleIds.value
            val kept = articles.value.filter { article ->
                article.isSaved || article.id in keepIds
            }
            val keptIds = kept.map { it.id }.toSet()
            val next = unseen.filter { it.id !in keptIds } + kept
            if (next.isNotEmpty() || existingIds.isEmpty()) {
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
            return FeedLoadMoreResult(appendedCount = 0, hasMore = false)
        }
        val readIds = articles.value.filter { it.isRead }.map { it.id }.toHashSet()
        val deviceId = deviceIdProvider()
        var appendedCount = 0
        repeat(2) {
            val pageCursor = nextCursor
            if (!hasMore || pageCursor.isNullOrBlank()) {
                return FeedLoadMoreResult(appendedCount = appendedCount, hasMore = false)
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
                return FeedLoadMoreResult(appendedCount = appendedCount, hasMore = hasMore)
            }
        }
        return FeedLoadMoreResult(appendedCount = 0, hasMore = hasMore)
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
        mutex.withLock {
            persistLocked(
                articles.value.map { article ->
                    if (article.id == articleId) article.copy(isRead = true) else article
                },
            )
        }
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

    @OptIn(ExperimentalForeignApi::class)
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

    @OptIn(ExperimentalForeignApi::class)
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
        const val CACHE_FILE = "ios_articles_cache.json"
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

        fun cacheFilePath(): String {
            val dirs = NSSearchPathForDirectoriesInDomains(
                NSDocumentDirectory,
                NSUserDomainMask,
                true,
            )
            val dir = dirs.firstOrNull() as? String ?: NSFileManager.defaultManager.currentDirectoryPath
            return "$dir/$CACHE_FILE"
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
)

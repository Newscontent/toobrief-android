package com.prod.contentnews.core.database

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedLoadMoreResult
import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.feed.TrendingRanker
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.FeedPageResult
import com.prod.contentnews.core.network.FEED_PAGE_SIZE
import com.prod.contentnews.util.hasFeedReadyBrief
import com.prod.contentnews.util.hasFeedVisual
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.Clock

class RoomArticleRepository(
    private val articleDao: ArticleDao,
    private val readArticleIdDao: ReadArticleIdDao,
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
    private data class HubKey(val categories: String, val contentType: String, val language: String, val region: String, val city: String, val state: String)

    private val hubLocks = java.util.concurrent.ConcurrentHashMap<HubKey, Mutex>()
    private val warmReadyCounts = java.util.concurrent.ConcurrentHashMap<HubKey, Int>()
    private var nextCursor: String? = null
    private var hasMore: Boolean = true
    private var activeHubKey: HubKey? = null
    private var lastPreferences = UserNewsPreferences()
    private val hubCursors = mutableMapOf<HubKey, String?>()
    private val hubHasMore = mutableMapOf<HubKey, Boolean>()
    private val protectedArticleIds =
        java.util.Collections.synchronizedSet(linkedSetOf<String>())
    private val protectedReadingId = MutableStateFlow<String?>(null)

    fun protectReadingArticle(articleId: String?) { protectedReadingId.value = articleId }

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

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun feed(preferences: UserNewsPreferences): Flow<List<Article>> =
        protectedReadingId.flatMapLatest { readingId ->
            articleDao.feedArticles(readingId).map { entities ->
                entities.map { entity -> entity.asExternalModel() }
                    .filter { article -> article.hasFeedReadyBrief() ||
                        (article.summaryOrigin == "editorial_withdrawn" && article.id == readingId) }
            }
        }

    override fun savedArticles(): Flow<List<Article>> =
        articleDao.savedArticles().map { entities ->
            entities.map { entity -> entity.asExternalModel() }
        }

    override fun search(query: String, preferences: UserNewsPreferences): Flow<List<Article>> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return articleDao.feedArticles().map { entities ->
                entities.map { entity -> entity.asExternalModel() }
            }
        }
        return flow {
            val deviceId = deviceIdProvider()
            val remote = remoteSearch(trimmed, preferences, deviceId)
            val existingById =
                articleDao.articlesById(remote.map { article -> article.id }).associateBy { it.id }
            val durableRead = durableReadIds()
            val merged = remote.map { article ->
                val existing = existingById[article.id]
                article.copy(
                    isSaved = existing?.isSaved ?: article.isSaved,
                    isRead = existing?.isRead == true || article.id in durableRead || article.isRead,
                )
            }
            if (merged.isNotEmpty()) {
                val startRank = articleDao.maxFeedRank() + 1
                articleDao.mergeRemoteArticles(
                    merged.mapIndexed { index, article ->
                        article.asEntity(feedRank = startRank + index)
                    },
                )
                reapplyDurableReadFlags(merged.map { it.id })
            }
            emit(merged)
        }
    }

    override fun article(id: String): Flow<Article?> =
        articleDao.article(id).map { entity -> entity?.asExternalModel() }

    override suspend fun ensureArticle(id: String): Article? {
        val trimmed = id.trim()
        if (trimmed.isBlank()) return null
        articleDao.articlesById(listOf(trimmed)).firstOrNull()?.asExternalModel()?.let { return it }
        val remote = remoteArticle(trimmed) ?: return null
        val existing = articleDao.articlesById(listOf(remote.id)).firstOrNull()
        val durableRead = durableReadIds()
        val rank = if (existing != null) existing.feedRank else articleDao.maxFeedRank() + 1
        val isRead = existing?.isRead == true || remote.id in durableRead || remote.isRead
        articleDao.mergeRemoteArticles(
            listOf(
                remote.copy(
                    isSaved = existing?.isSaved ?: remote.isSaved,
                    isRead = isRead,
                ).asEntity(feedRank = rank),
            ),
        )
        return remote.copy(
            isSaved = existing?.isSaved ?: remote.isSaved,
            isRead = isRead,
        )
    }

    override fun protectArticle(articleId: String) {
        val trimmed = articleId.trim()
        if (trimmed.isNotEmpty()) {
            protectedArticleIds.add(trimmed)
        }
    }

    override fun unprotectArticle(articleId: String) {
        protectedArticleIds.remove(articleId.trim())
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
        val key = hubKey(query, preferences)
        return hubLocks.computeIfAbsent(key) { Mutex() }.withLock {
            if (!query.activateHub && warmReadyCounts.containsKey(key)) {
                FeedRefreshResult(newArticleCount = 0, totalSynced = warmReadyCounts[key] ?: 0)
            } else refreshHub(preferences, query)
        }
    }

    private suspend fun refreshHub(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        lastPreferences = preferences
        val key = hubKey(query, preferences)
        if (query.activateHub) activeHubKey = key
        val existingIds = articleDao.getAllArticleIds().toSet()
        val readIds = durableReadIds()
        val deviceId = deviceIdProvider()
        if (!query.skipRemoteSync) {
            remoteSync(deviceId, preferences)
        }
        val categoryNames = query.categories
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val isVideoHub = query.contentType == "video"
        val softPages = query.maxUnseenPages.coerceIn(1, UNSEEN_REFRESH_MAX_PAGES)
        // Stop once there is a useful reading stack. maxPages still allows us to
        // search deeply through already-read pages; pagination fills the rest later.
        val targetUnseen = FEED_PAGE_SIZE * minOf(softPages, 3)
        val unseen = collectUnseenArticles(
            preferences = preferences,
            deviceId = deviceId,
            query = query,
            readIds = readIds,
            targetCount = targetUnseen,
            maxPages = softPages,
            startCursor = null,
            hubKey = key,
        ).ifEmpty {
            when {
                // Videos inventory is thin: allow already-read clips so the hub is not empty.
                isVideoHub -> collectUnseenArticles(
                    preferences = preferences,
                    deviceId = deviceId,
                    query = query,
                    readIds = emptySet(),
                    targetCount = FEED_PAGE_SIZE,
                    maxPages = softPages,
                    startCursor = null,
                    hubKey = key,
                )
                // Text hubs: shallow walks often stop on a run of already-read cards.
                // Dig deeper for unread before declaring the category empty.
                softPages < UNSEEN_REFRESH_MAX_PAGES -> collectUnseenArticles(
                    preferences = preferences,
                    deviceId = deviceId,
                    query = query,
                    readIds = readIds,
                    targetCount = FEED_PAGE_SIZE * 2,
                    maxPages = UNSEEN_REFRESH_MAX_PAGES,
                    startCursor = null,
                    hubKey = key,
                )
                else -> emptyList()
            }
        }
        val ordered = unseen

        val remoteEntities = ordered.mapIndexed { index, article ->
            article.asEntity(feedRank = index)
        }
        val visibleCount = remoteEntities.count { entity ->
            entity.asExternalModel().hasFeedVisual()
        }

        val keepIds = (protectedArticleIds.toList() + listOfNotNull(protectedReadingId.value)).distinct()
        // Never replace the local feed with an empty remote result — that is the
        // main path to a permanent blank Trending after API/RSS failure or all-read.
        if (remoteEntities.isNotEmpty()) {
            when {
                isVideoHub && query.replaceLocalFeed -> {
                    articleDao.replaceVideosFromRemote(
                        remoteArticles = remoteEntities,
                        keepArticleIds = keepIds,
                    )
                }
                query.replaceLocalFeed -> {
                    // Preserve Videos-hub inventory across Trending/category hard refresh
                    // so tapping Videos still paints instantly from Room.
                    val keepWithVideos = (keepIds + articleDao.getVideoArticleIds()).distinct()
                    articleDao.replaceFeedFromRemote(
                        remoteArticles = remoteEntities,
                        categoryNames = categoryNames,
                        keepArticleIds = keepWithVideos,
                    )
                }
                else -> {
                    // Soft hub switch / warm: upsert only — keep sibling hub inventory and
                    // existing ranks so the pager does not reshuffle under the user.
                    articleDao.mergeRemoteArticles(remoteEntities, preserveFeedRank = true)
                }
            }
        }
        reapplyDurableReadFlags(remoteEntities.map { it.id } + keepIds)

        if (visibleCount > 0) warmReadyCounts[key] = visibleCount
        return FeedRefreshResult(
            newArticleCount = unseen.count { article -> article.id !in existingIds },
            totalSynced = visibleCount,
        )
    }

    override suspend fun loadMore(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedLoadMoreResult {
        val key = hubKey(query, preferences)
        return hubLocks.computeIfAbsent(key) { Mutex() }.withLock {
            loadMoreHub(preferences, query)
        }
    }

    private suspend fun loadMoreHub(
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

        val readIds = durableReadIds()
        val deviceId = deviceIdProvider()
        val knownIds = articleDao.getAllArticleIds().toMutableSet()
        val knownKeys = knownIds.toMutableSet()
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
            if (page.withdrawnArticleIds.isNotEmpty()) articleDao.markEditorialWithdrawals(page.withdrawnArticleIds)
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
                val startRank = articleDao.maxFeedRank() + 1
                articleDao.appendFeedArticles(
                    fresh.mapIndexed { index, article ->
                        article.asEntity(feedRank = startRank + index)
                    },
                )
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
        // Walked max pages of already-seen inventory with cursor still open — keep
        // hasMore so the next near-end trigger continues paging for unlimited fresh news.
        return FeedLoadMoreResult(
            appendedCount = appendedCount,
            hasMore = more,
            exhausted = !more,
        )
    }

    /**
     * Walk feed pages from [startCursor], skipping locally-read IDs, until [targetCount]
     * unread articles are collected or [maxPages] is hit.
     */
    private suspend fun collectUnseenArticles(
        preferences: UserNewsPreferences,
        deviceId: String,
        query: FeedQuery,
        readIds: Set<String>,
        targetCount: Int,
        maxPages: Int,
        startCursor: String?,
        hubKey: HubKey,
    ): List<Article> {
        val collected = ArrayList<Article>(targetCount)
        val collectedKeys = HashSet<String>()
        var cursor = startCursor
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
            if (page.withdrawnArticleIds.isNotEmpty()) articleDao.markEditorialWithdrawals(page.withdrawnArticleIds)
            cursor = page.nextCursor
            val more = !page.nextCursor.isNullOrBlank()
            rememberHubCursor(hubKey, cursor, more)
            for (article in page.articles) {
                if (!article.passesCacheVisualFilter(query.contentType)) continue
                if (article.id in readIds) continue
                val key = article.dedupeKey()
                if (!collectedKeys.add(key)) continue
                collected.add(article)
            }
            if (cursor.isNullOrBlank()) break
        }
        return collected
    }

    override suspend fun setSaved(articleId: String, saved: Boolean) {
        articleDao.setSaved(articleId, saved)
    }

    override suspend fun markRead(articleId: String) {
        val trimmed = articleId.trim()
        if (trimmed.isEmpty()) return
        articleDao.markRead(trimmed)
        readArticleIdDao.upsert(
            ReadArticleIdEntity(
                id = trimmed,
                readAtEpochMillis = Clock.System.now().toEpochMilliseconds(),
            ),
        )
        trimDurableReadHistory()
    }

    private suspend fun durableReadIds(): Set<String> {
        val fromTable = readArticleIdDao.getAllIds()
        val fromArticles = articleDao.getReadArticleIds()
        // Backfill article-row reads into durable store (upgrade path).
        if (fromArticles.isNotEmpty()) {
            val known = fromTable.toHashSet()
            val now = Clock.System.now().toEpochMilliseconds()
            fromArticles.forEach { id ->
                if (id !in known) {
                    readArticleIdDao.upsert(ReadArticleIdEntity(id = id, readAtEpochMillis = now))
                }
            }
            trimDurableReadHistory()
            return known + fromArticles
        }
        return fromTable.toSet()
    }

    private suspend fun reapplyDurableReadFlags(candidateIds: Collection<String>) {
        val durable = readArticleIdDao.getAllIds().toHashSet()
        val toMark = candidateIds.filter { it in durable }
        if (toMark.isNotEmpty()) {
            articleDao.markReadIds(toMark)
        }
    }

    private suspend fun trimDurableReadHistory() {
        val excess = readArticleIdDao.count() - MAX_DURABLE_READ_IDS
        if (excess > 0) {
            readArticleIdDao.deleteOldest(excess)
        }
    }

    private companion object {
        /** Hard cap for refresh page walks — keep high so a full unread stack can load. */
        const val UNSEEN_REFRESH_MAX_PAGES = 60
        /** Per loadMore trigger — enough pages to keep swipe inventory ahead of the user. */
        const val LOAD_MORE_MAX_PAGES = 20
        const val MAX_DURABLE_READ_IDS = 5_000

        fun Article.passesCacheVisualFilter(contentType: String): Boolean =
            hasFeedReadyBrief() &&
                (
                    contentType == "video" ||
                        !imageUrl.isNullOrBlank() ||
                        !posterUrl.isNullOrBlank() ||
                        !thumbnailUrl.isNullOrBlank() ||
                        (mediaType == "video" && (!videoUrl.isNullOrBlank() || !hostedVideoUrl.isNullOrBlank()))
                )
    }
}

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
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
    ) -> FeedPageResult,
    private val remoteSearch: suspend (String, UserNewsPreferences, String) -> List<Article>,
    private val remoteArticle: suspend (String) -> Article?,
    private val remoteSync: suspend (String, UserNewsPreferences) -> Unit,
    private val deviceIdProvider: suspend () -> String,
) : ArticleRepository {
    private var nextCursor: String? = null
    private var hasMore: Boolean = true
    private var lastWrapEpochMs: Long = 0L
    private val protectedArticleIds =
        java.util.Collections.synchronizedSet(linkedSetOf<String>())

    override fun feed(preferences: UserNewsPreferences): Flow<List<Article>> =
        articleDao.feedArticles().map { entities ->
            entities.map { entity -> entity.asExternalModel() }
                .filter { article -> article.hasFeedReadyBrief() }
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

    override fun hasMoreFeed(): Boolean = hasMore

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        val existingIds = articleDao.getAllArticleIds().toSet()
        val readIds = durableReadIds()
        val deviceId = deviceIdProvider()
        remoteSync(deviceId, preferences)
        val categoryNames = query.categories
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val unseen = collectUnseenArticles(
            preferences = preferences,
            deviceId = deviceId,
            query = query,
            readIds = readIds,
            targetCount = FEED_PAGE_SIZE,
            maxPages = UNSEEN_REFRESH_MAX_PAGES,
            startCursor = null,
        ).ifEmpty {
            // Cold cache + everything already in durable reads → still show stories
            // rather than leaving Trending blank after a Room wipe / failed unread pass.
            if (existingIds.isEmpty()) {
                collectUnseenArticles(
                    preferences = preferences,
                    deviceId = deviceId,
                    query = query,
                    readIds = emptySet(),
                    targetCount = FEED_PAGE_SIZE,
                    maxPages = UNSEEN_REFRESH_MAX_PAGES,
                    startCursor = null,
                )
            } else {
                emptyList()
            }
        }
        val ordered = if (query.contentType != "video" && query.categories.isBlank()) {
            TrendingRanker.rank(unseen, preferences)
        } else {
            unseen
        }

        val remoteEntities = ordered.mapIndexed { index, article ->
            article.asEntity(feedRank = index)
        }
        val visibleCount = remoteEntities.count { entity ->
            entity.asExternalModel().hasFeedVisual()
        }

        val keepIds = protectedArticleIds.toList()
        val isVideoHub = query.contentType == "video"
        // Never replace the local feed with an empty remote result — that is the
        // main path to a permanent blank Trending after API/RSS failure or all-read.
        val shouldReplace = !isVideoHub && remoteEntities.isNotEmpty()
        if (isVideoHub) {
            if (remoteEntities.isNotEmpty()) {
                articleDao.mergeRemoteArticles(remoteEntities, preserveFeedRank = false)
            }
        } else if (shouldReplace) {
            articleDao.replaceFeedFromRemote(
                remoteArticles = remoteEntities,
                categoryNames = categoryNames,
                keepArticleIds = keepIds,
            )
        }
        reapplyDurableReadFlags(remoteEntities.map { it.id } + keepIds)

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
        val readIds = durableReadIds()
        val deviceId = deviceIdProvider()
        var appendedCount = 0
        // Try current page; if almost all seen, request the next cursor once.
        repeat(2) {
            val pageCursor = nextCursor
            if (!hasMore || pageCursor.isNullOrBlank()) {
                return if (appendedCount > 0) {
                    FeedLoadMoreResult(appendedCount = appendedCount, hasMore = true, loopToStart = false)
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
            val unread = page.articles
                .asSequence()
                .filter { article -> article.passesCacheVisualFilter(query.contentType) }
                .filter { article -> article.id !in readIds }
                .distinctBy { article -> article.id }
                .toList()
            if (unread.isNotEmpty()) {
                val startRank = articleDao.maxFeedRank() + 1
                articleDao.appendFeedArticles(
                    unread.mapIndexed { index, article ->
                        article.asEntity(feedRank = startRank + index)
                    },
                )
                appendedCount = unread.size
                // Exhausted server pages → keep hasMore so the next call wraps.
                if (!hasMore) {
                    hasMore = true
                }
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

    /**
     * Restart pagination from the first ranked page so the feed never ends.
     * If nothing new can be appended, signal the UI to loop to the first story.
     */
    private suspend fun wrapFromStart(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedLoadMoreResult {
        val now = Clock.System.now().toEpochMilliseconds()
        if (now - lastWrapEpochMs < WRAP_COOLDOWN_MS) {
            hasMore = true
            nextCursor = null
            return FeedLoadMoreResult(appendedCount = 0, hasMore = true, loopToStart = true)
        }
        lastWrapEpochMs = now
        val deviceId = deviceIdProvider()
        val readIds = durableReadIds()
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
        val existingIds = articleDao.articlesById(page.articles.map { it.id }).map { it.id }.toSet()
        // Prefer unseen; if all seen, re-queue the page at the end so scrolling continues.
        val candidates = page.articles
            .asSequence()
            .filter { article -> article.passesCacheVisualFilter(query.contentType) }
            .distinctBy { article -> article.id }
            .toList()
        val preferred = candidates.filter { article -> article.id !in readIds }
        val toAppend = when {
            preferred.isNotEmpty() -> preferred
            candidates.isNotEmpty() -> candidates
            else -> emptyList()
        }
        if (toAppend.isEmpty()) {
            nextCursor = null
            return FeedLoadMoreResult(appendedCount = 0, hasMore = true, loopToStart = true)
        }
        val startRank = articleDao.maxFeedRank() + 1
        val onlyRequeueExisting = toAppend.all { it.id in existingIds } && preferred.isEmpty()
        articleDao.mergeRemoteArticles(
            toAppend.mapIndexed { index, article ->
                article.asEntity(feedRank = startRank + index)
            },
            preserveFeedRank = false,
        )
        // After a full re-queue of already-cached stories, loop UI to the start of that block.
        return FeedLoadMoreResult(
            appendedCount = toAppend.size,
            hasMore = true,
            loopToStart = onlyRequeueExisting,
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
    ): List<Article> {
        val collected = ArrayList<Article>(targetCount)
        val collectedIds = HashSet<String>()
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
        const val UNSEEN_REFRESH_MAX_PAGES = 5
        const val MAX_DURABLE_READ_IDS = 5_000
        const val WRAP_COOLDOWN_MS = 3_000L

        fun Article.passesCacheVisualFilter(contentType: String): Boolean =
            hasFeedReadyBrief() &&
                (
                    contentType == "video" ||
                        !imageUrl.isNullOrBlank() ||
                        !posterUrl.isNullOrBlank() ||
                        !thumbnailUrl.isNullOrBlank() ||
                        (mediaType == "video" && !videoUrl.isNullOrBlank())
                )
    }
}

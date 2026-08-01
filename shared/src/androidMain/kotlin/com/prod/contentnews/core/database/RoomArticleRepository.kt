package com.prod.contentnews.core.database

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedLoadMoreResult
import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.FeedPageResult
import com.prod.contentnews.core.network.FEED_PAGE_SIZE
import com.prod.contentnews.util.hasFeedVisual
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class RoomArticleRepository(
    private val articleDao: ArticleDao,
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
    private val protectedArticleIds =
        java.util.Collections.synchronizedSet(linkedSetOf<String>())

    override fun feed(preferences: UserNewsPreferences): Flow<List<Article>> =
        articleDao.feedArticles().map { entities ->
            entities.map { entity -> entity.asExternalModel() }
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
            val merged = remote.map { article ->
                val existing = existingById[article.id]
                article.copy(
                    isSaved = existing?.isSaved ?: article.isSaved,
                    isRead = existing?.isRead ?: article.isRead,
                )
            }
            if (merged.isNotEmpty()) {
                val startRank = articleDao.maxFeedRank() + 1
                articleDao.mergeRemoteArticles(
                    merged.mapIndexed { index, article ->
                        article.asEntity(feedRank = startRank + index)
                    },
                )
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
        val rank = if (existing != null) existing.feedRank else articleDao.maxFeedRank() + 1
        articleDao.mergeRemoteArticles(
            listOf(
                remote.copy(
                    isSaved = existing?.isSaved ?: remote.isSaved,
                    isRead = existing?.isRead ?: remote.isRead,
                ).asEntity(feedRank = rank),
            ),
        )
        return remote.copy(
            isSaved = existing?.isSaved ?: remote.isSaved,
            isRead = existing?.isRead ?: remote.isRead,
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
        val readIds = articleDao.getReadArticleIds().toHashSet()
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
        )

        val remoteEntities = unseen.mapIndexed { index, article ->
            article.asEntity(feedRank = index)
        }
        val visibleCount = remoteEntities.count { entity ->
            entity.asExternalModel().hasFeedVisual()
        }

        val keepIds = protectedArticleIds.toList()
        // Always rebuild the unsaved queue from unread candidates (skip already-seen).
        if (remoteEntities.isNotEmpty()) {
            articleDao.replaceFeedFromRemote(
                remoteArticles = remoteEntities,
                categoryNames = categoryNames,
                keepArticleIds = keepIds,
            )
        } else if (existingIds.isEmpty()) {
            articleDao.replaceFeedFromRemote(
                remoteArticles = emptyList(),
                categoryNames = categoryNames,
                keepArticleIds = keepIds,
            )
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
        val readIds = articleDao.getReadArticleIds().toHashSet()
        val deviceId = deviceIdProvider()
        var appendedCount = 0
        // Try current page; if almost all seen, request the next cursor once.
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
                return FeedLoadMoreResult(appendedCount = appendedCount, hasMore = hasMore)
            }
        }
        return FeedLoadMoreResult(appendedCount = 0, hasMore = hasMore)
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
        articleDao.markRead(articleId)
    }

    private companion object {
        const val UNSEEN_REFRESH_MAX_PAGES = 5

        fun Article.passesCacheVisualFilter(contentType: String): Boolean =
            contentType == "video" ||
                !imageUrl.isNullOrBlank() ||
                !posterUrl.isNullOrBlank() ||
                !thumbnailUrl.isNullOrBlank() ||
                (mediaType == "video" && !videoUrl.isNullOrBlank())
    }
}

package com.prod.contentnews.core.database

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedLoadMoreResult
import com.prod.contentnews.core.domain.FeedQuery
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.FeedPageResult
import com.prod.contentnews.core.network.FEED_PAGE_SIZE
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
    private val remoteSync: suspend (String, UserNewsPreferences) -> Unit,
    private val deviceIdProvider: suspend () -> String,
) : ArticleRepository {
    private var nextCursor: String? = null
    private var hasMore: Boolean = true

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
            emit(
                remote.map { article ->
                    val existing = existingById[article.id]
                    article.copy(
                        isSaved = existing?.isSaved ?: article.isSaved,
                        isRead = existing?.isRead ?: article.isRead,
                    )
                },
            )
        }
    }

    override fun article(id: String): Flow<Article?> =
        articleDao.article(id).map { entity -> entity?.asExternalModel() }

    override fun hasMoreFeed(): Boolean = hasMore

    override suspend fun refresh(
        preferences: UserNewsPreferences,
        query: FeedQuery,
    ): FeedRefreshResult {
        val existingIds = articleDao.getAllArticleIds().toSet()
        val deviceId = deviceIdProvider()
        remoteSync(deviceId, preferences)
        val page = remoteFeedPage(
            null,
            preferences,
            deviceId,
            FEED_PAGE_SIZE,
            query.categories,
            query.contentType,
        )
        nextCursor = page.nextCursor
        hasMore = !page.nextCursor.isNullOrBlank()
        val categoryNames = query.categories
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val newArticleCount = page.articles.count { article -> article.id !in existingIds }
        if (query.replaceLocalFeed) {
            articleDao.replaceFeedFromRemote(
                remoteArticles = page.articles.mapIndexed { index, article ->
                    article.asEntity(feedRank = index)
                },
                categoryNames = categoryNames,
            )
        } else {
            val staleCutoff = kotlin.time.Clock.System.now().toEpochMilliseconds() - STALE_ARTICLE_MILLIS
            articleDao.syncFeedFromRemote(
                remoteArticles = page.articles.mapIndexed { index, article ->
                    article.asEntity(feedRank = index)
                },
                staleCutoffMillis = staleCutoff,
            )
        }
        return FeedRefreshResult(
            newArticleCount = newArticleCount,
            totalSynced = page.articles.size,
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
        val deviceId = deviceIdProvider()
        val page = remoteFeedPage(
            cursor,
            preferences,
            deviceId,
            FEED_PAGE_SIZE,
            query.categories,
            query.contentType,
        )
        nextCursor = page.nextCursor
        hasMore = !page.nextCursor.isNullOrBlank()
        if (page.articles.isEmpty()) {
            return FeedLoadMoreResult(appendedCount = 0, hasMore = hasMore)
        }
        val startRank = articleDao.maxFeedRank() + 1
        articleDao.appendFeedArticles(
            page.articles.mapIndexed { index, article ->
                article.asEntity(feedRank = startRank + index)
            },
        )
        return FeedLoadMoreResult(
            appendedCount = page.articles.size,
            hasMore = hasMore,
        )
    }

    override suspend fun setSaved(articleId: String, saved: Boolean) {
        articleDao.setSaved(articleId, saved)
    }

    override suspend fun markRead(articleId: String) {
        articleDao.markRead(articleId)
    }

    private companion object {
        const val STALE_ARTICLE_MILLIS = 30L * 24L * 60L * 60L * 1_000L
    }
}

package com.prod.contentnews.core.database

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class RoomArticleRepository(
    private val articleDao: ArticleDao,
    private val remoteArticles: suspend (UserNewsPreferences, String) -> List<Article>,
    private val remoteSearch: suspend (String, UserNewsPreferences, String) -> List<Article>,
    private val deviceIdProvider: suspend () -> String,
) : ArticleRepository {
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

    override suspend fun refresh(preferences: UserNewsPreferences): FeedRefreshResult {
        val existingIds = articleDao.getAllArticleIds().toSet()
        val deviceId = deviceIdProvider()
        val remote = remoteArticles(preferences, deviceId)
        val staleCutoff = kotlin.time.Clock.System.now().toEpochMilliseconds() - STALE_ARTICLE_MILLIS
        val newArticleCount = remote.count { article -> article.id !in existingIds }
        articleDao.syncFeedFromRemote(
            remoteArticles = remote.mapIndexed { index, article ->
                article.asEntity(feedRank = index)
            },
            staleCutoffMillis = staleCutoff,
        )
        return FeedRefreshResult(
            newArticleCount = newArticleCount,
            totalSynced = remote.size,
        )
    }

    private companion object {
        const val STALE_ARTICLE_MILLIS = 30L * 24L * 60L * 60L * 1_000L
    }

    override suspend fun setSaved(articleId: String, saved: Boolean) {
        articleDao.setSaved(articleId, saved)
    }

    override suspend fun markRead(articleId: String) {
        articleDao.markRead(articleId)
    }
}

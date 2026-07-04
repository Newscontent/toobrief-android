package com.prod.contentnews.core.database

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.domain.FeedRefreshResult
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomArticleRepository(
    private val articleDao: ArticleDao,
    private val remoteArticles: suspend (UserNewsPreferences) -> List<Article>,
    private val remoteSearch: (suspend (String, UserNewsPreferences) -> List<Article>)? = null,
) : ArticleRepository {
    override fun feed(preferences: UserNewsPreferences): Flow<List<Article>> =
        articleDao.feedArticles().map { entities ->
            entities.map { entity -> entity.asExternalModel() }
        }

    override fun savedArticles(): Flow<List<Article>> =
        articleDao.savedArticles().map { entities ->
            entities.map { entity -> entity.asExternalModel() }
        }

    override fun search(query: String, preferences: UserNewsPreferences): Flow<List<Article>> =
        articleDao.search("%${query.trim()}%").map { entities ->
            entities.map { entity -> entity.asExternalModel() }
        }

    override fun article(id: String): Flow<Article?> =
        articleDao.article(id).map { entity -> entity?.asExternalModel() }

    override suspend fun refresh(preferences: UserNewsPreferences): FeedRefreshResult {
        val existingIds = articleDao.getAllArticleIds().toSet()
        val remote = remoteArticles(preferences)
        val staleCutoff = kotlin.time.Clock.System.now().toEpochMilliseconds() - STALE_ARTICLE_MILLIS
        val newArticleCount = remote.count { article -> article.id !in existingIds }

        // Only prune truly stale unsaved articles — never wipe the whole cache.
        articleDao.mergeAndPruneStale(
            remoteArticles = remote.map { article -> article.asEntity() },
            staleCutoffMillis = staleCutoff,
        )
        return FeedRefreshResult(
            newArticleCount = newArticleCount,
            totalSynced = remote.size,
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

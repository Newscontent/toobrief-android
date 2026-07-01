package com.prod.contentnews.core.database

import com.prod.contentnews.core.domain.ArticleRepository
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomArticleRepository(
    private val articleDao: ArticleDao,
    private val remoteArticles: suspend () -> List<Article>,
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

    override suspend fun refresh() {
        val remote = remoteArticles()
        val staleCutoff = kotlin.time.Clock.System.now().toEpochMilliseconds() - STALE_ARTICLE_MILLIS
        articleDao.syncFeedFromRemote(
            remoteArticles = remote.map { article -> article.asEntity() },
            staleCutoffMillis = staleCutoff,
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

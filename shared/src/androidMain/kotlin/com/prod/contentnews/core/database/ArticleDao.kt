package com.prod.contentnews.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Lightweight projection for publisher autocomplete. */
data class PublisherSummary(val publisherId: String, val publisherName: String)

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles ORDER BY publishedAtEpochMillis DESC, id DESC LIMIT 500")
    fun feedArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE isSaved = 1 ORDER BY publishedAtEpochMillis DESC, id DESC")
    fun savedArticles(): Flow<List<ArticleEntity>>

    @Query(
        """
        SELECT * FROM articles
        WHERE headline LIKE :query OR summary LIKE :query OR publisherName LIKE :query
        ORDER BY publishedAtEpochMillis DESC
        """
    )
    fun search(query: String): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE id = :id")
    fun article(id: String): Flow<ArticleEntity?>

    @Query("SELECT * FROM articles WHERE id IN (:ids)")
    suspend fun articlesById(ids: List<String>): List<ArticleEntity>

    @Upsert
    suspend fun upsertArticles(articles: List<ArticleEntity>)

    @Query("UPDATE articles SET isSaved = :saved WHERE id = :articleId")
    suspend fun setSaved(articleId: String, saved: Boolean)

    @Query("UPDATE articles SET isRead = 1 WHERE id = :articleId")
    suspend fun markRead(articleId: String)

    @Query("SELECT id FROM articles")
    suspend fun getAllArticleIds(): List<String>

    /** Returns distinct (publisherId, publisherName) pairs for autocomplete. */
    @Query("SELECT DISTINCT publisherId, publisherName FROM articles ORDER BY publisherName ASC")
    suspend fun allPublisherNames(): List<PublisherSummary>

    @Query("DELETE FROM articles WHERE isSaved = 0")
    suspend fun deleteAllUnsavedArticles()

    @Query("DELETE FROM articles WHERE isSaved = 0 AND publishedAtEpochMillis < :cutoffMillis")
    suspend fun deleteStaleUnsavedArticles(cutoffMillis: Long)

    @Transaction
    suspend fun mergeAndPruneStale(remoteArticles: List<ArticleEntity>, staleCutoffMillis: Long) {
        // Only delete articles older than 30 days that the user hasn't saved.
        deleteStaleUnsavedArticles(staleCutoffMillis)
        // Merge new remote articles while preserving local saved/read state.
        mergeRemoteArticles(remoteArticles)
    }

    @Transaction
    suspend fun mergeRemoteArticles(remoteArticles: List<ArticleEntity>) {
        val existingById = articlesById(remoteArticles.map { it.id }).associateBy { it.id }
        upsertArticles(
            remoteArticles.map { article ->
                val existing = existingById[article.id]
                if (existing == null) {
                    article
                } else {
                    article.copy(isSaved = existing.isSaved, isRead = existing.isRead)
                }
            },
        )
    }
}

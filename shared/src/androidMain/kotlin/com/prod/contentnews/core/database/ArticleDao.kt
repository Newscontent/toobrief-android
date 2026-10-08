package com.prod.contentnews.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ArticleDao {
    @Query("""SELECT * FROM articles
        WHERE id = :protectedReadingId OR publishedAtEpochMillis >= :cutoffEpochMillis
        ORDER BY feedRank ASC, publishedAtEpochMillis DESC, id DESC""")
    fun feedArticles(
        protectedReadingId: String? = null,
        cutoffEpochMillis: Long = System.currentTimeMillis() - 48L * 60 * 60 * 1000,
    ): Flow<List<ArticleEntity>>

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

    /** Preserve the bookmark/source while removing the withdrawn generated claims. */
    @Query("""UPDATE articles SET headline = 'Brief temporarily unavailable pending editorial review',
        summary = 'This brief is under editorial review. The previously cached summary is unavailable. You can open the original publisher report using its source link.',
        summaryOrigin = 'editorial_withdrawn', lede = NULL, whyItMatters = NULL,
        takeaways = '', quizPrompt = NULL, quizOptions = '', quizAnswerIndex = NULL
        WHERE id IN (:ids) AND summaryOrigin IS NOT 'editorial_withdrawn'""")
    suspend fun markEditorialWithdrawals(ids: List<String>)

    @Query("UPDATE articles SET isRead = 1 WHERE id = :articleId")
    suspend fun markRead(articleId: String)

    @Query("UPDATE articles SET isRead = 1 WHERE id IN (:ids)")
    suspend fun markReadIds(ids: List<String>)

    @Query("SELECT id FROM articles")
    suspend fun getAllArticleIds(): List<String>

    @Query("SELECT id FROM articles WHERE isRead = 1")
    suspend fun getReadArticleIds(): List<String>

    /** Keep Videos-hub cache when Trending/category refresh wipes unsaved image cards. */
    @Query("SELECT id FROM articles WHERE mediaType = 'video'")
    suspend fun getVideoArticleIds(): List<String>

    /** Drop unsaved video rows so Videos refresh can replace entertainment filler. */
    @Query("DELETE FROM articles WHERE mediaType = 'video' AND isSaved = 0 AND id NOT IN (:keepIds)")
    suspend fun deleteUnsavedVideosExcept(keepIds: List<String>)

    @Query("DELETE FROM articles WHERE mediaType = 'video' AND isSaved = 0")
    suspend fun deleteAllUnsavedVideos()

    @Query("DELETE FROM articles WHERE isSaved = 0")
    suspend fun deleteAllUnsavedArticles()

    @Query("DELETE FROM articles WHERE isSaved = 0 AND id NOT IN (:keepIds)")
    suspend fun deleteAllUnsavedArticlesExcept(keepIds: List<String>)

    @Query("DELETE FROM articles WHERE isSaved = 0 AND category IN (:categories)")
    suspend fun deleteUnsavedInCategories(categories: List<String>)

    @Query(
        "DELETE FROM articles WHERE isSaved = 0 AND category IN (:categories) " +
            "AND id NOT IN (:keepIds)",
    )
    suspend fun deleteUnsavedInCategoriesExcept(categories: List<String>, keepIds: List<String>)

    @Query("DELETE FROM articles WHERE isSaved = 0 AND publishedAtEpochMillis < :cutoffMillis")
    suspend fun deleteStaleUnsavedArticles(cutoffMillis: Long)

    @Query("SELECT COALESCE(MAX(feedRank), -1) FROM articles")
    suspend fun maxFeedRank(): Int

    @Transaction
    suspend fun appendFeedArticles(remoteArticles: List<ArticleEntity>) {
        mergeRemoteArticles(remoteArticles)
    }

    @Transaction
    suspend fun syncFeedFromRemote(remoteArticles: List<ArticleEntity>, staleCutoffMillis: Long) {
        deleteStaleUnsavedArticles(staleCutoffMillis)
        mergeRemoteArticles(remoteArticles)
    }

    /**
     * Pull-to-refresh: drop unsaved cache (optionally scoped to hub categories), then upsert.
     * [keepArticleIds] survive the wipe (notification deep-link / open article).
     */
    @Transaction
    suspend fun replaceVideosFromRemote(
        remoteArticles: List<ArticleEntity>,
        keepArticleIds: Collection<String> = emptyList(),
    ) {
        val keepIds = keepArticleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (keepIds.isEmpty()) {
            deleteAllUnsavedVideos()
        } else {
            deleteUnsavedVideosExcept(keepIds)
        }
        mergeRemoteArticles(remoteArticles, preserveFeedRank = false)
    }

    @Transaction
    suspend fun replaceFeedFromRemote(
        remoteArticles: List<ArticleEntity>,
        categoryNames: List<String>,
        keepArticleIds: Collection<String> = emptyList(),
    ) {
        val keepIds = keepArticleIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (categoryNames.isEmpty()) {
            if (keepIds.isEmpty()) {
                deleteAllUnsavedArticles()
            } else {
                deleteAllUnsavedArticlesExcept(keepIds)
            }
        } else if (keepIds.isEmpty()) {
            deleteUnsavedInCategories(categoryNames)
        } else {
            deleteUnsavedInCategoriesExcept(categoryNames, keepIds)
        }
        mergeRemoteArticles(remoteArticles, preserveFeedRank = false)
    }

    @Transaction
    suspend fun mergeRemoteArticles(
        remoteArticles: List<ArticleEntity>,
        preserveFeedRank: Boolean = true,
    ) {
        val existingById = articlesById(remoteArticles.map { it.id }).associateBy { it.id }
        upsertArticles(
            remoteArticles.map { article ->
                val existing = existingById[article.id]
                if (existing == null) {
                    article
                } else {
                    article.copy(
                        isSaved = existing.isSaved,
                        isRead = existing.isRead,
                        feedRank = if (preserveFeedRank) existing.feedRank else article.feedRank,
                    )
                }
            },
        )
    }
}

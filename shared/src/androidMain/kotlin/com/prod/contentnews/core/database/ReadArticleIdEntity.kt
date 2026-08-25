package com.prod.contentnews.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Durable read history that survives [ArticleDao.replaceFeedFromRemote] wiping
 * unsaved article rows (and their isRead flags).
 */
@Entity(tableName = "read_article_ids")
data class ReadArticleIdEntity(
    @PrimaryKey val id: String,
    val readAtEpochMillis: Long,
)

@Dao
interface ReadArticleIdDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReadArticleIdEntity)

    @Query("SELECT id FROM read_article_ids")
    suspend fun getAllIds(): List<String>

    @Query("SELECT COUNT(*) FROM read_article_ids")
    suspend fun count(): Int

    @Query(
        """
        DELETE FROM read_article_ids WHERE id IN (
            SELECT id FROM read_article_ids
            ORDER BY readAtEpochMillis ASC
            LIMIT :limit
        )
        """,
    )
    suspend fun deleteOldest(limit: Int)
}

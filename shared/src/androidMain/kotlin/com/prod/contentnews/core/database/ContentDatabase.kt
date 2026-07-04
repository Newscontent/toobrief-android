package com.prod.contentnews.core.database

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.prod.contentnews.core.model.NewsCategory

@Database(
    entities = [ArticleEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(NewsTypeConverters::class)
abstract class ContentDatabase : RoomDatabase() {
    abstract fun articleDao(): ArticleDao
}

/**
 * Migration 1 → 2: no schema changes — adds support for the publisher autocomplete
 * projection query. All existing data is preserved.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // No schema changes — version bump only to clear destructive migration flag.
    }
}

class NewsTypeConverters {
    @TypeConverter
    fun categoryToString(category: NewsCategory): String = category.name

    @TypeConverter
    fun stringToCategory(value: String): NewsCategory =
        value.toCategoryOrFallback()
}

private fun String.toCategoryOrFallback(): NewsCategory =
    runCatching { NewsCategory.valueOf(this) }.getOrElse {
        when (trim().lowercase()) {
            "ai", "artificial intelligence" -> NewsCategory.ArtificialIntelligence
            "ml", "machine learning" -> NewsCategory.MachineLearning
            "tech" -> NewsCategory.Technology
            "govt", "government", "schemes" -> NewsCategory.GovernmentSchemes
            "jobs" -> NewsCategory.Jobs
            "local jobs" -> NewsCategory.LocalJobs
            "sports" -> NewsCategory.Sports
            "movies", "hollywood" -> NewsCategory.Entertainment
            "bollywood" -> NewsCategory.Bollywood
            else -> NewsCategory.Technology
        }
    }

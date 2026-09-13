package com.prod.contentnews.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.prod.contentnews.core.model.NewsCategory

@Database(
    entities = [ArticleEntity::class, ReadArticleIdEntity::class],
    version = 11,
    exportSchema = true,
)
@TypeConverters(NewsTypeConverters::class)
abstract class ContentDatabase : RoomDatabase() {
    abstract fun articleDao(): ArticleDao
    abstract fun readArticleIdDao(): ReadArticleIdDao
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

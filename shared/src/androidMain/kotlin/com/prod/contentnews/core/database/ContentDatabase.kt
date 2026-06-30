package com.prod.contentnews.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.prod.contentnews.core.model.NewsCategory

@Database(
    entities = [ArticleEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(NewsTypeConverters::class)
abstract class ContentDatabase : RoomDatabase() {
    abstract fun articleDao(): ArticleDao
}

class NewsTypeConverters {
    @TypeConverter
    fun categoryToString(category: NewsCategory): String = category.name

    @TypeConverter
    fun stringToCategory(value: String): NewsCategory = NewsCategory.valueOf(value)
}

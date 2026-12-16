package com.openforum.reader.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ForumSiteEntity::class,
        SubscribedBoardEntity::class,
        KeywordRuleEntity::class,
        BookmarkEntity::class,
        ReadHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun siteDao(): ForumSiteDao
    abstract fun subscribedBoardDao(): SubscribedBoardDao
    abstract fun keywordRuleDao(): KeywordRuleDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun readHistoryDao(): ReadHistoryDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "open_forum_reader.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}

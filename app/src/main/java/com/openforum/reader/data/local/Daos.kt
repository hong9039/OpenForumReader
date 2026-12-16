package com.openforum.reader.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ForumSiteDao {
    @Query("SELECT * FROM forum_sites ORDER BY createdAt ASC")
    fun observeSites(): Flow<List<ForumSiteEntity>>

    @Query("SELECT * FROM forum_sites ORDER BY createdAt ASC")
    suspend fun getAllSites(): List<ForumSiteEntity>

    @Query("SELECT * FROM forum_sites WHERE id = :siteId")
    suspend fun getSiteById(siteId: Long): ForumSiteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(site: ForumSiteEntity): Long

    @Update
    suspend fun update(site: ForumSiteEntity)

    @Query("DELETE FROM forum_sites WHERE id = :siteId")
    suspend fun deleteById(siteId: Long)
}

@Dao
interface SubscribedBoardDao {
    @Query("SELECT * FROM subscribed_boards WHERE includeInTimeline = 1 ORDER BY updatedAt DESC")
    fun observeTimelineBoards(): Flow<List<SubscribedBoardEntity>>

    @Query("SELECT * FROM subscribed_boards WHERE includeInTimeline = 1")
    suspend fun getTimelineBoards(): List<SubscribedBoardEntity>

    @Query("SELECT * FROM subscribed_boards WHERE siteId = :siteId")
    fun observeBoardsForSite(siteId: Long): Flow<List<SubscribedBoardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(board: SubscribedBoardEntity)

    @Query("DELETE FROM subscribed_boards WHERE siteId = :siteId AND fid = :fid")
    suspend fun delete(siteId: Long, fid: String)

    @Query("DELETE FROM subscribed_boards WHERE siteId = :siteId")
    suspend fun deleteAllForSite(siteId: Long)
}

@Dao
interface KeywordRuleDao {
    @Query("SELECT * FROM keyword_rules ORDER BY createdAt DESC")
    fun observeRules(): Flow<List<KeywordRuleEntity>>

    @Query("SELECT * FROM keyword_rules ORDER BY createdAt DESC")
    suspend fun getAllRules(): List<KeywordRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: KeywordRuleEntity): Long

    @Query("DELETE FROM keyword_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE type = :type ORDER BY hasNewReplies DESC, updatedAt DESC")
    fun observeByType(type: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE type = :type")
    suspend fun getByType(type: String): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAll(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE siteId = :siteId AND tid = :tid AND type = :type")
    suspend fun find(siteId: Long, tid: String, type: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE siteId = :siteId AND tid = :tid AND type = :type")
    suspend fun delete(siteId: Long, tid: String, type: String)

    @Query("DELETE FROM bookmarks WHERE siteId = :siteId")
    suspend fun deleteAllForSite(siteId: Long)
}

@Dao
interface ReadHistoryDao {
    @Query("SELECT * FROM read_history")
    fun observeAll(): Flow<List<ReadHistoryEntity>>

    @Query("SELECT * FROM read_history")
    suspend fun getAll(): List<ReadHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ReadHistoryEntity)

    @Query("DELETE FROM read_history WHERE siteId = :siteId AND tid = :tid")
    suspend fun delete(siteId: Long, tid: String)
}

@Dao
interface FollowedAuthorDao {
    @Query("SELECT * FROM followed_authors ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<FollowedAuthorEntity>>

    @Query("SELECT * FROM followed_authors")
    suspend fun getAll(): List<FollowedAuthorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(author: FollowedAuthorEntity)

    @Query("DELETE FROM followed_authors WHERE siteId = :siteId AND authorName = :authorName")
    suspend fun delete(siteId: Long, authorName: String)
}

@Dao
interface ReadingStatDao {
    @Query("SELECT * FROM reading_stats ORDER BY dateKey DESC LIMIT 7")
    fun observeRecent7Days(): Flow<List<ReadingStatEntity>>

    @Query("SELECT * FROM reading_stats WHERE dateKey = :dateKey")
    suspend fun getByDate(dateKey: String): ReadingStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: ReadingStatEntity)
}

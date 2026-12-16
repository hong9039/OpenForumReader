package com.openforum.reader.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "forum_sites")
data class ForumSiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val engine: String = "DISCUZ_X", // DISCUZ_X, DISCUZ_CLASSIC, NGA
    val username: String = "",
    val uid: String = "",
    val isLoggedIn: Boolean = false,
    val customCookie: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subscribed_boards",
    primaryKeys = ["siteId", "fid"]
)
data class SubscribedBoardEntity(
    val siteId: Long,
    val fid: String,
    val boardName: String,
    val includeInTimeline: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "keyword_rules")
data class KeywordRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyword: String,
    /**
     * false = 关注关键词（仅展示/优先匹配）, true = 屏蔽关键词（过滤掉匹配帖子）
     */
    val isExclude: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 本地「待续 / 稍后阅读」与「收藏」表，完全本地存储，无数量上限。
 */
@Entity(
    tableName = "bookmarks",
    primaryKeys = ["siteId", "tid", "type"],
    indices = [Index(value = ["type", "updatedAt"])]
)
data class BookmarkEntity(
    val siteId: Long,
    val siteName: String,
    val fid: String,
    val boardName: String,
    val tid: String,
    val subject: String,
    val author: String,
    val type: String, // "CONTINUE" or "FAVORITE"
    val lastReadPage: Int = 1,
    val lastReadReplyCount: Int = 0,
    val latestReplyCount: Int = 0,
    val hasNewReplies: Boolean = false,
    val savedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "read_history",
    primaryKeys = ["siteId", "tid"]
)
data class ReadHistoryEntity(
    val siteId: Long,
    val tid: String,
    val lastReplyCount: Int = 0,
    val readAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "followed_authors",
    primaryKeys = ["siteId", "authorName"]
)
data class FollowedAuthorEntity(
    val siteId: Long,
    val siteName: String,
    val authorName: String,
    val authorId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reading_stats")
data class ReadingStatEntity(
    @PrimaryKey val dateKey: String, // yyyy-MM-dd
    val threadsRead: Int = 0
)

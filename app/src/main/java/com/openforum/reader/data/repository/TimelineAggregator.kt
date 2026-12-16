package com.openforum.reader.data.repository

import com.openforum.reader.data.local.BookmarkEntity
import com.openforum.reader.data.local.FollowedAuthorEntity
import com.openforum.reader.data.local.KeywordRuleEntity
import com.openforum.reader.data.local.ReadHistoryEntity
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ThreadSummary

/**
 * 纯函数聚合引擎：
 * - 合并来自多个站点和板块的帖子并去重
 * - 应用关注关键词（include）、屏蔽关键词（exclude）与关注作者混合/过滤
 * - 注入本地已读、待续、收藏与关注作者标记
 * - 按最新回复时间倒序排列
 */
object TimelineAggregator {

    fun aggregate(
        sourceLists: List<List<ThreadSummary>>,
        keywordRules: List<KeywordRuleEntity>,
        readHistory: List<ReadHistoryEntity>,
        bookmarks: List<BookmarkEntity>,
        followedAuthors: List<FollowedAuthorEntity> = emptyList(),
        onlyFollowedAuthors: Boolean = false,
        searchQuery: String = ""
    ): List<ThreadSummary> {
        val readKeys = readHistory.map { it.siteId to it.tid }.toSet()
        val continueKeys = bookmarks
            .filter { it.type == BookmarkType.CONTINUE.name }
            .map { it.siteId to it.tid }
            .toSet()
        val favoriteKeys = bookmarks
            .filter { it.type == BookmarkType.FAVORITE.name }
            .map { it.siteId to it.tid }
            .toSet()
        val followedKeys = followedAuthors
            .map { it.siteId to it.authorName.trim().lowercase() }
            .toSet()

        val includeKeywords = keywordRules
            .filter { !it.isExclude && it.keyword.isNotBlank() }
            .map { it.keyword.trim().lowercase() }
        val excludeKeywords = keywordRules
            .filter { it.isExclude && it.keyword.isNotBlank() }
            .map { it.keyword.trim().lowercase() }
        val query = searchQuery.trim().lowercase()

        val deduped = LinkedHashMap<Pair<Long, String>, ThreadSummary>()
        sourceLists.flatten().forEach { thread ->
            val key = thread.siteId to thread.tid
            val existing = deduped[key]
            if (existing == null || thread.lastPostTimestamp > existing.lastPostTimestamp) {
                deduped[key] = thread
            }
        }

        return deduped.values
            .map { thread ->
                val key = thread.siteId to thread.tid
                val isFollowed = (thread.siteId to thread.author.trim().lowercase()) in followedKeys
                thread.copy(
                    isRead = key in readKeys,
                    isContinue = key in continueKeys,
                    isFavorite = key in favoriteKeys,
                    isFollowedAuthor = isFollowed
                )
            }
            .filter { thread ->
                if (onlyFollowedAuthors && !thread.isFollowedAuthor) return@filter false

                val searchable = "${thread.subject} ${thread.author} ${thread.boardName} ${thread.siteName}".lowercase()
                val excluded = excludeKeywords.any { kw -> searchable.contains(kw) }
                if (excluded) return@filter false

                // 若命中关注作者，即便设置了关键词关注也放行（Re:Mix 混合流）
                val matchesInclude = includeKeywords.isEmpty() ||
                    thread.isFollowedAuthor ||
                    includeKeywords.any { kw -> searchable.contains(kw) }
                if (!matchesInclude) return@filter false

                query.isEmpty() || searchable.contains(query)
            }
            .sortedByDescending { it.lastPostTimestamp }
    }

    fun evaluateContinueUpdate(
        bookmark: BookmarkEntity,
        latestReplyCount: Int,
        now: Long = System.currentTimeMillis()
    ): BookmarkEntity {
        val hasNew = latestReplyCount > bookmark.lastReadReplyCount
        return bookmark.copy(
            latestReplyCount = maxOf(latestReplyCount, bookmark.latestReplyCount),
            hasNewReplies = hasNew,
            updatedAt = if (hasNew) now else bookmark.updatedAt
        )
    }
}

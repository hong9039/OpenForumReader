package com.openforum.reader.data.repository

import com.openforum.reader.data.local.BookmarkEntity
import com.openforum.reader.data.local.KeywordRuleEntity
import com.openforum.reader.data.local.ReadHistoryEntity
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ThreadSummary

/**
 * 纯函数聚合引擎：
 * - 合并来自多个 Discuz! X 站点和板块的帖子并去重
 * - 应用关注关键词（include）与屏蔽关键词（exclude）过滤
 * - 注入本地已读、待续与收藏标记
 * - 按最新回复时间倒序排列
 */
object TimelineAggregator {

    fun aggregate(
        sourceLists: List<List<ThreadSummary>>,
        keywordRules: List<KeywordRuleEntity>,
        readHistory: List<ReadHistoryEntity>,
        bookmarks: List<BookmarkEntity>,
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
            .filter { thread ->
                val searchable = "${thread.subject} ${thread.author} ${thread.boardName} ${thread.siteName}".lowercase()
                val excluded = excludeKeywords.any { kw -> searchable.contains(kw) }
                if (excluded) return@filter false

                val matchesInclude = includeKeywords.isEmpty() ||
                    includeKeywords.any { kw -> searchable.contains(kw) }
                if (!matchesInclude) return@filter false

                query.isEmpty() || searchable.contains(query)
            }
            .map { thread ->
                val key = thread.siteId to thread.tid
                thread.copy(
                    isRead = key in readKeys,
                    isContinue = key in continueKeys,
                    isFavorite = key in favoriteKeys
                )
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

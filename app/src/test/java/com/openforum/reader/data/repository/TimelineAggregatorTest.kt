package com.openforum.reader.data.repository

import com.openforum.reader.data.local.BookmarkEntity
import com.openforum.reader.data.local.FollowedAuthorEntity
import com.openforum.reader.data.local.KeywordRuleEntity
import com.openforum.reader.data.local.ReadHistoryEntity
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ThreadSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineAggregatorTest {

    private fun thread(
        siteId: Long,
        tid: String,
        subject: String,
        ts: Long
    ) = ThreadSummary(
        siteId = siteId,
        siteName = "Site$siteId",
        fid = "1",
        boardName = "Board",
        tid = tid,
        subject = subject,
        author = "user",
        authorId = "1",
        replies = 5,
        views = 100,
        lastPostTimeText = "刚刚",
        lastPostTimestamp = ts
    )

    @Test
    fun aggregate_mergesDeduplicatesFiltersAndAnnotates() {
        val listA = listOf(
            thread(1L, "100", "Kotlin Compose 教程", 2000L),
            thread(1L, "101", "广告推广贴", 3000L)
        )
        val listB = listOf(
            thread(1L, "100", "Kotlin Compose 教程", 2500L), // 更新时间戳的重复帖
            thread(2L, "200", "Kotlin 协程实战", 1500L)
        )

        val rules = listOf(
            KeywordRuleEntity(id = 1, keyword = "Kotlin", isExclude = false),
            KeywordRuleEntity(id = 2, keyword = "广告", isExclude = true)
        )
        val readHistory = listOf(ReadHistoryEntity(siteId = 1L, tid = "100", lastReplyCount = 5))
        val bookmarks = listOf(
            BookmarkEntity(
                siteId = 2L,
                siteName = "Site2",
                fid = "1",
                boardName = "Board",
                tid = "200",
                subject = "Kotlin 协程实战",
                author = "user",
                type = BookmarkType.CONTINUE.name
            )
        )

        val result = TimelineAggregator.aggregate(
            sourceLists = listOf(listA, listB),
            keywordRules = rules,
            readHistory = readHistory,
            bookmarks = bookmarks
        )

        assertEquals(2, result.size)
        assertEquals("100", result[0].tid)
        assertEquals(2500L, result[0].lastPostTimestamp)
        assertTrue(result[0].isRead)
        assertFalse(result[0].isContinue)

        assertEquals("200", result[1].tid)
        assertFalse(result[1].isRead)
        assertTrue(result[1].isContinue)
    }

    @Test
    fun evaluateContinueUpdate_flagsNewReplies() {
        val bookmark = BookmarkEntity(
            siteId = 1L,
            siteName = "Site1",
            fid = "2",
            boardName = "Dev",
            tid = "300",
            subject = "长文连载",
            author = "writer",
            type = BookmarkType.CONTINUE.name,
            lastReadPage = 2,
            lastReadReplyCount = 30,
            latestReplyCount = 30,
            hasNewReplies = false
        )

        val updated = TimelineAggregator.evaluateContinueUpdate(bookmark, latestReplyCount = 37, now = 9999L)
        assertTrue(updated.hasNewReplies)
        assertEquals(37, updated.latestReplyCount)
        assertEquals(9999L, updated.updatedAt)
    }

    @Test
    fun aggregate_supportsFollowedAuthorsMixAndFilter() {
        val t1 = thread(1L, "500", "日常分享", 3000L).copy(author = "favorite_op")
        val t2 = thread(1L, "501", "路人帖子", 4000L).copy(author = "stranger")

        val followed = listOf(FollowedAuthorEntity(siteId = 1L, siteName = "Site1", authorName = "favorite_op"))

        val onlyFollowed = TimelineAggregator.aggregate(
            sourceLists = listOf(listOf(t1, t2)),
            keywordRules = emptyList(),
            readHistory = emptyList(),
            bookmarks = emptyList(),
            followedAuthors = followed,
            onlyFollowedAuthors = true
        )

        assertEquals(1, onlyFollowed.size)
        assertEquals("500", onlyFollowed[0].tid)
        assertTrue(onlyFollowed[0].isFollowedAuthor)
    }
}

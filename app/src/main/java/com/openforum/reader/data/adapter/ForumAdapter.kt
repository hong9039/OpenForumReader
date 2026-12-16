package com.openforum.reader.data.adapter

import com.openforum.reader.domain.model.ActionResult
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.ForumNotification
import com.openforum.reader.domain.model.LoginResult
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadSummary

/**
 * 统一多论坛引擎适配接口：
 * - DISCUZ_X (Stage1st 等)
 * - DISCUZ_CLASSIC (4d4y / HiPDA 等)
 * - NGA (NGA 玩家社区)
 */
interface ForumAdapter {
    suspend fun fetchForumIndex(siteId: Long, baseUrl: String): List<ForumCategory>

    suspend fun fetchForumThreads(
        siteId: Long,
        siteName: String,
        baseUrl: String,
        fid: String,
        boardName: String,
        page: Int = 1
    ): Pair<String, List<ThreadSummary>>

    suspend fun fetchThreadDetail(
        siteId: Long,
        baseUrl: String,
        fid: String,
        tid: String,
        page: Int = 1
    ): ThreadDetail

    suspend fun loginWithPassword(
        baseUrl: String,
        username: String,
        password: String
    ): LoginResult

    suspend fun verifyCookieLogin(baseUrl: String, rawCookie: String): LoginResult

    suspend fun createThread(
        baseUrl: String,
        fid: String,
        subject: String,
        message: String,
        formHash: String
    ): ActionResult

    suspend fun sendReply(
        baseUrl: String,
        fid: String,
        tid: String,
        message: String,
        formHash: String,
        quotePid: String? = null
    ): ActionResult

    fun loginPageUrl(baseUrl: String): String

    suspend fun fetchNotifications(siteId: Long, siteName: String, baseUrl: String): List<ForumNotification> =
        emptyList()
}

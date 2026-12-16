package com.openforum.reader.data.repository

import com.openforum.reader.data.adapter.ForumAdapterRouter
import com.openforum.reader.data.local.AppDatabase
import com.openforum.reader.data.local.BackupManager
import com.openforum.reader.data.local.BookmarkEntity
import com.openforum.reader.data.local.FollowedAuthorEntity
import com.openforum.reader.data.local.ForumSiteEntity
import com.openforum.reader.data.local.KeywordRuleEntity
import com.openforum.reader.data.local.ReadHistoryEntity
import com.openforum.reader.data.local.ReadingStatEntity
import com.openforum.reader.data.local.SubscribedBoardEntity
import com.openforum.reader.domain.model.ActionResult
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.ForumEngine
import com.openforum.reader.domain.model.ForumNotification
import com.openforum.reader.domain.model.LoginResult
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ForumRepository(
    private val db: AppDatabase,
    private val router: ForumAdapterRouter
) {
    fun observeSites(): Flow<List<ForumSiteEntity>> = db.siteDao().observeSites()

    fun observeTimelineBoards(): Flow<List<SubscribedBoardEntity>> =
        db.subscribedBoardDao().observeTimelineBoards()

    fun observeBoardsForSite(siteId: Long): Flow<List<SubscribedBoardEntity>> =
        db.subscribedBoardDao().observeBoardsForSite(siteId)

    fun observeKeywordRules(): Flow<List<KeywordRuleEntity>> =
        db.keywordRuleDao().observeRules()

    fun observeBookmarks(type: BookmarkType): Flow<List<BookmarkEntity>> =
        db.bookmarkDao().observeByType(type.name)

    fun observeReadHistory(): Flow<List<ReadHistoryEntity>> =
        db.readHistoryDao().observeAll()

    fun observeFollowedAuthors(): Flow<List<FollowedAuthorEntity>> =
        db.followedAuthorDao().observeAll()

    fun observeRecentReadingStats(): Flow<List<ReadingStatEntity>> =
        db.readingStatDao().observeRecent7Days()

    suspend fun toggleFollowAuthor(siteId: Long, authorName: String, authorId: String = ""): Boolean {
        val cleaned = authorName.trim()
        if (cleaned.isEmpty()) return false
        val existing = db.followedAuthorDao().getAll().any {
            it.siteId == siteId && it.authorName.equals(cleaned, ignoreCase = true)
        }
        return if (existing) {
            db.followedAuthorDao().delete(siteId, cleaned)
            false
        } else {
            val siteName = db.siteDao().getSiteById(siteId)?.name ?: "论坛"
            db.followedAuthorDao().upsert(
                FollowedAuthorEntity(
                    siteId = siteId,
                    siteName = siteName,
                    authorName = cleaned,
                    authorId = authorId
                )
            )
            true
        }
    }

    suspend fun fetchAllNotifications(): List<ForumNotification> = coroutineScope {
        val loggedSites = db.siteDao().getAllSites().filter { it.isLoggedIn }
        loggedSites.map { site ->
            async {
                runCatching {
                    router.forEngine(site.engine).fetchNotifications(site.id, site.name, site.baseUrl)
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()
    }

    suspend fun exportBackupJson(): String = BackupManager.exportJson(db)

    suspend fun importBackupJson(rawJson: String): Int = BackupManager.importJson(db, rawJson)

    suspend fun seedDefaultSitesIfEmpty() {
        if (db.siteDao().getAllSites().isNotEmpty()) return
        val ngaId = addSite("NGA 玩家社区", "https://bbs.nga.cn", ForumEngine.NGA)
        val s1Id = addSite("Stage1st", "https://bbs.saraba1st.com/2b", ForumEngine.DISCUZ_X)
        val d4Id = addSite("4d4y (HiPDA)", "https://www.4d4y.com/forum", ForumEngine.DISCUZ_CLASSIC)

        // 默认订阅三个论坛的代表性综合板块到聚合时间线
        db.subscribedBoardDao().upsert(SubscribedBoardEntity(ngaId, "-7", "晴风村 / 杂谈", true))
        db.subscribedBoardDao().upsert(SubscribedBoardEntity(s1Id, "75", "外野", true))
        db.subscribedBoardDao().upsert(SubscribedBoardEntity(d4Id, "2", "Discovery", true))
    }

    fun getLoginPageUrl(site: ForumSiteEntity): String {
        return router.forEngine(site.engine).loginPageUrl(site.baseUrl)
    }

    suspend fun addSite(name: String, baseUrl: String, engine: ForumEngine = ForumEngine.DISCUZ_X): Long {
        val cleanedUrl = baseUrl.trim().trimEnd('/').let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
        }
        return db.siteDao().insert(
            ForumSiteEntity(
                name = name.trim(),
                baseUrl = cleanedUrl,
                engine = engine.name
            )
        )
    }

    suspend fun deleteSite(siteId: Long) {
        val site = db.siteDao().getSiteById(siteId)
        if (site != null) {
            router.clearSiteSession(site.baseUrl)
        }
        db.subscribedBoardDao().deleteAllForSite(siteId)
        db.bookmarkDao().deleteAllForSite(siteId)
        db.siteDao().deleteById(siteId)
    }

    suspend fun getSite(siteId: Long): ForumSiteEntity? = db.siteDao().getSiteById(siteId)

    suspend fun loginWithPassword(
        siteId: Long,
        username: String,
        password: String
    ): LoginResult {
        val site = db.siteDao().getSiteById(siteId)
            ?: return LoginResult(success = false, message = "站点不存在")
        val result = router.forEngine(site.engine).loginWithPassword(site.baseUrl, username, password)
        if (result.success) {
            db.siteDao().update(
                site.copy(
                    username = result.username.ifBlank { username },
                    uid = result.uid,
                    isLoggedIn = true
                )
            )
        }
        return result
    }

    suspend fun loginWithCookie(siteId: Long, rawCookie: String): LoginResult {
        val site = db.siteDao().getSiteById(siteId)
            ?: return LoginResult(success = false, message = "站点不存在")
        val result = router.forEngine(site.engine).verifyCookieLogin(site.baseUrl, rawCookie)
        if (result.success) {
            db.siteDao().update(
                site.copy(
                    username = result.username,
                    uid = result.uid,
                    isLoggedIn = true,
                    customCookie = rawCookie
                )
            )
        }
        return result
    }

    suspend fun logout(siteId: Long) {
        val site = db.siteDao().getSiteById(siteId) ?: return
        router.clearSiteSession(site.baseUrl)
        db.siteDao().update(
            site.copy(
                username = "",
                uid = "",
                isLoggedIn = false,
                customCookie = ""
            )
        )
    }

    suspend fun fetchForumIndex(siteId: Long): List<ForumCategory> {
        val site = db.siteDao().getSiteById(siteId) ?: error("站点不存在")
        return router.forEngine(site.engine).fetchForumIndex(site.id, site.baseUrl)
    }

    suspend fun toggleBoardSubscription(
        siteId: Long,
        fid: String,
        boardName: String,
        currentlySubscribed: Boolean
    ) {
        if (currentlySubscribed) {
            db.subscribedBoardDao().delete(siteId, fid)
        } else {
            db.subscribedBoardDao().upsert(
                SubscribedBoardEntity(
                    siteId = siteId,
                    fid = fid,
                    boardName = boardName,
                    includeInTimeline = true
                )
            )
        }
    }

    suspend fun addKeywordRule(keyword: String, isExclude: Boolean) {
        val cleaned = keyword.trim()
        if (cleaned.isNotEmpty()) {
            db.keywordRuleDao().insert(
                KeywordRuleEntity(keyword = cleaned, isExclude = isExclude)
            )
        }
    }

    suspend fun deleteKeywordRule(id: Long) {
        db.keywordRuleDao().deleteById(id)
    }

    suspend fun fetchBoardThreads(
        siteId: Long,
        fid: String,
        boardName: String,
        page: Int = 1
    ): Pair<String, List<ThreadSummary>> {
        val site = db.siteDao().getSiteById(siteId) ?: error("站点不存在")
        val (resolvedName, threads) = router.forEngine(site.engine).fetchForumThreads(
            siteId = site.id,
            siteName = site.name,
            baseUrl = site.baseUrl,
            fid = fid,
            boardName = boardName,
            page = page
        )
        val readHistory = db.readHistoryDao().getAll()
        val bookmarks = db.bookmarkDao().getAll()
        val enriched = TimelineAggregator.aggregate(
            sourceLists = listOf(threads),
            keywordRules = emptyList(),
            readHistory = readHistory,
            bookmarks = bookmarks
        )
        return resolvedName to enriched
    }

    /**
     * 并发抓取所有已加入聚合时间线的站点板块，按规则过滤、去重并排序。
     */
    suspend fun fetchAggregatedTimeline(
        searchQuery: String = "",
        onlyFollowedAuthors: Boolean = false
    ): Pair<List<ThreadSummary>, List<String>> =
        coroutineScope {
            val sites = db.siteDao().getAllSites().associateBy { it.id }
            val boards = db.subscribedBoardDao().getTimelineBoards()
            if (boards.isEmpty()) {
                return@coroutineScope emptyList<ThreadSummary>() to emptyList()
            }

            val errors = mutableListOf<String>()
            val fetchedLists = boards.map { sub ->
                async {
                    val site = sites[sub.siteId] ?: return@async emptyList()
                    runCatching {
                        router.forEngine(site.engine).fetchForumThreads(
                            siteId = site.id,
                            siteName = site.name,
                            baseUrl = site.baseUrl,
                            fid = sub.fid,
                            boardName = sub.boardName,
                            page = 1
                        ).second
                    }.getOrElse { err ->
                        synchronized(errors) {
                            errors.add("${site.name}/${sub.boardName}: ${err.message}")
                        }
                        emptyList()
                    }
                }
            }.awaitAll()

            val rules = db.keywordRuleDao().getAllRules()
            val readHistory = db.readHistoryDao().getAll()
            val bookmarks = db.bookmarkDao().getAll()
            val followedAuthors = db.followedAuthorDao().getAll()

            val merged = TimelineAggregator.aggregate(
                sourceLists = fetchedLists,
                keywordRules = rules,
                readHistory = readHistory,
                bookmarks = bookmarks,
                followedAuthors = followedAuthors,
                onlyFollowedAuthors = onlyFollowedAuthors,
                searchQuery = searchQuery
            )
            merged to errors
        }

    suspend fun fetchThreadDetail(
        siteId: Long,
        fid: String,
        tid: String,
        page: Int = 1,
        markReadOnOpen: Boolean = true
    ): ThreadDetail {
        val site = db.siteDao().getSiteById(siteId) ?: error("站点不存在")
        val detail = router.forEngine(site.engine).fetchThreadDetail(site.id, site.baseUrl, fid, tid, page)

        if (markReadOnOpen) {
            db.readHistoryDao().upsert(
                ReadHistoryEntity(
                    siteId = siteId,
                    tid = tid,
                    lastReplyCount = detail.totalReplies
                )
            )
        }

        // 记录今日阅读统计（用于首页 7 天阅读柱状图）
        if (page == 1) {
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val existingStat = db.readingStatDao().getByDate(todayKey)
            db.readingStatDao().upsert(
                ReadingStatEntity(
                    dateKey = todayKey,
                    threadsRead = (existingStat?.threadsRead ?: 0) + 1
                )
            )
        }

        // 若在「待续」列表中，同步更新已读页码与回复数，清除新回复提醒
        val continueItem = db.bookmarkDao().find(siteId, tid, BookmarkType.CONTINUE.name)
        if (continueItem != null) {
            db.bookmarkDao().upsert(
                continueItem.copy(
                    lastReadPage = maxOf(continueItem.lastReadPage, page),
                    lastReadReplyCount = maxOf(continueItem.lastReadReplyCount, detail.totalReplies),
                    latestReplyCount = maxOf(continueItem.latestReplyCount, detail.totalReplies),
                    hasNewReplies = false,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return detail
    }

    suspend fun toggleReadStatus(siteId: Long, tid: String, currentlyRead: Boolean, replies: Int = 0) {
        if (currentlyRead) {
            db.readHistoryDao().delete(siteId, tid)
        } else {
            db.readHistoryDao().upsert(ReadHistoryEntity(siteId = siteId, tid = tid, lastReplyCount = replies))
        }
    }

    /**
     * 切换本地「待续」或「收藏」（无任何数量限制）。
     */
    suspend fun toggleBookmark(
        siteId: Long,
        siteName: String,
        fid: String,
        boardName: String,
        tid: String,
        subject: String,
        author: String,
        replies: Int,
        page: Int = 1,
        type: BookmarkType
    ): Boolean {
        val existing = db.bookmarkDao().find(siteId, tid, type.name)
        return if (existing != null) {
            db.bookmarkDao().delete(siteId, tid, type.name)
            false
        } else {
            db.bookmarkDao().upsert(
                BookmarkEntity(
                    siteId = siteId,
                    siteName = siteName,
                    fid = fid,
                    boardName = boardName,
                    tid = tid,
                    subject = subject,
                    author = author,
                    type = type.name,
                    lastReadPage = page,
                    lastReadReplyCount = replies,
                    latestReplyCount = replies,
                    hasNewReplies = false
                )
            )
            true
        }
    }

    suspend fun removeBookmark(siteId: Long, tid: String, type: BookmarkType) {
        db.bookmarkDao().delete(siteId, tid, type.name)
    }

    /**
     * 并发检查所有本地「待续」帖子是否有新回复。
     */
    suspend fun checkContinueUpdates(): Int = coroutineScope {
        val sites = db.siteDao().getAllSites().associateBy { it.id }
        val items = db.bookmarkDao().getByType(BookmarkType.CONTINUE.name)
        var updatedCount = 0

        items.map { item ->
            async {
                val site = sites[item.siteId] ?: return@async
                runCatching {
                    val detail = router.forEngine(site.engine).fetchThreadDetail(
                        siteId = site.id,
                        baseUrl = site.baseUrl,
                        fid = item.fid,
                        tid = item.tid,
                        page = 1
                    )
                    val evaluated = TimelineAggregator.evaluateContinueUpdate(item, detail.totalReplies)
                    db.bookmarkDao().upsert(evaluated)
                    if (evaluated.hasNewReplies) {
                        synchronized(this@coroutineScope) { updatedCount++ }
                    }
                }
            }
        }.awaitAll()

        updatedCount
    }

    suspend fun createThread(
        siteId: Long,
        fid: String,
        subject: String,
        message: String
    ): ActionResult {
        val site = db.siteDao().getSiteById(siteId)
            ?: return ActionResult(false, "站点不存在")
        if (!site.isLoggedIn) {
            return ActionResult(false, "请先在「站点」页登录账号后再发帖")
        }
        return runCatching {
            router.forEngine(site.engine).createThread(site.baseUrl, fid, subject, message, "")
        }.getOrElse { ActionResult(false, "发帖异常：${it.message}") }
    }

    suspend fun sendReply(
        siteId: Long,
        fid: String,
        tid: String,
        message: String,
        formHash: String,
        quotePid: String? = null
    ): ActionResult {
        val site = db.siteDao().getSiteById(siteId)
            ?: return ActionResult(false, "站点不存在")
        if (!site.isLoggedIn) {
            return ActionResult(false, "请先在「站点」页登录账号后再回复")
        }
        return runCatching {
            router.forEngine(site.engine).sendReply(site.baseUrl, fid, tid, message, formHash, quotePid)
        }.getOrElse { ActionResult(false, "回复异常：${it.message}") }
    }
}

package com.openforum.reader.data.local

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val sites: List<BackupSite> = emptyList(),
    val boards: List<BackupBoard> = emptyList(),
    val keywords: List<BackupKeyword> = emptyList(),
    val followedAuthors: List<BackupAuthor> = emptyList(),
    val bookmarks: List<BackupBookmark> = emptyList()
)

@Serializable
data class BackupSite(val name: String, val baseUrl: String, val engine: String)

@Serializable
data class BackupBoard(val siteBaseUrl: String, val fid: String, val boardName: String)

@Serializable
data class BackupKeyword(val keyword: String, val isExclude: Boolean)

@Serializable
data class BackupAuthor(val siteBaseUrl: String, val siteName: String, val authorName: String, val authorId: String)

@Serializable
data class BackupBookmark(
    val siteBaseUrl: String,
    val siteName: String,
    val fid: String,
    val boardName: String,
    val tid: String,
    val subject: String,
    val author: String,
    val type: String,
    val lastReadPage: Int,
    val lastReadReplyCount: Int
)

object BackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportJson(db: AppDatabase): String {
        val sites = db.siteDao().getAllSites()
        val siteUrlById = sites.associate { it.id to it.baseUrl }
        val boards = db.subscribedBoardDao().getTimelineBoards()
        val keywords = db.keywordRuleDao().getAllRules()
        val authors = db.followedAuthorDao().getAll()
        val bookmarks = db.bookmarkDao().getAll()

        val payload = BackupPayload(
            sites = sites.map { BackupSite(it.name, it.baseUrl, it.engine) },
            boards = boards.mapNotNull { b ->
                val url = siteUrlById[b.siteId] ?: return@mapNotNull null
                BackupBoard(url, b.fid, b.boardName)
            },
            keywords = keywords.map { BackupKeyword(it.keyword, it.isExclude) },
            followedAuthors = authors.mapNotNull { a ->
                val url = siteUrlById[a.siteId] ?: return@mapNotNull null
                BackupAuthor(url, a.siteName, a.authorName, a.authorId)
            },
            bookmarks = bookmarks.mapNotNull { bm ->
                val url = siteUrlById[bm.siteId] ?: return@mapNotNull null
                BackupBookmark(
                    siteBaseUrl = url,
                    siteName = bm.siteName,
                    fid = bm.fid,
                    boardName = bm.boardName,
                    tid = bm.tid,
                    subject = bm.subject,
                    author = bm.author,
                    type = bm.type,
                    lastReadPage = bm.lastReadPage,
                    lastReadReplyCount = bm.lastReadReplyCount
                )
            }
        )
        return json.encodeToString(payload)
    }

    suspend fun importJson(db: AppDatabase, rawJson: String): Int {
        val payload = json.decodeFromString<BackupPayload>(rawJson)
        val existingByUrl = db.siteDao().getAllSites().associateBy { it.baseUrl }.toMutableMap()

        payload.sites.forEach { s ->
            if (!existingByUrl.containsKey(s.baseUrl)) {
                val id = db.siteDao().insert(ForumSiteEntity(name = s.name, baseUrl = s.baseUrl, engine = s.engine))
                existingByUrl[s.baseUrl] = ForumSiteEntity(id = id, name = s.name, baseUrl = s.baseUrl, engine = s.engine)
            }
        }

        payload.boards.forEach { b ->
            val site = existingByUrl[b.siteBaseUrl] ?: return@forEach
            db.subscribedBoardDao().upsert(SubscribedBoardEntity(site.id, b.fid, b.boardName, true))
        }

        payload.keywords.forEach { k ->
            db.keywordRuleDao().insert(KeywordRuleEntity(keyword = k.keyword, isExclude = k.isExclude))
        }

        payload.followedAuthors.forEach { a ->
            val site = existingByUrl[a.siteBaseUrl] ?: return@forEach
            db.followedAuthorDao().upsert(FollowedAuthorEntity(site.id, a.siteName, a.authorName, a.authorId))
        }

        payload.bookmarks.forEach { bm ->
            val site = existingByUrl[bm.siteBaseUrl] ?: return@forEach
            db.bookmarkDao().upsert(
                BookmarkEntity(
                    siteId = site.id,
                    siteName = bm.siteName,
                    fid = bm.fid,
                    boardName = bm.boardName,
                    tid = bm.tid,
                    subject = bm.subject,
                    author = bm.author,
                    type = bm.type,
                    lastReadPage = bm.lastReadPage,
                    lastReadReplyCount = bm.lastReadReplyCount,
                    latestReplyCount = bm.lastReadReplyCount
                )
            )
        }
        return payload.sites.size + payload.boards.size + payload.bookmarks.size
    }
}

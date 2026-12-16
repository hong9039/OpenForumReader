package com.openforum.reader.data.discuz

import com.openforum.reader.domain.model.ActionResult
import com.openforum.reader.domain.model.ForumBoard
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.ForumNotification
import com.openforum.reader.domain.model.LoginResult
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadPost
import com.openforum.reader.domain.model.ThreadSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Discuz! X 通用解析器：
 * 1. 优先解析标准 Discuz! X Mobile JSON API (api/mobile/index.php?version=4)
 * 2. 提供帖子正文 HTML 清洗与引用/图片提取
 * 3. 提供常见 Discuz! HTML 列表页兜底解析
 */
object DiscuzParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseForumIndex(siteId: Long, rawJson: String): List<ForumCategory> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val variables = root["Variables"]?.jsonObject ?: return emptyList()

        val forumMap = mutableMapOf<String, ForumBoard>()
        variables["forumlist"]?.jsonArray?.forEach { element ->
            val obj = element.jsonObject
            val fid = obj.str("fid")
            if (fid.isNotEmpty()) {
                forumMap[fid] = ForumBoard(
                    siteId = siteId,
                    fid = fid,
                    name = Jsoup.parse(obj.str("name")).text(),
                    description = Jsoup.parse(obj.str("description")).text(),
                    todayPosts = obj.int("todayposts"),
                    threadsCount = obj.int("threads")
                )
            }
        }

        val categories = mutableListOf<ForumCategory>()
        val catList = variables["catlist"]?.jsonArray
        if (catList != null && catList.isNotEmpty()) {
            catList.forEach { catElem ->
                val catObj = catElem.jsonObject
                val catId = catObj.str("fid")
                val catName = Jsoup.parse(catObj.str("name")).text()
                val fids = catObj["forums"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                val boards = fids.mapNotNull { forumMap[it] }
                if (boards.isNotEmpty()) {
                    categories.add(ForumCategory(catId = catId, name = catName, boards = boards))
                }
            }
        }

        if (categories.isEmpty() && forumMap.isNotEmpty()) {
            categories.add(
                ForumCategory(
                    catId = "0",
                    name = "全部板块",
                    boards = forumMap.values.toList()
                )
            )
        }
        return categories
    }

    fun parseForumDisplay(
        siteId: Long,
        siteName: String,
        fid: String,
        boardNameFallback: String,
        rawJson: String
    ): Pair<String, List<ThreadSummary>> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val variables = root["Variables"]?.jsonObject ?: return boardNameFallback to emptyList()
        val resolvedBoardName = variables["forum"]?.jsonObject?.str("name")
            ?.takeIf { it.isNotBlank() }
            ?.let { Jsoup.parse(it).text() }
            ?: boardNameFallback

        val list = variables["forum_threadlist"]?.jsonArray ?: return resolvedBoardName to emptyList()
        val threads = list.mapNotNull { elem ->
            val obj = elem.jsonObject
            val tid = obj.str("tid")
            if (tid.isEmpty()) return@mapNotNull null
            val lastPostRaw = obj.str("dbdateline").ifEmpty { obj.str("dblastpost") }
            val timestamp = lastPostRaw.toLongOrNull()?.times(1000L)
                ?: System.currentTimeMillis()
            ThreadSummary(
                siteId = siteId,
                siteName = siteName,
                fid = fid,
                boardName = resolvedBoardName,
                tid = tid,
                subject = Jsoup.parse(obj.str("subject")).text(),
                author = obj.str("author"),
                authorId = obj.str("authorid"),
                replies = obj.int("replies"),
                views = obj.int("views"),
                lastPostTimeText = Jsoup.parse(obj.str("lastpost").ifEmpty { obj.str("dateline") }).text(),
                lastPostTimestamp = timestamp
            )
        }
        return resolvedBoardName to threads
    }

    fun parseThreadDetail(
        siteId: Long,
        fid: String,
        tid: String,
        page: Int,
        rawJson: String,
        baseUrl: String
    ): ThreadDetail {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val variables = root["Variables"]?.jsonObject ?: error("Discuz API 响应缺少 Variables 字段")
        val threadObj = variables["thread"]?.jsonObject
        val subject = Jsoup.parse(threadObj?.str("subject").orEmpty()).text()
        val threadAuthor = threadObj?.str("author").orEmpty()
        val threadAuthorId = threadObj?.str("authorid").orEmpty()
        val totalReplies = threadObj?.int("replies") ?: 0
        val ppp = variables.int("ppp").takeIf { it > 0 } ?: 20
        val totalPages = ((totalReplies + 1) + ppp - 1) / ppp
        val formHash = variables.str("formhash")

        val posts = variables["postlist"]?.jsonArray?.mapIndexed { index, elem ->
            val obj = elem.jsonObject
            val rawHtml = obj.str("message")
            val parsed = parsePostHtml(rawHtml, baseUrl)
            val authorId = obj.str("authorid")
            val position = obj.int("number").takeIf { it > 0 } ?: ((page - 1) * ppp + index + 1)
            ThreadPost(
                pid = obj.str("pid"),
                author = obj.str("author"),
                authorId = authorId,
                position = position,
                dateline = Jsoup.parse(obj.str("dateline")).text(),
                rawHtml = rawHtml,
                cleanText = parsed.cleanText,
                quoteText = parsed.quoteText,
                imageUrls = parsed.imageUrls,
                isOriginalPoster = threadAuthorId.isNotEmpty() && authorId == threadAuthorId
            )
        } ?: emptyList()

        return ThreadDetail(
            siteId = siteId,
            fid = threadObj?.str("fid")?.ifEmpty { fid } ?: fid,
            tid = tid,
            subject = subject,
            author = threadAuthor,
            authorId = threadAuthorId,
            totalReplies = totalReplies,
            currentPage = page,
            totalPages = maxOf(1, totalPages),
            formHash = formHash,
            posts = posts
        )
    }

    fun parseLoginResult(rawJson: String): LoginResult {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val variables = root["Variables"]?.jsonObject
        val messageObj = root["Message"]?.jsonObject
        val messageVal = messageObj?.str("messageval").orEmpty()
        val messageStr = messageObj?.str("messagestr").orEmpty()
        val uid = variables?.str("member_uid").orEmpty()
        val username = variables?.str("member_username").orEmpty()
        val formHash = variables?.str("formhash").orEmpty()

        val isSuccess = (uid.isNotEmpty() && uid != "0") || messageVal.contains("login_succeed", ignoreCase = true)
        return LoginResult(
            success = isSuccess,
            uid = uid,
            username = username,
            formHash = formHash,
            message = messageStr.ifBlank { if (isSuccess) "登录成功" else "登录失败，请检查账号密码或使用 Cookie 登录" }
        )
    }

    fun parseActionResult(rawJson: String): ActionResult {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val messageObj = root["Message"]?.jsonObject
        val messageVal = messageObj?.str("messageval").orEmpty()
        val messageStr = messageObj?.str("messagestr").orEmpty()
        val variables = root["Variables"]?.jsonObject
        val createdTid = variables?.str("tid")?.takeIf { it.isNotEmpty() }

        val success = messageVal.contains("succeed", ignoreCase = true) ||
            messageVal.contains("post_newthread_succeed", ignoreCase = true) ||
            messageVal.contains("post_reply_succeed", ignoreCase = true) ||
            createdTid != null

        return ActionResult(
            success = success,
            message = messageStr.ifBlank { if (success) "操作成功" else "操作失败 ($messageVal)" },
            createdTid = createdTid
        )
    }

    fun parseFormHashFromProfile(rawJson: String): Triple<String, String, String> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val variables = root["Variables"]?.jsonObject
        val uid = variables?.str("member_uid").orEmpty()
        val username = variables?.str("member_username").orEmpty()
        val formHash = variables?.str("formhash").orEmpty()
        return Triple(uid, username, formHash)
    }

    data class ParsedPostContent(
        val cleanText: String,
        val quoteText: String?,
        val imageUrls: List<String>
    )

    fun parsePostHtml(rawHtml: String, baseUrl: String): ParsedPostContent {
        val doc = Jsoup.parseBodyFragment(rawHtml, baseUrl)
        val imageUrls = doc.select("img").mapNotNull { img ->
            val src = img.attr("file").ifBlank { img.attr("src") }.trim()
            when {
                src.isBlank() -> null
                src.startsWith("http://") || src.startsWith("https://") -> src
                src.startsWith("//") -> "https:$src"
                else -> "${baseUrl.trimEnd('/')}/${src.trimStart('/')}"
            }
        }.distinct()

        // 提取 Discuz! 引用块
        val quoteElement: Element? = doc.selectFirst("div.quote, blockquote")
        val quoteText = quoteElement?.text()?.trim()?.takeIf { it.isNotEmpty() }
        quoteElement?.remove()

        // 保留换行语义
        doc.select("br").after("\\n")
        doc.select("p, div, li").after("\\n")
        val cleanText = doc.text()
            .replace("\\n", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        return ParsedPostContent(
            cleanText = cleanText,
            quoteText = quoteText,
            imageUrls = imageUrls
        )
    }

    /**
     * HTML 兜底解析：针对未开启 api/mobile/index.php 的 Discuz! X 论坛列表页。
     */
    fun parseForumDisplayHtmlFallback(
        siteId: Long,
        siteName: String,
        fid: String,
        boardName: String,
        html: String
    ): List<ThreadSummary> {
        val doc = Jsoup.parse(html)
        val rows = doc.select("tbody[id^=normalthread_]")
        return rows.mapNotNull { tbody ->
            val tid = tbody.id().removePrefix("normalthread_")
            val titleLink = tbody.selectFirst("a.s.xst") ?: return@mapNotNull null
            val author = tbody.selectFirst("td.by cite a")?.text().orEmpty()
            val replies = tbody.selectFirst("td.num a")?.text()?.toIntOrNull() ?: 0
            val views = tbody.selectFirst("td.num em")?.text()?.toIntOrNull() ?: 0
            val lastPost = tbody.select("td.by em").lastOrNull()?.text().orEmpty()
            ThreadSummary(
                siteId = siteId,
                siteName = siteName,
                fid = fid,
                boardName = boardName,
                tid = tid,
                subject = titleLink.text().trim(),
                author = author,
                authorId = "",
                replies = replies,
                views = views,
                lastPostTimeText = lastPost,
                lastPostTimestamp = System.currentTimeMillis()
            )
        }
    }

    fun parseNotifications(
        siteId: Long,
        siteName: String,
        rawJson: String,
        isPm: Boolean
    ): List<ForumNotification> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val variables = root["Variables"]?.jsonObject ?: return emptyList()
        val list = variables["list"]?.jsonArray ?: return emptyList()
        return list.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val noteText = Jsoup.parse(obj.str("note").ifEmpty { obj.str("message") }).text().trim()
            if (noteText.isEmpty()) return@mapIndexedNotNull null
            val fromAuthor = obj.str("author").ifEmpty { obj.str("msgfrom") }
            val tid = obj.str("from_id").ifEmpty {
                Regex("tid=(\\d+)").find(obj.str("note"))?.groupValues?.get(1).orEmpty()
            }
            ForumNotification(
                id = "${siteId}_${if (isPm) "pm" else "note"}_${obj.str("id").ifEmpty { idx.toString() }}",
                siteId = siteId,
                siteName = siteName,
                title = if (isPm) "私信 · $fromAuthor" else "提醒 · ${fromAuthor.ifBlank { siteName }}",
                snippet = noteText,
                timeText = obj.str("dateline"),
                tid = tid,
                isPm = isPm
            )
        }
    }

    private fun JsonObject.str(key: String): String {
        val elem: JsonElement = this[key] ?: return ""
        return (elem as? JsonPrimitive)?.contentOrNull ?: ""
    }

    private fun JsonObject.int(key: String): Int {
        val elem: JsonElement = this[key] ?: return 0
        return (elem as? JsonPrimitive)?.intOrNull
            ?: (elem as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: 0
    }
}

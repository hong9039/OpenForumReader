package com.openforum.reader.data.nga

import com.openforum.reader.domain.model.ForumBoard
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadPost
import com.openforum.reader.domain.model.ThreadSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * NGA (`lite=js`) 纯函数解析器与 BBCode 清洗器。
 */
object NgaParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * 剥离 NGA `lite=js` 响应头 `window.script_muti_get_var_store=` 并清理控制字符。
     */
    fun stripJsWrapper(raw: String): String {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        if (start < 0) return "{}"
        return trimmed.substring(start)
            .replace("\t", " ")
    }

    fun defaultNgaCategories(siteId: Long): List<ForumCategory> = listOf(
        ForumCategory(
            catId = "nga_hot",
            name = "综合与热门",
            boards = listOf(
                ForumBoard(siteId, "-7", "晴风村 / 杂谈", "NGA 综合杂谈版面"),
                ForumBoard(siteId, "334", "硬件配置", "PC 硬件装机与数码讨论"),
                ForumBoard(siteId, "436", "消费电子", "手机、平板与电子产品"),
                ForumBoard(siteId, "414", "游戏综合讨论", "单机、主机与各平台游戏"),
                ForumBoard(siteId, "-447601", "二次元国家地理", "动画、漫画、轻小说讨论"),
                ForumBoard(siteId, "706", "大时代", "财经、职场与投资讨论")
            )
        ),
        ForumCategory(
            catId = "nga_games",
            name = "热门游戏版块",
            boards = listOf(
                ForumBoard(siteId, "7", "艾泽拉斯议事厅", "魔兽世界综合讨论"),
                ForumBoard(siteId, "650", "原神", "原神综合讨论"),
                ForumBoard(siteId, "708", "崩坏：星穹铁道", "星穹铁道讨论"),
                ForumBoard(siteId, "518", "英雄联盟", "LOL 综合与赛事"),
                ForumBoard(siteId, "321", "DOTA2", "DOTA2 综合与赛事"),
                ForumBoard(siteId, "540", "明日方舟", "明日方舟综合讨论")
            )
        )
    )

    fun parseThreadList(
        siteId: Long,
        siteName: String,
        fid: String,
        boardNameFallback: String,
        rawResponse: String
    ): Pair<String, List<ThreadSummary>> {
        val root = json.parseToJsonElement(stripJsWrapper(rawResponse)).jsonObject
        val data = root["data"]?.jsonObject ?: return boardNameFallback to emptyList()
        val resolvedName = data["__F"]?.jsonObject?.str("name")
            ?.takeIf { it.isNotBlank() }
            ?: boardNameFallback

        val tMap = data["__T"]?.jsonObject ?: return resolvedName to emptyList()
        val threads = tMap.values.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val tid = obj.str("tid")
            if (tid.isEmpty()) return@mapNotNull null
            val lastPostSec = obj.long("lastpost").takeIf { it > 0 } ?: obj.long("postdate")
            val tsMillis = if (lastPostSec > 0) lastPostSec * 1000L else System.currentTimeMillis()
            ThreadSummary(
                siteId = siteId,
                siteName = siteName,
                fid = obj.str("fid").ifEmpty { fid },
                boardName = resolvedName,
                tid = tid,
                subject = Jsoup.parse(obj.str("subject")).text(),
                author = obj.str("author"),
                authorId = obj.str("authorid"),
                replies = obj.int("replies"),
                views = 0,
                lastPostTimeText = formatTimestamp(tsMillis),
                lastPostTimestamp = tsMillis
            )
        }
        return resolvedName to threads
    }

    fun parseThreadDetail(
        siteId: Long,
        fid: String,
        tid: String,
        page: Int,
        rawResponse: String
    ): ThreadDetail {
        val root = json.parseToJsonElement(stripJsWrapper(rawResponse)).jsonObject
        val data = root["data"]?.jsonObject ?: error("NGA 响应格式异常或需要登录后查看")
        val threadObj = data["__T"]?.jsonObject
        val usersMap = data["__U"]?.jsonObject ?: JsonObject(emptyMap())
        val rows = data["__R"]?.jsonObject ?: JsonObject(emptyMap())

        val subject = Jsoup.parse(threadObj?.str("subject").orEmpty()).text()
        val opUid = threadObj?.str("authorid").orEmpty()
        val opName = resolveUsername(usersMap, opUid).ifBlank { threadObj?.str("author").orEmpty() }
        val totalReplies = threadObj?.int("replies") ?: 0
        val rowsPerPage = data.int("__R__ROWS_PAGE").takeIf { it > 0 } ?: 20
        val totalPages = maxOf(1, ((totalReplies + 1) + rowsPerPage - 1) / rowsPerPage)

        val posts = rows.entries
            .sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
            .mapNotNull { (_, elem) ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val authorId = obj.str("authorid")
                val authorName = resolveUsername(usersMap, authorId).ifBlank { "UID:$authorId" }
                val rawContent = obj.str("content")
                val parsed = parseNgaBbCode(rawContent)
                val lou = obj.int("lou")
                ThreadPost(
                    pid = obj.str("pid").ifEmpty { "0" },
                    author = authorName,
                    authorId = authorId,
                    position = lou,
                    dateline = obj.str("postdate"),
                    rawHtml = rawContent,
                    cleanText = parsed.cleanText,
                    quoteText = parsed.quoteText,
                    imageUrls = parsed.imageUrls,
                    isOriginalPoster = opUid.isNotEmpty() && authorId == opUid
                )
            }

        return ThreadDetail(
            siteId = siteId,
            fid = threadObj?.str("fid")?.ifEmpty { fid } ?: fid,
            tid = tid,
            subject = subject,
            author = opName,
            authorId = opUid,
            totalReplies = totalReplies,
            currentPage = page,
            totalPages = totalPages,
            formHash = "",
            posts = posts
        )
    }

    data class ParsedNgaContent(
        val cleanText: String,
        val quoteText: String?,
        val imageUrls: List<String>
    )

    fun parseNgaBbCode(raw: String): ParsedNgaContent {
        var text = raw.replace("<br/>", "\n").replace("<br>", "\n")

        // 提取 [img]...[/img]
        val imgRegex = Regex("\\[img](.*?)\\[/img]", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val images = imgRegex.findAll(text).map { match ->
            val src = match.groupValues[1].trim()
            when {
                src.startsWith("http://") || src.startsWith("https://") -> src
                src.startsWith("./") -> "https://img.nga.178.com/attachments/${src.removePrefix("./")}"
                else -> src
            }
        }.toList()
        text = text.replace(imgRegex, "[图片]")

        // 提取 [quote]...[/quote]
        val quoteRegex = Regex("\\[quote](.*?)\\[/quote]", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val quoteMatch = quoteRegex.find(text)
        val quoteText = quoteMatch?.groupValues?.get(1)
            ?.let { stripRemainingBbCode(it) }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (quoteMatch != null) {
            text = text.replaceFirst(quoteRegex, "")
        }

        val clean = stripRemainingBbCode(text)
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        return ParsedNgaContent(
            cleanText = clean,
            quoteText = quoteText,
            imageUrls = images
        )
    }

    private fun stripRemainingBbCode(input: String): String {
        val noTags = input
            .replace(Regex("\\[/?(b|i|u|del|color|size|align|collapse|url|pid|tid|uid|s:[^\\]]+)(=[^\\]]*)?]", RegexOption.IGNORE_CASE), "")
        return Jsoup.parse(noTags).text()
            .replace("\\n", "\n")
    }

    private fun resolveUsername(usersMap: JsonObject, uid: String): String {
        val userObj = usersMap[uid] as? JsonObject ?: return ""
        return userObj.str("username")
    }

    private fun formatTimestamp(millis: Long): String {
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        return fmt.format(Date(millis))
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

    private fun JsonObject.long(key: String): Long {
        val elem: JsonElement = this[key] ?: return 0L
        return (elem as? JsonPrimitive)?.longOrNull
            ?: (elem as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
            ?: 0L
    }
}

package com.openforum.reader.data.discuz

import com.openforum.reader.domain.model.ForumBoard
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadPost
import com.openforum.reader.domain.model.ThreadSummary
import org.jsoup.Jsoup

/**
 * 经典 Discuz! 7.x HTML 解析器（适配 4d4y / 原 HiPDA 等站点）。
 */
object DiscuzClassicParser {

    fun default4d4yCategories(siteId: Long): List<ForumCategory> = listOf(
        ForumCategory(
            catId = "4d4y_main",
            name = "4d4y 常用板块",
            boards = listOf(
                ForumBoard(siteId, "2", "Discovery", "综合讨论区"),
                ForumBoard(siteId, "6", "Buy & Sell", "二手交易区"),
                ForumBoard(siteId, "7", "Geek Talks", "极客与技术讨论"),
                ForumBoard(siteId, "59", "E-INK", "电纸书与阅读器"),
                ForumBoard(siteId, "5", "站务与公告", "论坛公告与反馈")
            )
        )
    )

    fun parseIndexHtml(siteId: Long, html: String): List<ForumCategory> {
        val doc = Jsoup.parse(html)
        val categories = mutableListOf<ForumCategory>()
        val links = doc.select("a[href*=forumdisplay.php?fid=]")
        val seen = mutableSetOf<String>()
        val boards = mutableListOf<ForumBoard>()

        links.forEach { link ->
            val href = link.attr("href")
            val fid = Regex("fid=(\\d+)").find(href)?.groupValues?.get(1) ?: return@forEach
            val name = link.text().trim()
            if (name.isNotEmpty() && seen.add(fid)) {
                boards.add(ForumBoard(siteId = siteId, fid = fid, name = name))
            }
        }

        if (boards.isNotEmpty()) {
            categories.add(ForumCategory(catId = "classic_all", name = "全部板块", boards = boards))
        }
        return categories.ifEmpty { default4d4yCategories(siteId) }
    }

    fun parseForumDisplayHtml(
        siteId: Long,
        siteName: String,
        fid: String,
        boardNameFallback: String,
        html: String
    ): Pair<String, List<ThreadSummary>> {
        val doc = Jsoup.parse(html)
        val resolvedName = doc.selectFirst("#nav a:last-of-type, h1 a, title")
            ?.text()
            ?.substringBefore(" - ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: boardNameFallback

        val rows = doc.select("tbody[id^=normalthread_]")
        val threads = rows.mapNotNull { tbody ->
            val tid = tbody.id().removePrefix("normalthread_")
            val titleLink = tbody.selectFirst("span[id^=thread_] a, a.s.xst") ?: return@mapNotNull null
            val author = tbody.selectFirst("td.author cite a, td.by cite a")?.text()?.trim().orEmpty()
            val replies = tbody.selectFirst("td.nums strong, td.num a")?.text()?.trim()?.toIntOrNull() ?: 0
            val views = tbody.selectFirst("td.nums em, td.num em")?.text()?.trim()?.toIntOrNull() ?: 0
            val lastPost = tbody.selectFirst("td.lastpost em a, td.lastpost em")?.text()?.trim().orEmpty()

            ThreadSummary(
                siteId = siteId,
                siteName = siteName,
                fid = fid,
                boardName = resolvedName,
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
        return resolvedName to threads
    }

    fun parseThreadDetailHtml(
        siteId: Long,
        fid: String,
        tid: String,
        page: Int,
        html: String,
        baseUrl: String
    ): ThreadDetail {
        val doc = Jsoup.parse(html, baseUrl)
        val subject = doc.selectFirst("h1, #threadtitle h1, title")
            ?.text()
            ?.substringBefore(" - ")
            ?.trim()
            .orEmpty()
        val formHash = doc.selectFirst("input[name=formhash]")?.attr("value").orEmpty()

        val postTables = doc.select("table[id^=pid]")
        var opAuthor = ""
        val posts = postTables.mapIndexed { idx, table ->
            val pid = table.id().removePrefix("pid")
            val author = table.selectFirst("td.postauthor .postinfo a, .authi a")?.text()?.trim().orEmpty()
            if (idx == 0 && page == 1) opAuthor = author
            val dateline = table.selectFirst("em[id^=authorposton]")?.text()?.removePrefix("发表于")?.trim().orEmpty()
            val posText = table.selectFirst("div.postinfo strong a em, .pi strong a em")?.text()?.trim()
            val position = posText?.toIntOrNull() ?: ((page - 1) * 50 + idx + 1)
            val contentElem = table.selectFirst("td.t_msgfont, div.t_msgfontfix")
            val rawHtml = contentElem?.html().orEmpty()
            val parsed = DiscuzParser.parsePostHtml(rawHtml, baseUrl)

            ThreadPost(
                pid = pid,
                author = author.ifBlank { "匿名" },
                authorId = "",
                position = position,
                dateline = dateline,
                rawHtml = rawHtml,
                cleanText = parsed.cleanText,
                quoteText = parsed.quoteText,
                imageUrls = parsed.imageUrls,
                isOriginalPoster = opAuthor.isNotEmpty() && author == opAuthor
            )
        }

        val pageLinks = doc.select("div.pages a")
        val maxPage = pageLinks.mapNotNull { it.text().trim().removePrefix("... ").toIntOrNull() }
            .maxOrNull()
            ?.coerceAtLeast(page)
            ?: page

        return ThreadDetail(
            siteId = siteId,
            fid = fid,
            tid = tid,
            subject = subject,
            author = opAuthor,
            authorId = "",
            totalReplies = maxOf(0, posts.size - 1),
            currentPage = page,
            totalPages = maxOf(1, maxPage),
            formHash = formHash,
            posts = posts
        )
    }

    fun extractLoggedInUsername(html: String): String {
        val doc = Jsoup.parse(html)
        return doc.selectFirst("#umenu cite a, #um strong a, cite a[href*=space.php]")
            ?.text()
            ?.trim()
            .orEmpty()
    }

    fun extractFormHash(html: String): String {
        val doc = Jsoup.parse(html)
        return doc.selectFirst("input[name=formhash]")?.attr("value")
            ?: Regex("formhash=([a-fA-F0-9]+)").find(html)?.groupValues?.get(1).orEmpty()
    }
}

package com.openforum.reader.data.discuz

import com.openforum.reader.data.adapter.ForumAdapter
import com.openforum.reader.domain.model.ActionResult
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.LoginResult
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

/**
 * 经典 Discuz! 7.x HTML 适配层（专为 4d4y / 原 HiPDA 等传统 Discuz! 论坛设计）。
 */
class DiscuzClassicAdapter(
    private val cookieJar: SiteCookieJar
) : ForumAdapter {

    private val gbk = Charset.forName("GB18030")

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun normalizeBaseUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
    }

    private suspend fun executeGet(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .get()
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val bytes = resp.body?.bytes() ?: ByteArray(0)
            val ct = resp.header("Content-Type")?.lowercase().orEmpty()
            val charset = if (ct.contains("utf-8")) Charsets.UTF_8 else gbk
            String(bytes, charset)
        }
    }

    override suspend fun fetchForumIndex(siteId: Long, baseUrl: String): List<ForumCategory> {
        val root = normalizeBaseUrl(baseUrl)
        return runCatching {
            val html = executeGet("$root/index.php")
            DiscuzClassicParser.parseIndexHtml(siteId, html)
        }.getOrElse {
            DiscuzClassicParser.default4d4yCategories(siteId)
        }
    }

    override suspend fun fetchForumThreads(
        siteId: Long,
        siteName: String,
        baseUrl: String,
        fid: String,
        boardName: String,
        page: Int
    ): Pair<String, List<ThreadSummary>> {
        val root = normalizeBaseUrl(baseUrl)
        val html = executeGet("$root/forumdisplay.php?fid=$fid&page=$page")
        return DiscuzClassicParser.parseForumDisplayHtml(siteId, siteName, fid, boardName, html)
    }

    override suspend fun fetchThreadDetail(
        siteId: Long,
        baseUrl: String,
        fid: String,
        tid: String,
        page: Int
    ): ThreadDetail {
        val root = normalizeBaseUrl(baseUrl)
        val html = executeGet("$root/viewthread.php?tid=$tid&page=$page")
        return DiscuzClassicParser.parseThreadDetailHtml(siteId, fid, tid, page, html, root)
    }

    override suspend fun loginWithPassword(
        baseUrl: String,
        username: String,
        password: String
    ): LoginResult {
        return LoginResult(
            success = false,
            message = "4d4y / 经典 Discuz! 请使用「网页登录」完成登录后自动同步 Cookie"
        )
    }

    override suspend fun verifyCookieLogin(baseUrl: String, rawCookie: String): LoginResult {
        val root = normalizeBaseUrl(baseUrl)
        val host = root.toHttpUrlOrNull()?.host ?: return LoginResult(false, message = "站点 URL 无效")
        cookieJar.setRawCookieString(host, rawCookie)
        val html = executeGet("$root/index.php")
        val username = DiscuzClassicParser.extractLoggedInUsername(html)
        val formHash = DiscuzClassicParser.extractFormHash(html)
        return if (username.isNotEmpty() || rawCookie.contains("cdb_auth")) {
            LoginResult(
                success = true,
                uid = "",
                username = username.ifBlank { "已登录用户" },
                formHash = formHash,
                message = "登录态同步成功：${username.ifBlank { "4d4y 用户" }}"
            )
        } else {
            LoginResult(
                success = false,
                message = "未检测到有效登录 Cookie，请在网页完成登录后再点击同步"
            )
        }
    }

    override suspend fun createThread(
        baseUrl: String,
        fid: String,
        subject: String,
        message: String,
        formHash: String
    ): ActionResult = withContext(Dispatchers.IO) {
        val root = normalizeBaseUrl(baseUrl)
        val hash = formHash.ifBlank {
            DiscuzClassicParser.extractFormHash(executeGet("$root/post.php?action=newthread&fid=$fid"))
        }
        val form = FormBody.Builder(gbk)
            .add("formhash", hash)
            .add("subject", subject)
            .add("message", message)
            .add("topicsubmit", "yes")
            .build()
        val request = Request.Builder()
            .url("$root/post.php?action=newthread&fid=$fid&topicsubmit=yes")
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "$root/forumdisplay.php?fid=$fid")
            .post(form)
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val ok = resp.isSuccessful
            ActionResult(
                success = ok,
                message = if (ok) "新帖已提交" else "发帖失败 HTTP ${resp.code}"
            )
        }
    }

    override suspend fun sendReply(
        baseUrl: String,
        fid: String,
        tid: String,
        message: String,
        formHash: String,
        quotePid: String?
    ): ActionResult = withContext(Dispatchers.IO) {
        val root = normalizeBaseUrl(baseUrl)
        val hash = formHash.ifBlank {
            DiscuzClassicParser.extractFormHash(executeGet("$root/viewthread.php?tid=$tid"))
        }
        val form = FormBody.Builder(gbk)
            .add("formhash", hash)
            .add("message", message)
            .add("replysubmit", "yes")
            .build()
        val request = Request.Builder()
            .url("$root/post.php?action=reply&fid=$fid&tid=$tid&replysubmit=yes")
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "$root/viewthread.php?tid=$tid")
            .post(form)
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val ok = resp.isSuccessful
            ActionResult(
                success = ok,
                message = if (ok) "回复已发送" else "回复失败 HTTP ${resp.code}"
            )
        }
    }

    override fun loginPageUrl(baseUrl: String): String {
        return "${normalizeBaseUrl(baseUrl)}/logging.php?action=login"
    }

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
    }
}

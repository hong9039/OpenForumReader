package com.openforum.reader.data.discuz

import com.openforum.reader.data.adapter.ForumAdapter
import com.openforum.reader.domain.model.ActionResult
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.ForumNotification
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
 * Discuz! X 通用网络客户端。
 * 遵循 Discuz! X 标准移动接口 (api/mobile/index.php?version=4)，并支持 HTML 列表兜底。
 */
class DiscuzApiClient(
    val cookieJar: SiteCookieJar
) : ForumAdapter {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun apiUrl(baseUrl: String, query: String): String {
        return "${normalizeBaseUrl(baseUrl)}/api/mobile/index.php?version=4&$query"
    }

    private suspend fun executeGet(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json, text/html;q=0.9,*/*;q=0.8")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("请求失败 HTTP ${response.code}: $url")
            }
            decodeBody(response.body?.bytes() ?: ByteArray(0), response.header("Content-Type"))
        }
    }

    private suspend fun executePost(url: String, formFields: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val formBuilder = FormBody.Builder(Charsets.UTF_8)
            formFields.forEach { (k, v) -> formBuilder.add(k, v) }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json, text/html;q=0.9,*/*;q=0.8")
                .post(formBuilder.build())
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("提交失败 HTTP ${response.code}: $url")
                }
                decodeBody(response.body?.bytes() ?: ByteArray(0), response.header("Content-Type"))
            }
        }

    private fun decodeBody(bytes: ByteArray, contentType: String?): String {
        val lower = contentType?.lowercase().orEmpty()
        val charset = when {
            lower.contains("gbk") || lower.contains("gb2312") || lower.contains("gb18030") ->
                Charset.forName("GB18030")
            else -> Charsets.UTF_8
        }
        return String(bytes, charset)
    }

    override suspend fun fetchForumIndex(siteId: Long, baseUrl: String): List<ForumCategory> {
        val body = executeGet(apiUrl(baseUrl, "module=forumindex"))
        return DiscuzParser.parseForumIndex(siteId, body)
    }

    override suspend fun fetchForumThreads(
        siteId: Long,
        siteName: String,
        baseUrl: String,
        fid: String,
        boardName: String,
        page: Int
    ): Pair<String, List<ThreadSummary>> {
        val normalized = normalizeBaseUrl(baseUrl)
        return runCatching {
            val body = executeGet(apiUrl(normalized, "module=forumdisplay&fid=$fid&page=$page"))
            DiscuzParser.parseForumDisplay(siteId, siteName, fid, boardName, body)
        }.getOrElse {
            // 若站点未启用 mobile JSON API，则尝试标准 Discuz! HTML 列表页
            val html = executeGet("$normalized/forum.php?mod=forumdisplay&fid=$fid&page=$page")
            boardName to DiscuzParser.parseForumDisplayHtmlFallback(siteId, siteName, fid, boardName, html)
        }
    }

    override suspend fun fetchThreadDetail(
        siteId: Long,
        baseUrl: String,
        fid: String,
        tid: String,
        page: Int
    ): ThreadDetail {
        val normalized = normalizeBaseUrl(baseUrl)
        val body = executeGet(apiUrl(normalized, "module=viewthread&tid=$tid&page=$page"))
        return DiscuzParser.parseThreadDetail(siteId, fid, tid, page, body, normalized)
    }

    override suspend fun loginWithPassword(
        baseUrl: String,
        username: String,
        password: String
    ): LoginResult {
        val normalized = normalizeBaseUrl(baseUrl)
        val url = apiUrl(normalized, "module=login&loginsubmit=yes&loginfield=auto")
        val body = executePost(
            url = url,
            formFields = mapOf(
                "username" to username,
                "password" to password,
                "cookietime" to "2592000"
            )
        )
        return DiscuzParser.parseLoginResult(body)
    }

    override suspend fun verifyCookieLogin(baseUrl: String, rawCookie: String): LoginResult {
        val normalized = normalizeBaseUrl(baseUrl)
        val host = normalized.toHttpUrlOrNull()?.host ?: error("站点 URL 无效")
        cookieJar.setRawCookieString(host, rawCookie)
        val body = executeGet(apiUrl(normalized, "module=forumindex"))
        val (uid, username, formHash) = DiscuzParser.parseFormHashFromProfile(body)
        return if (uid.isNotEmpty() && uid != "0") {
            LoginResult(
                success = true,
                uid = uid,
                username = username.ifBlank { "UID:$uid" },
                formHash = formHash,
                message = "Cookie 验证通过，已登录为 $username"
            )
        } else {
            LoginResult(
                success = false,
                message = "Cookie 未识别到有效登录状态，请确认 Cookie 是否完整或已过期"
            )
        }
    }

    override suspend fun createThread(
        baseUrl: String,
        fid: String,
        subject: String,
        message: String,
        formHash: String
    ): ActionResult {
        val normalized = normalizeBaseUrl(baseUrl)
        val resolvedHash = formHash.ifBlank { fetchCurrentFormHash(normalized) }
        val url = apiUrl(normalized, "module=newthread&fid=$fid&topicsubmit=yes")
        val body = executePost(
            url = url,
            formFields = mapOf(
                "formhash" to resolvedHash,
                "subject" to subject,
                "message" to message,
                "usesig" to "1"
            )
        )
        return DiscuzParser.parseActionResult(body)
    }

    override suspend fun sendReply(
        baseUrl: String,
        fid: String,
        tid: String,
        message: String,
        formHash: String,
        quotePid: String?
    ): ActionResult {
        val normalized = normalizeBaseUrl(baseUrl)
        val resolvedHash = formHash.ifBlank { fetchCurrentFormHash(normalized) }
        val url = apiUrl(normalized, "module=sendreply&fid=$fid&tid=$tid&replysubmit=yes")
        val fields = mutableMapOf(
            "formhash" to resolvedHash,
            "message" to message,
            "usesig" to "1"
        )
        if (!quotePid.isNullOrBlank()) {
            fields["repquote"] = quotePid
        }
        val body = executePost(url, fields)
        return DiscuzParser.parseActionResult(body)
    }

    suspend fun fetchCurrentFormHash(baseUrl: String): String {
        val body = executeGet(apiUrl(baseUrl, "module=forumindex"))
        return DiscuzParser.parseFormHashFromProfile(body).third
    }

    override fun loginPageUrl(baseUrl: String): String {
        return "${normalizeBaseUrl(baseUrl)}/member.php?mod=logging&action=login"
    }

    override suspend fun fetchNotifications(
        siteId: Long,
        siteName: String,
        baseUrl: String
    ): List<ForumNotification> {
        val normalized = normalizeBaseUrl(baseUrl)
        val result = mutableListOf<ForumNotification>()
        runCatching {
            val body = executeGet(apiUrl(normalized, "module=mynotelist"))
            result.addAll(DiscuzParser.parseNotifications(siteId, siteName, body, isPm = false))
        }
        runCatching {
            val pmBody = executeGet(apiUrl(normalized, "module=mypm"))
            result.addAll(DiscuzParser.parseNotifications(siteId, siteName, pmBody, isPm = true))
        }
        return result
    }

    fun clearSiteSession(baseUrl: String) {
        val host = normalizeBaseUrl(baseUrl).toHttpUrlOrNull()?.host ?: return
        cookieJar.clearHost(host)
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
    }
}

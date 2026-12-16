package com.openforum.reader.data.nga

import com.openforum.reader.data.adapter.ForumAdapter
import com.openforum.reader.data.discuz.SiteCookieJar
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
 * NGA 玩家社区适配层 (`https://bbs.nga.cn`)。
 * 使用 NGA `lite=js` JSON 接口 + GB18030 解码，并支持通过 WebView / Cookie 同步登录态后发帖与回复。
 */
class NgaAdapter(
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
            .header("User-Agent", NGA_UA)
            .header("Referer", "https://bbs.nga.cn/")
            .get()
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val bytes = resp.body?.bytes() ?: ByteArray(0)
            String(bytes, gbk)
        }
    }

    override suspend fun fetchForumIndex(siteId: Long, baseUrl: String): List<ForumCategory> {
        return NgaParser.defaultNgaCategories(siteId)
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
        val body = executeGet("$root/thread.php?fid=$fid&page=$page&lite=js")
        return NgaParser.parseThreadList(siteId, siteName, fid, boardName, body)
    }

    override suspend fun fetchThreadDetail(
        siteId: Long,
        baseUrl: String,
        fid: String,
        tid: String,
        page: Int
    ): ThreadDetail {
        val root = normalizeBaseUrl(baseUrl)
        val body = executeGet("$root/read.php?tid=$tid&page=$page&lite=js")
        return NgaParser.parseThreadDetail(siteId, fid, tid, page, body)
    }

    override suspend fun loginWithPassword(
        baseUrl: String,
        username: String,
        password: String
    ): LoginResult {
        return LoginResult(
            success = false,
            message = "NGA 需通过网页登录验证，请点击「网页登录」完成登录后同步 Cookie"
        )
    }

    override suspend fun verifyCookieLogin(baseUrl: String, rawCookie: String): LoginResult {
        val normalized = normalizeBaseUrl(baseUrl)
        val host = normalized.toHttpUrlOrNull()?.host ?: return LoginResult(false, message = "站点 URL 无效")
        cookieJar.setRawCookieString(host, rawCookie)

        val uid = Regex("ngaPassportUid=([^;\\s]+)").find(rawCookie)?.groupValues?.get(1).orEmpty()
        val cid = Regex("ngaPassportCid=([^;\\s]+)").find(rawCookie)?.groupValues?.get(1).orEmpty()
        val urlEncodedName = Regex("ngaPassportUrlencodedUname=([^;\\s]+)").find(rawCookie)?.groupValues?.get(1).orEmpty()
        val decodedName = runCatching { java.net.URLDecoder.decode(urlEncodedName, "UTF-8") }.getOrDefault("")

        return if (uid.isNotEmpty() && cid.isNotEmpty()) {
            LoginResult(
                success = true,
                uid = uid,
                username = decodedName.ifBlank { "NGA#$uid" },
                message = "NGA 登录状态已同步（UID: $uid）"
            )
        } else {
            LoginResult(
                success = false,
                message = "未检测到 ngaPassportUid / ngaPassportCid，请在网页登录完成后再同步"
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
        val form = FormBody.Builder(gbk)
            .add("step", "2")
            .add("action", "new")
            .add("fid", fid)
            .add("post_subject", subject)
            .add("post_content", message)
            .add("lite", "js")
            .build()
        val request = Request.Builder()
            .url("$root/post.php")
            .header("User-Agent", NGA_UA)
            .header("Referer", "$root/thread.php?fid=$fid")
            .post(form)
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val text = String(resp.body?.bytes() ?: ByteArray(0), gbk)
            val ok = resp.isSuccessful && (text.contains("发贴完毕") || text.contains("发帖完毕") || !text.contains("\"error\""))
            ActionResult(
                success = ok,
                message = if (ok) "NGA 发帖已提交" else "NGA 发帖失败，请确认登录态与版面权限"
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
        val action = if (!quotePid.isNullOrBlank() && quotePid != "0") "quote" else "reply"
        val builder = FormBody.Builder(gbk)
            .add("step", "2")
            .add("action", action)
            .add("fid", fid)
            .add("tid", tid)
            .add("post_content", message)
            .add("lite", "js")
        if (!quotePid.isNullOrBlank() && quotePid != "0") {
            builder.add("pid", quotePid)
        }
        val request = Request.Builder()
            .url("$root/post.php")
            .header("User-Agent", NGA_UA)
            .header("Referer", "$root/read.php?tid=$tid")
            .post(builder.build())
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val text = String(resp.body?.bytes() ?: ByteArray(0), gbk)
            val ok = resp.isSuccessful && (text.contains("发贴完毕") || text.contains("发帖完毕") || !text.contains("\"error\""))
            ActionResult(
                success = ok,
                message = if (ok) "NGA 回复已发送" else "NGA 回复失败，请确认登录态是否有效"
            )
        }
    }

    override fun loginPageUrl(baseUrl: String): String {
        return "${normalizeBaseUrl(baseUrl)}/nuke.php?__lib=login&__act=account&login"
    }

    companion object {
        private const val NGA_UA = "Nga_Official/80023"
    }
}

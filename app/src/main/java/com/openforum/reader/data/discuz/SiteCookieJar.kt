package com.openforum.reader.data.discuz

import android.content.Context
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * 持久化多站点 Cookie 管理器，保证不同 Discuz! X 站点账号登录态相互隔离。
 */
class SiteCookieJar(context: Context) : CookieJar {

    private val prefs = context.getSharedPreferences("discuz_cookies_store", Context.MODE_PRIVATE)
    private val cache = ConcurrentHashMap<String, MutableMap<String, Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host.lowercase()
        val hostMap = cache.getOrPut(host) { loadHostCookies(host).toMutableMap() }
        val now = System.currentTimeMillis()
        cookies.forEach { cookie ->
            if (cookie.expiresAt < now) {
                hostMap.remove(cookie.name)
            } else {
                hostMap[cookie.name] = cookie
            }
        }
        persistHostCookies(host, hostMap)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host.lowercase()
        val hostMap = cache.getOrPut(host) { loadHostCookies(host).toMutableMap() }
        val now = System.currentTimeMillis()
        val valid = hostMap.values.filter { it.expiresAt >= now && it.matches(url) }
        return valid
    }

    fun setRawCookieString(host: String, rawCookie: String) {
        val normalizedHost = host.lowercase()
        val hostMap = mutableMapOf<String, Cookie>()
        rawCookie.split(";")
            .map { it.trim() }
            .filter { it.contains("=") }
            .forEach { pair ->
                val idx = pair.indexOf('=')
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isNotEmpty()) {
                    val cookie = Cookie.Builder()
                        .name(name)
                        .value(value)
                        .domain(normalizedHost)
                        .path("/")
                        .expiresAt(System.currentTimeMillis() + 30L * 24 * 3600 * 1000)
                        .build()
                    hostMap[name] = cookie
                }
            }
        cache[normalizedHost] = hostMap
        persistHostCookies(normalizedHost, hostMap)
    }

    fun clearHost(host: String) {
        val normalizedHost = host.lowercase()
        cache.remove(normalizedHost)
        prefs.edit().remove(normalizedHost).apply()
    }

    private fun loadHostCookies(host: String): Map<String, Cookie> {
        val raw = prefs.getString(host, null) ?: return emptyMap()
        val result = mutableMapOf<String, Cookie>()
        raw.split("\n").forEach { line ->
            val parts = line.split("\t")
            if (parts.size >= 4) {
                val name = parts[0]
                val value = parts[1]
                val domain = parts[2]
                val expiresAt = parts[3].toLongOrNull() ?: return@forEach
                if (expiresAt >= System.currentTimeMillis()) {
                    runCatching {
                        Cookie.Builder()
                            .name(name)
                            .value(value)
                            .domain(domain)
                            .path("/")
                            .expiresAt(expiresAt)
                            .build()
                    }.getOrNull()?.let { result[name] = it }
                }
            }
        }
        return result
    }

    private fun persistHostCookies(host: String, map: Map<String, Cookie>) {
        val encoded = map.values.joinToString("\n") {
            "${it.name}\t${it.value}\t${it.domain}\t${it.expiresAt}"
        }
        prefs.edit().putString(host, encoded).apply()
    }
}

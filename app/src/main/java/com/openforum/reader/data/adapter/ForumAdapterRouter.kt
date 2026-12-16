package com.openforum.reader.data.adapter

import com.openforum.reader.data.discuz.DiscuzApiClient
import com.openforum.reader.data.discuz.DiscuzClassicAdapter
import com.openforum.reader.data.discuz.SiteCookieJar
import com.openforum.reader.data.nga.NgaAdapter
import com.openforum.reader.domain.model.ForumEngine

class ForumAdapterRouter(
    val cookieJar: SiteCookieJar
) {
    private val discuzXAdapter = DiscuzApiClient(cookieJar)
    private val discuzClassicAdapter = DiscuzClassicAdapter(cookieJar)
    private val ngaAdapter = NgaAdapter(cookieJar)

    fun forEngine(engineName: String): ForumAdapter {
        val engine = runCatching { ForumEngine.valueOf(engineName) }.getOrDefault(ForumEngine.DISCUZ_X)
        return when (engine) {
            ForumEngine.DISCUZ_X -> discuzXAdapter
            ForumEngine.DISCUZ_CLASSIC -> discuzClassicAdapter
            ForumEngine.NGA -> ngaAdapter
        }
    }

    fun clearSiteSession(baseUrl: String) {
        discuzXAdapter.clearSiteSession(baseUrl)
    }
}

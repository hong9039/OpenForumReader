package com.openforum.reader

import android.app.Application
import com.openforum.reader.data.adapter.ForumAdapterRouter
import com.openforum.reader.data.discuz.SiteCookieJar
import com.openforum.reader.data.local.AppDatabase
import com.openforum.reader.data.local.UserPreferences
import com.openforum.reader.data.repository.ForumRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OpenForumApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: ForumRepository
        private set

    lateinit var preferences: UserPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getInstance(this)
        val cookieJar = SiteCookieJar(this)
        val router = ForumAdapterRouter(cookieJar)
        repository = ForumRepository(database, router)
        preferences = UserPreferences(this)

        // 首次启动自动预置 NGA、Stage1st、4d4y 三个常用站点
        appScope.launch {
            repository.seedDefaultSitesIfEmpty()
        }
    }
}

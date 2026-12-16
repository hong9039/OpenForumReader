package com.openforum.reader.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openforum.reader.data.local.ForumSiteEntity
import com.openforum.reader.domain.model.ForumEngine
import com.openforum.reader.ui.MainViewModel
import com.openforum.reader.ui.theme.forumAccentColor

private data class ForumCatalogEntry(
    val name: String,
    val subtitle: String,
    val baseUrl: String,
    val engine: ForumEngine,
    val accent: Color,
    val searchTokens: String
)

private val BUILTIN_FORUM_CATALOG = listOf(
    ForumCatalogEntry("NGA 玩家社区", "游戏与综合讨论社区", "https://bbs.nga.cn", ForumEngine.NGA, Color(0xFFE5CE9E), "nga wanjia"),
    ForumCatalogEntry("Stage1st", "ACG 与综合讨论论坛", "https://bbs.saraba1st.com/2b", ForumEngine.DISCUZ_X, Color(0xFF8CC084), "s1 stage1st saraba1st"),
    ForumCatalogEntry("4d4y (HiPDA)", "Discovery 与数码极客社区", "https://www.4d4y.com/forum", ForumEngine.DISCUZ_CLASSIC, Color(0xFF8B7BB8), "4d4y hipda"),
    ForumCatalogEntry("Chiphell", "分享与交流用户体验", "https://www.chiphell.com", ForumEngine.DISCUZ_X, Color(0xFFB85C5C), "chh chiphell"),
    ForumCatalogEntry("恩山无线", "无线路由器与智能设备社区", "https://www.right.com.cn/forum", ForumEngine.DISCUZ_X, Color(0xFFD98A3C), "enshan right wuxian"),
    ForumCatalogEntry("飞客茶馆", "常旅客与信用卡社区", "https://www.flyert.com.cn", ForumEngine.DISCUZ_X, Color(0xFF4F78D8), "feike flyert"),
    ForumCatalogEntry("HKEPC", "香港电脑硬件讨论区", "https://www.hkepc.com/forum", ForumEngine.DISCUZ_CLASSIC, Color(0xFF68B84E), "hkepc"),
    ForumCatalogEntry("51nb", "专门网", "https://forum.51nb.com", ForumEngine.DISCUZ_X, Color(0xFF5D8AD8), "51nb zhuanmen"),
    ForumCatalogEntry("百合会", "百合与 ACG 爱好者社区", "https://bbs.yamibo.com", ForumEngine.DISCUZ_X, Color(0xFFD6B872), "baihehui yamibo"),
    ForumCatalogEntry("CCF", "精品技术论坛", "https://bbs.et8.net/bbs", ForumEngine.DISCUZ_CLASSIC, Color(0xFF7B859A), "ccf et8"),
    ForumCatalogEntry("蜂鸟", "蜂鸟摄影论坛", "https://bbs.fengniao.com", ForumEngine.DISCUZ_X, Color(0xFF4AA8C8), "fengniao sheying")
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SitesScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit = {},
    onOpenSiteBoards: (siteId: Long) -> Unit = {}
) {
    val sites by viewModel.sites.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var loginTargetSite by remember { mutableStateOf<ForumSiteEntity?>(null) }
    var webLoginSite by remember { mutableStateOf<ForumSiteEntity?>(null) }
    var pendingLoginUrl by remember { mutableStateOf<String?>(null) }

    // 添加目录站点后自动弹出登录窗
    pendingLoginUrl?.let { targetUrl ->
        val matched = sites.find { it.baseUrl.equals(targetUrl, ignoreCase = true) }
        if (matched != null) {
            loginTargetSite = matched
            pendingLoginUrl = null
        }
    }

    val addedUrls = remember(sites) { sites.map { it.baseUrl.trimEnd('/').lowercase() }.toSet() }
    val q = searchQuery.trim().lowercase()

    val filteredAdded = remember(sites, q) {
        if (q.isEmpty()) sites else sites.filter {
            it.name.lowercase().contains(q) || it.baseUrl.lowercase().contains(q)
        }
    }
    val filteredCatalog = remember(addedUrls, q) {
        BUILTIN_FORUM_CATALOG
            .filter { it.baseUrl.trimEnd('/').lowercase() !in addedUrls }
            .filter { entry ->
                q.isEmpty() ||
                    entry.name.lowercase().contains(q) ||
                    entry.subtitle.lowercase().contains(q) ||
                    entry.searchTokens.contains(q)
            }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text("选择论坛") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "手动添加论坛")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // 胶囊形深色搜索框
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("搜索论坛 · 支持拼音") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                )
            )

            // 已添加站点
            if (filteredAdded.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "已添加 · ${filteredAdded.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column {
                        filteredAdded.forEachIndexed { idx, site ->
                            val barColor = forumAccentColor(site.name, site.engine)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectSiteAndLoadBoards(site.id)
                                        onOpenSiteBoards(site.id)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(barColor)
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = site.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (site.isLoggedIn) {
                                            "已登录：${site.username} · 点此浏览板块"
                                        } else {
                                            "未登录 · 点右侧图标登录账号"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (site.isLoggedIn) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (site.isLoggedIn) {
                                    IconButton(onClick = { viewModel.logout(site.id) }) {
                                        Icon(
                                            Icons.Default.Logout,
                                            contentDescription = "退出登录",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    IconButton(onClick = { loginTargetSite = site }) {
                                        Icon(
                                            Icons.Default.Login,
                                            contentDescription = "登录账号",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteSite(site.id) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "移除站点",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < filteredAdded.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 未添加论坛目录（点击即添加并弹出登录）
            if (filteredCatalog.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "未添加 · ${filteredCatalog.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column {
                        filteredCatalog.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pendingLoginUrl = entry.baseUrl
                                        viewModel.addSite(entry.name, entry.baseUrl, entry.engine)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(entry.accent)
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = entry.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < filteredCatalog.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var baseUrl by remember { mutableStateOf("https://") }
        var selectedEngine by remember { mutableStateOf(ForumEngine.DISCUZ_X) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("添加自定义论坛站点") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("站点名称") },
                        placeholder = { Text("例如：Stage1st / 4d4y / NGA") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("站点根地址") },
                        placeholder = { Text("https://bbs.saraba1st.com/2b") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("适配引擎：", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForumEngine.entries.forEach { engine ->
                            FilterChip(
                                selected = selectedEngine == engine,
                                onClick = { selectedEngine = engine },
                                label = { Text(engine.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addSite(name, baseUrl, selectedEngine)
                        showAddDialog = false
                    }
                ) {
                    Text("添加")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    loginTargetSite?.let { site ->
        LoginDialog(
            site = site,
            onOpenWebLogin = {
                loginTargetSite = null
                webLoginSite = site
            },
            onPasswordLogin = { user, pass ->
                viewModel.loginWithPassword(site.id, user, pass)
                loginTargetSite = null
            },
            onCookieLogin = { cookie ->
                viewModel.loginWithCookie(site.id, cookie)
                loginTargetSite = null
            },
            onDismiss = { loginTargetSite = null }
        )
    }

    webLoginSite?.let { site ->
        WebViewLoginDialog(
            site = site,
            loginUrl = viewModel.getLoginPageUrl(site),
            onSyncCookie = { rawCookie ->
                viewModel.loginWithCookie(site.id, rawCookie)
                webLoginSite = null
            },
            onDismiss = { webLoginSite = null }
        )
    }
}

@Composable
private fun LoginDialog(
    site: ForumSiteEntity,
    onOpenWebLogin: () -> Unit,
    onPasswordLogin: (String, String) -> Unit,
    onCookieLogin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDiscuzX = site.engine == ForumEngine.DISCUZ_X.name
    var mode by remember { mutableStateOf(if (isDiscuzX) 0 else 2) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rawCookie by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("登录 ${site.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenWebLogin,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("打开内置网页登录（推荐）")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isDiscuzX) {
                        FilterChip(
                            selected = mode == 0,
                            onClick = { mode = 0 },
                            label = { Text("账号密码") }
                        )
                    }
                    FilterChip(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        label = { Text("粘贴 Cookie") }
                    )
                }

                if (mode == 0 && isDiscuzX) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("用户名 / 邮箱") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (mode == 1) {
                    OutlinedTextField(
                        value = rawCookie,
                        onValueChange = { rawCookie = it },
                        label = { Text("浏览器 Cookie 字符串") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (mode == 0 && isDiscuzX) {
                TextButton(onClick = { onPasswordLogin(username, password) }) {
                    Text("登录")
                }
            } else if (mode == 1) {
                TextButton(onClick = { onCookieLogin(rawCookie) }) {
                    Text("验证并保存")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebViewLoginDialog(
    site: ForumSiteEntity,
    loginUrl: String,
    onSyncCookie: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentUrl by remember { mutableStateOf(loginUrl) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("网页登录：${site.name}") },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "关闭")
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = {
                                    val cm = CookieManager.getInstance()
                                    cm.flush()
                                    val c1 = cm.getCookie(site.baseUrl).orEmpty()
                                    val c2 = cm.getCookie(currentUrl).orEmpty()
                                    val merged = listOf(c1, c2)
                                        .filter { it.isNotBlank() }
                                        .joinToString("; ")
                                    onSyncCookie(merged)
                                }
                            ) {
                                Text("完成并同步 Cookie")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                    }
                                }
                            }
                            loadUrl(loginUrl)
                        }
                    }
                )
            }
        }
    }
}

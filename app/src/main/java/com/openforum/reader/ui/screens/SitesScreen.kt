package com.openforum.reader.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openforum.reader.data.local.ForumSiteEntity
import com.openforum.reader.domain.model.ForumEngine
import com.openforum.reader.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SitesScreen(viewModel: MainViewModel) {
    val sites by viewModel.sites.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var loginTargetSite by remember { mutableStateOf<ForumSiteEntity?>(null) }
    var webLoginSite by remember { mutableStateOf<ForumSiteEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("站点与账号管理") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "添加站点")
            }
        }
    ) { innerPadding ->
        if (sites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("尚未添加任何论坛站点", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.restorePresetSites() }) {
                        Text("一键恢复 NGA / Stage1st / 4d4y 预置")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sites, key = { it.id }) { site ->
                    val engineLabel = runCatching { ForumEngine.valueOf(site.engine).displayName }
                        .getOrDefault(site.engine)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = site.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$engineLabel · ${site.baseUrl}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (site.isLoggedIn) "已登录：${site.username}" else "未登录（游客浏览）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (site.isLoggedIn) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                if (site.isLoggedIn) {
                                    IconButton(onClick = { viewModel.logout(site.id) }) {
                                        Icon(Icons.Default.Logout, contentDescription = "退出登录")
                                    }
                                } else {
                                    IconButton(onClick = { loginTargetSite = site }) {
                                        Icon(Icons.Default.Login, contentDescription = "登录账号")
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteSite(site.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "删除站点")
                                }
                            }
                        }
                    }
                }
            }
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
    var mode by remember { mutableStateOf(if (isDiscuzX) 0 else 2) } // 0=密码, 1=Cookie, 2=网页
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
                    Text("打开内置网页登录（推荐，支持验证与二次认证）")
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

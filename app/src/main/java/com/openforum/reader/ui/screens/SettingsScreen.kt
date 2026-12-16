package com.openforum.reader.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openforum.reader.data.local.ThemeMode
import com.openforum.reader.ui.MainViewModel
import com.openforum.reader.ui.theme.AccentPalettes
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenSites: () -> Unit = {}
) {
    val settings by viewModel.appSettings.collectAsState()
    val sites by viewModel.sites.collectAsState()
    val followedAuthors by viewModel.followedAuthors.collectAsState()
    val clipboard = LocalClipboardManager.current

    var exportedJson by remember { mutableStateOf<String?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    val loggedInCount = remember(sites) { sites.count { it.isLoggedIn } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 顶部开源免费版标识卡
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "∞",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("OpenForum 开源免费版", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "全部功能已解锁 · 待续/收藏/全图/聚合无限制",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 通用
            SettingsSectionHeader("通用")
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Default.AccountCircle,
                    title = "账号与站点",
                    subtitle = "${sites.size} 个站点 · 已登录 $loggedInCount 个",
                    onClick = onOpenSites
                )
                SettingsDivider()
                SettingsSwitchItem(
                    icon = Icons.Default.CheckCircleOutline,
                    title = "打开即标为已读",
                    subtitle = "点开帖子后自动标记已读并变灰标题",
                    checked = settings.markReadOnOpen,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(markReadOnOpen = v) } }
                )
                SettingsDivider()
                SettingsSwitchItem(
                    icon = Icons.Default.BarChart,
                    title = "首页阅读概览",
                    subtitle = "展示今日阅读帖数与 7 天柱状图",
                    checked = settings.showReadingOverview,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(showReadingOverview = v) } }
                )
            }

            // 外观
            SettingsSectionHeader("外观")
            SettingsGroupCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsCircleIcon(Icons.Default.Palette)
                        Spacer(Modifier.width(12.dp))
                        Text("主题与强调色", style = MaterialTheme.typography.titleSmall)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.updateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentPalettes.forEachIndexed { idx, (name, _) ->
                            FilterChip(
                                selected = settings.accentIndex == idx,
                                onClick = { viewModel.updateSettings { it.copy(accentIndex = idx) } },
                                label = { Text(name) }
                            )
                        }
                    }
                }
                SettingsDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsCircleIcon(Icons.Default.FormatSize)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "全局字号：${(settings.fontSizeScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Slider(
                        value = settings.fontSizeScale,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(fontSizeScale = v) } },
                        valueRange = 0.85f..1.35f
                    )
                }
            }

            // 交互
            SettingsSectionHeader("交互")
            SettingsGroupCard {
                SettingsSwitchItem(
                    icon = Icons.Default.ViewAgenda,
                    title = "紧凑列表视图",
                    subtitle = "聚合与板块帖子列表采用高密度单行布局",
                    checked = settings.compactListMode,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(compactListMode = v) } }
                )
                SettingsDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "快捷胶囊透明度：${(settings.fabAlpha * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = settings.fabAlpha,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(fabAlpha = v) } },
                        valueRange = 0.35f..1.0f
                    )
                }
            }

            // 记录与管理
            SettingsSectionHeader("记录与管理")
            SettingsGroupCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsCircleIcon(Icons.Default.PeopleOutline)
                        Spacer(Modifier.width(12.dp))
                        Text("关注的人 (${followedAuthors.size})", style = MaterialTheme.typography.titleSmall)
                    }
                    if (followedAuthors.isEmpty()) {
                        Text(
                            "在帖子楼层点击关注按钮后，作者发帖会自动高亮并混入聚合流。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            followedAuthors.forEach { author ->
                                FilterChip(
                                    selected = true,
                                    onClick = { viewModel.toggleFollowAuthor(author.siteId, author.authorName, author.authorId) },
                                    label = { Text("${author.authorName} · ${author.siteName} ×") }
                                )
                            }
                        }
                    }
                }
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Default.Backup,
                    title = "导出本地备份 (JSON)",
                    subtitle = "复制到剪贴板：站点、板块、待续、收藏、关注",
                    onClick = {
                        viewModel.exportBackup { json ->
                            exportedJson = json
                            clipboard.setText(AnnotatedString(json))
                        }
                    }
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Default.Restore,
                    title = "从 JSON 恢复备份",
                    subtitle = "粘贴之前导出的配置一键还原",
                    onClick = { showImportDialog = true }
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    exportedJson?.let { json ->
        AlertDialog(
            onDismissRequest = { exportedJson = null },
            title = { Text("备份已复制到剪贴板") },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { exportedJson = null }) { Text("确定") }
            }
        )
    }

    if (showImportDialog) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("从 JSON 恢复备份") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("粘贴导出的 JSON 文本") },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.importBackup(input)
                        showImportDialog = false
                    }
                ) {
                    Text("导入")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsCircleIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsCircleIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsCircleIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.6.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

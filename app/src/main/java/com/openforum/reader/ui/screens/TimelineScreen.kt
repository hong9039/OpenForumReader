package com.openforum.reader.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openforum.reader.data.local.KeywordRuleEntity
import com.openforum.reader.data.local.ReadingStatEntity
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ThreadSummary
import com.openforum.reader.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit = {},
    onOpenThread: (siteId: Long, fid: String, tid: String, page: Int) -> Unit,
    onGoToForums: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.timelineState.collectAsState()
    val subscribedBoards by viewModel.timelineBoards.collectAsState()
    val keywordRules by viewModel.keywordRules.collectAsState()
    val followedAuthors by viewModel.followedAuthors.collectAsState()
    val readingStats by viewModel.recentReadingStats.collectAsState()
    val settings by viewModel.appSettings.collectAsState()

    var showRulesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(subscribedBoards.size) {
        if (subscribedBoards.isNotEmpty() && state.threads.isEmpty() && !state.isLoading) {
            viewModel.refreshTimeline()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("聚合信息流") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenNotifications) {
                        Icon(Icons.Default.Notifications, contentDescription = "通知与私信")
                    }
                    IconButton(onClick = { showRulesDialog = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "关键词规则")
                    }
                    IconButton(onClick = { viewModel.refreshTimeline() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "外观与设置")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.updateTimelineSearch(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = { Text("按标题、作者或板块即时筛选...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            viewModel.updateTimelineSearch("")
                            viewModel.refreshTimeline()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "清除")
                        }
                    } else {
                        TextButton(onClick = { viewModel.refreshTimeline() }) {
                            Text("应用")
                        }
                    }
                },
                singleLine = true
            )

            // 快捷筛选条：关注作者 + 关键词规则
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.onlyFollowedAuthors,
                    onClick = { viewModel.toggleOnlyFollowedAuthors() },
                    label = { Text("关注的人 (${followedAuthors.size})") }
                )
                FilterChip(
                    selected = settings.compactListMode,
                    onClick = { viewModel.updateSettings { it.copy(compactListMode = !it.compactListMode) } },
                    label = { Text(if (settings.compactListMode) "紧凑视图" else "卡片视图") }
                )
                keywordRules.forEach { rule ->
                    InputChip(
                        selected = !rule.isExclude,
                        onClick = { viewModel.deleteKeywordRule(rule.id) },
                        label = {
                            Text(if (rule.isExclude) "屏蔽: ${rule.keyword}" else "关注: ${rule.keyword}")
                        },
                        trailingIcon = {
                            Icon(Icons.Default.Close, contentDescription = "删除规则")
                        }
                    )
                }
            }

            if (state.errors.isNotEmpty()) {
                Text(
                    text = "部分板块拉取失败：${state.errors.joinToString("；")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            when {
                subscribedBoards.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("尚未订阅任何板块到聚合时间线", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "前往「板块」星标 NGA / Stage1st / 4d4y 的板块即可混排阅读。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = onGoToForums) {
                                Text("前往板块页")
                            }
                        }
                    }
                }
                state.isLoading && state.threads.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (settings.compactListMode) 6.dp else 10.dp)
                    ) {
                        if (settings.showReadingOverview) {
                            item(key = "reading_overview") {
                                ReadingOverviewCard(stats = readingStats)
                            }
                        }

                        items(state.threads, key = { "${it.siteId}_${it.tid}" }) { thread ->
                            SwipeableThreadCard(
                                thread = thread,
                                compact = settings.compactListMode,
                                onClick = { onOpenThread(thread.siteId, thread.fid, thread.tid, 1) },
                                onToggleContinue = {
                                    viewModel.toggleBookmarkFromSummary(thread, BookmarkType.CONTINUE)
                                },
                                onToggleRead = { viewModel.toggleReadStatus(thread) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRulesDialog) {
        KeywordRulesDialog(
            rules = keywordRules,
            onAddRule = { kw, exclude -> viewModel.addKeywordRule(kw, exclude) },
            onDeleteRule = { viewModel.deleteKeywordRule(it) },
            onDismiss = { showRulesDialog = false }
        )
    }
}

@Composable
private fun ReadingOverviewCard(stats: List<ReadingStatEntity>) {
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val dayLabelFormat = remember { SimpleDateFormat("MM/dd", Locale.US) }
    val statMap = remember(stats) { stats.associateBy { it.dateKey } }

    val last7Days = remember(statMap) {
        val cal = Calendar.getInstance()
        (6 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = dateFormat.format(c.time)
            val label = dayLabelFormat.format(c.time)
            label to (statMap[key]?.threadsRead ?: 0)
        }
    }
    val todayCount = last7Days.lastOrNull()?.second ?: 0
    val weekTotal = last7Days.sumOf { it.second }
    val maxVal = (last7Days.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("阅读概览", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "今日 $todayCount 帖 · 本周 $weekTotal 帖",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                val count = last7Days.size
                val slotWidth = size.width / count
                val barWidth = slotWidth * 0.48f
                last7Days.forEachIndexed { index, (_, value) ->
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    // 背景轨
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    val ratio = value.toFloat() / maxVal.toFloat()
                    val barHeight = (size.height * ratio).coerceAtLeast(if (value > 0) 8f else 0f)
                    if (barHeight > 0f) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                last7Days.forEach { (label, _) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableThreadCard(
    thread: ThreadSummary,
    compact: Boolean,
    onClick: () -> Unit,
    onToggleContinue: () -> Unit,
    onToggleRead: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onToggleRead()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onToggleContinue()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val isRight = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val bg = if (isRight) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg, RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp),
                contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Text(
                    text = if (isRight) {
                        if (thread.isRead) "标为未读" else "标为已读"
                    } else {
                        if (thread.isContinue) "移出待续" else "加入待续"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        content = {
            ThreadCard(
                thread = thread,
                compact = compact,
                onClick = onClick,
                onToggleContinue = onToggleContinue,
                onToggleRead = onToggleRead
            )
        }
    )
}

@Composable
fun ThreadCard(
    thread: ThreadSummary,
    compact: Boolean = false,
    onClick: () -> Unit,
    onToggleContinue: () -> Unit,
    onToggleRead: () -> Unit
) {
    val titleColor = if (thread.isRead) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (thread.isRead) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = thread.subject,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (thread.isRead) FontWeight.Normal else FontWeight.Medium,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${thread.siteName}·${thread.boardName} · ${thread.author} · ${thread.replies}回",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (thread.isFollowedAuthor) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "关注",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${thread.siteName} · ${thread.boardName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (thread.isFollowedAuthor) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "已关注",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${thread.replies} 回",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = thread.subject,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (thread.isRead) FontWeight.Normal else FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${thread.author} · ${thread.lastPostTimeText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(onClick = onToggleRead) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = "标记已读/未读",
                                tint = if (thread.isRead) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onToggleContinue) {
                            Icon(
                                imageVector = if (thread.isContinue) Icons.Default.BookmarkAdded
                                else Icons.Default.BookmarkAdd,
                                contentDescription = "加入待续",
                                tint = if (thread.isContinue) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeywordRulesDialog(
    rules: List<KeywordRuleEntity>,
    onAddRule: (String, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    var isExclude by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("聚合关键词规则") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("输入关键词") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isExclude,
                        onClick = { isExclude = false },
                        label = { Text("关注（仅看匹配）") }
                    )
                    FilterChip(
                        selected = isExclude,
                        onClick = { isExclude = true },
                        label = { Text("屏蔽（隐藏匹配）") }
                    )
                }
                if (rules.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("已生效规则：", style = MaterialTheme.typography.labelMedium)
                    rules.forEach { rule ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (if (rule.isExclude) "[屏蔽] " else "[关注] ") + rule.keyword,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(onClick = { onDeleteRule(rule.id) }) {
                                Text("删除")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (keyword.isNotBlank()) {
                        onAddRule(keyword, isExclude)
                        keyword = ""
                    }
                }
            ) {
                Text("添加规则")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

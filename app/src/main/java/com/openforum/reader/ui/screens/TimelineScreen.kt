package com.openforum.reader.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openforum.reader.data.local.KeywordRuleEntity
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ThreadSummary
import com.openforum.reader.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    viewModel: MainViewModel,
    onOpenThread: (siteId: Long, fid: String, tid: String, page: Int) -> Unit,
    onGoToForums: () -> Unit
) {
    val state by viewModel.timelineState.collectAsState()
    val subscribedBoards by viewModel.timelineBoards.collectAsState()
    val keywordRules by viewModel.keywordRules.collectAsState()
    var showRulesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(subscribedBoards.size) {
        if (subscribedBoards.isNotEmpty() && state.threads.isEmpty() && !state.isLoading) {
            viewModel.refreshTimeline()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("聚合时间线") },
                actions = {
                    IconButton(onClick = { showRulesDialog = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "关键词规则")
                    }
                    IconButton(onClick = { viewModel.refreshTimeline() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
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

            if (keywordRules.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                "请先在「站点」添加 Discuz! X 论坛，并在「板块」星标加入聚合。",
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.threads, key = { "${it.siteId}_${it.tid}" }) { thread ->
                            ThreadCard(
                                thread = thread,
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
fun ThreadCard(
    thread: ThreadSummary,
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
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${thread.siteName} · ${thread.boardName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${thread.replies} 回 / ${thread.views} 阅",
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

            Spacer(Modifier.height(8.dp))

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

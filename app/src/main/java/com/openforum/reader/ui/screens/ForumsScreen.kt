package com.openforum.reader.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.ui.MainViewModel
import com.openforum.reader.ui.components.BbCodeFormatBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit = {},
    onOpenBoard: (siteId: Long, fid: String, boardName: String) -> Unit,
    onGoToSites: () -> Unit
) {
    val sites by viewModel.sites.collectAsState()
    val state by viewModel.forumsState.collectAsState()
    val subscribedBoards by viewModel.timelineBoards.collectAsState()
    val subscribedKeys = remember(subscribedBoards) {
        subscribedBoards.map { it.siteId to it.fid }.toSet()
    }

    LaunchedEffect(sites) {
        if (state.selectedSiteId == null && sites.isNotEmpty()) {
            viewModel.selectSiteAndLoadBoards(sites.first().id)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("板块目录") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    state.selectedSiteId?.let { sid ->
                        IconButton(onClick = { viewModel.selectSiteAndLoadBoards(sid) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "刷新板块")
                        }
                    }
                }
            )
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
                    Text("还没有添加 Discuz! X 站点", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onGoToSites) {
                        Text("去添加站点")
                    }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sites, key = { it.id }) { site ->
                    FilterChip(
                        selected = state.selectedSiteId == site.id,
                        onClick = { viewModel.selectSiteAndLoadBoards(site.id) },
                        label = { Text(site.name) }
                    )
                }
            }

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = state.error ?: "",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        state.categories.forEach { category ->
                            item(key = "cat_${category.catId}_${category.name}") {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(category.boards, key = { "${it.siteId}_${it.fid}" }) { board ->
                                val isSub = (board.siteId to board.fid) in subscribedKeys
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenBoard(board.siteId, board.fid, board.name) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = board.name,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            if (board.description.isNotBlank()) {
                                                Text(
                                                    text = board.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2
                                                )
                                            }
                                            Text(
                                                text = "今日 ${board.todayPosts} · 主题 ${board.threadsCount}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                viewModel.toggleBoardSubscription(
                                                    siteId = board.siteId,
                                                    fid = board.fid,
                                                    boardName = board.name,
                                                    currentlySubscribed = isSub
                                                )
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (isSub) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = "订阅到聚合时间线",
                                                tint = if (isSub) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardThreadsScreen(
    viewModel: MainViewModel,
    siteId: Long,
    fid: String,
    boardName: String,
    onBack: () -> Unit,
    onOpenThread: (siteId: Long, fid: String, tid: String, page: Int) -> Unit
) {
    val state by viewModel.boardThreadsState.collectAsState()
    var showNewThreadDialog by remember { mutableStateOf(false) }

    LaunchedEffect(siteId, fid) {
        viewModel.loadBoardThreads(siteId, fid, boardName, 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.boardName.ifBlank { boardName }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadBoardThreads(siteId, fid, state.boardName, state.page) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNewThreadDialog = true }) {
                Icon(Icons.Default.Edit, contentDescription = "发布新帖")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.threads, key = { it.tid }) { thread ->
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            enabled = state.page > 1,
                            onClick = { viewModel.loadBoardThreads(siteId, fid, state.boardName, state.page - 1) }
                        ) {
                            Text("上一页")
                        }
                        Text("第 ${state.page} 页", style = MaterialTheme.typography.labelLarge)
                        TextButton(
                            onClick = { viewModel.loadBoardThreads(siteId, fid, state.boardName, state.page + 1) }
                        ) {
                            Text("下一页")
                        }
                    }
                }
            }
        }
    }

    if (showNewThreadDialog) {
        var subject by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewThreadDialog = false },
            title = { Text("发布新主题") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("帖子标题") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    BbCodeFormatBar(onInsertTag = { tag -> message += tag })
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("正文内容（支持 BBCode）") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createThread(siteId, fid, subject, message) {
                            showNewThreadDialog = false
                        }
                    }
                ) {
                    Text("发布")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewThreadDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

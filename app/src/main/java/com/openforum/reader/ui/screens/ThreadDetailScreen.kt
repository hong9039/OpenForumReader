package com.openforum.reader.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ThreadPost
import com.openforum.reader.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    viewModel: MainViewModel,
    siteId: Long,
    fid: String,
    tid: String,
    initialPage: Int,
    onBack: () -> Unit
) {
    val state by viewModel.threadDetailState.collectAsState()
    var replyText by remember { mutableStateOf("") }
    var quoteTarget by remember { mutableStateOf<ThreadPost?>(null) }

    LaunchedEffect(siteId, tid, initialPage) {
        viewModel.loadThreadDetail(siteId, fid, tid, initialPage)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.detail?.subject ?: "帖子详情",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleBookmarkFromThread(BookmarkType.CONTINUE) }) {
                        Icon(
                            imageVector = if (state.isContinue) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "待续"
                        )
                    }
                    IconButton(onClick = { viewModel.toggleBookmarkFromThread(BookmarkType.FAVORITE) }) {
                        Icon(
                            imageVector = if (state.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "收藏"
                        )
                    }
                    IconButton(onClick = {
                        val curPage = state.detail?.currentPage ?: initialPage
                        viewModel.loadThreadDetail(siteId, fid, tid, curPage)
                    }) {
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
            when {
                state.isLoading && state.detail == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null && state.detail == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                    }
                }
                state.detail != null -> {
                    val detail = state.detail!!
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "header") {
                            Column {
                                Text(
                                    text = detail.subject,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "楼主：${detail.author} · 共 ${detail.totalReplies} 条回复",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(detail.posts, key = { it.pid.ifEmpty { it.position.toString() } }) { post ->
                            PostFloorCard(
                                post = post,
                                onQuoteReply = { quoteTarget = post }
                            )
                        }

                        item(key = "pagination") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    enabled = detail.currentPage > 1,
                                    onClick = {
                                        viewModel.loadThreadDetail(siteId, fid, tid, detail.currentPage - 1)
                                    }
                                ) {
                                    Text("上一页")
                                }
                                Text(
                                    text = "第 ${detail.currentPage} / ${detail.totalPages} 页",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                TextButton(
                                    enabled = detail.currentPage < detail.totalPages,
                                    onClick = {
                                        viewModel.loadThreadDetail(siteId, fid, tid, detail.currentPage + 1)
                                    }
                                ) {
                                    Text("下一页")
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // 底部快速回复栏
                    Surface(tonalElevation = 2.dp) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            quoteTarget?.let { target ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "引用 #${target.position} ${target.author}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(onClick = { quoteTarget = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "取消引用")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = replyText,
                                    onValueChange = { replyText = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("输入回复内容...") },
                                    maxLines = 4
                                )
                                Spacer(Modifier.width(8.dp))
                                IconButton(
                                    enabled = !state.isSubmittingReply && replyText.isNotBlank(),
                                    onClick = {
                                        viewModel.sendReply(
                                            message = replyText,
                                            quotePid = quoteTarget?.pid
                                        ) {
                                            replyText = ""
                                            quoteTarget = null
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送回复")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostFloorCard(
    post: ThreadPost,
    onQuoteReply: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = post.author,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (post.isOriginalPoster) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "楼主",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "#${post.position} · ${post.dateline}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(onClick = onQuoteReply) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = "引用回复"
                        )
                    }
                }
            }

            if (!post.quoteText.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = post.quoteText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(10.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = post.cleanText.ifBlank { "(无纯文本内容)" },
                style = MaterialTheme.typography.bodyMedium
            )

            if (post.imageUrls.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "附图 (${post.imageUrls.size}): ${post.imageUrls.first()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

package com.openforum.reader.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadPost
import com.openforum.reader.ui.MainViewModel
import com.openforum.reader.ui.components.BbCodeFormatBar
import com.openforum.reader.ui.components.RichPostContent
import com.openforum.reader.ui.components.ZoomableImageDialog
import com.openforum.reader.ui.components.openInAppBrowser
import kotlinx.coroutines.launch

private val LINK_EXTRACT_REGEX = Regex("https?://[^\\s\\u4e00-\\u9fa5<>\"'\\]\\)]+")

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
    val settings by viewModel.appSettings.collectAsState()
    val sites by viewModel.sites.collectAsState()
    val followedAuthors by viewModel.followedAuthors.collectAsState()

    val currentSite = remember(sites, siteId) { sites.find { it.id == siteId } }
    val followedNames = remember(followedAuthors, siteId) {
        followedAuthors.filter { it.siteId == siteId }.map { it.authorName.lowercase() }.toSet()
    }

    var replyText by remember { mutableStateOf("") }
    var quoteTarget by remember { mutableStateOf<ThreadPost?>(null) }
    var onlyOriginalPoster by remember { mutableStateOf(false) }
    var showFormatBar by remember { mutableStateOf(false) }
    var showReplyBar by remember { mutableStateOf(false) }
    var showRightDrawer by remember { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(siteId, tid, initialPage) {
        viewModel.loadThreadDetail(siteId, fid, tid, initialPage)
    }

    val threadWebUrl = remember(currentSite, tid) {
        val base = currentSite?.baseUrl?.trimEnd('/').orEmpty()
        when (currentSite?.engine) {
            "NGA" -> "$base/read.php?tid=$tid"
            "DISCUZ_CLASSIC" -> "$base/viewthread.php?tid=$tid"
            else -> "$base/forum.php?mod=viewthread&tid=$tid"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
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
                        IconButton(onClick = { showReplyBar = !showReplyBar }) {
                            Icon(Icons.Default.Edit, contentDescription = "回复")
                        }
                        IconButton(onClick = { showRightDrawer = true }) {
                            Icon(Icons.Default.Menu, contentDescription = "帖子工具抽屉")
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
                        val displayedPosts = remember(detail.posts, onlyOriginalPoster) {
                            if (onlyOriginalPoster) detail.posts.filter { it.isOriginalPoster } else detail.posts
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 76.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item(key = "header") {
                                    Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                                        Text(
                                            text = detail.subject,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "楼主：${detail.author} · ${detail.totalReplies} 回复 · 第 ${detail.currentPage}/${detail.totalPages} 页",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                items(displayedPosts, key = { it.pid.ifEmpty { it.position.toString() } }) { post ->
                                    val isFollowed = post.author.lowercase() in followedNames
                                    PostFloorCard(
                                        post = post,
                                        isFollowedAuthor = isFollowed,
                                        onToggleFollow = {
                                            viewModel.toggleFollowAuthor(siteId, post.author, post.authorId)
                                        },
                                        onQuoteReply = {
                                            quoteTarget = post
                                            showReplyBar = true
                                        },
                                        onImageClick = { previewImageUrl = it }
                                    )
                                }
                            }

                            // 悬浮快捷胶囊
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp)
                                    .alpha(settings.fabAlpha)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { onlyOriginalPoster = !onlyOriginalPoster }) {
                                        Text(if (onlyOriginalPoster) "看全部" else "只看楼主")
                                    }
                                    IconButton(
                                        enabled = detail.currentPage > 1,
                                        onClick = { viewModel.loadThreadDetail(siteId, fid, tid, detail.currentPage - 1) }
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "上一页")
                                    }
                                    Text(
                                        text = "${detail.currentPage}/${detail.totalPages}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    IconButton(
                                        enabled = detail.currentPage < detail.totalPages,
                                        onClick = { viewModel.loadThreadDetail(siteId, fid, tid, detail.currentPage + 1) }
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "下一页")
                                    }
                                    IconButton(onClick = { showRightDrawer = true }) {
                                        Icon(Icons.Default.Menu, contentDescription = "更多工具")
                                    }
                                }
                            }
                        }

                        if (showReplyBar || quoteTarget != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Surface(color = MaterialTheme.colorScheme.surface) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    quoteTarget?.let { target ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp),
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

                                    if (showFormatBar) {
                                        BbCodeFormatBar(onInsertTag = { tag -> replyText += tag })
                                        Spacer(Modifier.height(4.dp))
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = { showFormatBar = !showFormatBar }) {
                                            Text(if (showFormatBar) "收起" else "格式")
                                        }
                                        OutlinedTextField(
                                            value = replyText,
                                            onValueChange = { replyText = it },
                                            modifier = Modifier.weight(1f),
                                            placeholder = { Text("输入回复内容...") },
                                            maxLines = 4
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        IconButton(
                                            enabled = !state.isSubmittingReply && replyText.isNotBlank(),
                                            onClick = {
                                                viewModel.sendReply(
                                                    message = replyText,
                                                    quotePid = quoteTarget?.pid
                                                ) {
                                                    replyText = ""
                                                    quoteTarget = null
                                                    showReplyBar = false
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

        // 右侧工具抽屉遮罩与滑出面板（全部功能免费开放）
        AnimatedVisibility(
            visible = showRightDrawer,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showRightDrawer = false }
            )
        }

        AnimatedVisibility(
            visible = showRightDrawer && state.detail != null,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            state.detail?.let { detail ->
                ThreadRightDrawer(
                    detail = detail,
                    isContinue = state.isContinue,
                    isFavorite = state.isFavorite,
                    onlyOriginalPoster = onlyOriginalPoster,
                    onClose = { showRightDrawer = false },
                    onToggleOnlyOp = {
                        onlyOriginalPoster = !onlyOriginalPoster
                        showRightDrawer = false
                    },
                    onToggleContinue = { viewModel.toggleBookmarkFromThread(BookmarkType.CONTINUE) },
                    onToggleFavorite = { viewModel.toggleBookmarkFromThread(BookmarkType.FAVORITE) },
                    onFollowOp = { viewModel.toggleFollowAuthor(siteId, detail.author, detail.authorId) },
                    onCopyLink = {
                        clipboard.setText(AnnotatedString(threadWebUrl))
                        showRightDrawer = false
                    },
                    onSaveFullText = {
                        val exported = buildString {
                            appendLine(detail.subject)
                            appendLine("链接: $threadWebUrl")
                            appendLine("---")
                            detail.posts.forEach { p ->
                                appendLine("#${p.position} ${p.author} (${p.dateline})")
                                appendLine(p.cleanText)
                                appendLine()
                            }
                        }
                        clipboard.setText(AnnotatedString(exported))
                        showRightDrawer = false
                    },
                    onOpenInBrowser = {
                        openInAppBrowser(context, threadWebUrl)
                        showRightDrawer = false
                    },
                    onOpenImage = { url ->
                        showRightDrawer = false
                        previewImageUrl = url
                    },
                    onRefresh = {
                        viewModel.loadThreadDetail(siteId, fid, tid, detail.currentPage)
                        showRightDrawer = false
                    },
                    onJumpPage = { targetPage ->
                        viewModel.loadThreadDetail(siteId, fid, tid, targetPage)
                        showRightDrawer = false
                    },
                    onScrollTop = {
                        scope.launch { listState.animateScrollToItem(0) }
                        showRightDrawer = false
                    },
                    onQuickReply = {
                        showRightDrawer = false
                        showReplyBar = true
                    }
                )
            }
        }
    }

    previewImageUrl?.let { url ->
        ZoomableImageDialog(
            imageUrl = url,
            onDismiss = { previewImageUrl = null }
        )
    }
}

@Composable
private fun ThreadRightDrawer(
    detail: ThreadDetail,
    isContinue: Boolean,
    isFavorite: Boolean,
    onlyOriginalPoster: Boolean,
    onClose: () -> Unit,
    onToggleOnlyOp: () -> Unit,
    onToggleContinue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onFollowOp: () -> Unit,
    onCopyLink: () -> Unit,
    onSaveFullText: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onOpenImage: (String) -> Unit,
    onRefresh: () -> Unit,
    onJumpPage: (Int) -> Unit,
    onScrollTop: () -> Unit,
    onQuickReply: () -> Unit
) {
    val allImages = remember(detail) { detail.posts.flatMap { it.imageUrls }.distinct() }
    val allLinks = remember(detail) {
        detail.posts.flatMap { post ->
            LINK_EXTRACT_REGEX.findAll(post.cleanText).map { it.value }.toList()
        }.distinct()
    }
    val context = LocalContext.current

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(308.dp),
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
        shadowElevation = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 42.dp, bottom = 16.dp)
        ) {
            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("帖子工具", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "关闭")
                }
            }

            // 页码进度胶囊条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dots = minOf(detail.totalPages, 8)
                for (i in 1..dots) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (i <= detail.currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { onJumpPage(i) }
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${detail.currentPage}/${detail.totalPages}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 保存整帖按钮行
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSaveFullText)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("复制整帖文本", style = MaterialTheme.typography.bodyLarge)
                }

                // 链接汇总
                if (allLinks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { openInAppBrowser(context, allLinks.first()) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("本页链接 (${allLinks.size})", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = allLinks.first(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 图片画廊预览（全部免费查看）
                if (allImages.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("图片 ${allImages.size}", style = MaterialTheme.typography.labelLarge)
                            }
                            Text(
                                text = "免费看全图",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(allImages) { url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = "附图预览",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenImage(url) }
                                )
                            }
                        }
                    }
                }

                // 3 列圆形快捷操作面板
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            CircleActionButton(
                                icon = Icons.Default.FilterAlt,
                                label = if (onlyOriginalPoster) "看全部" else "只看楼主",
                                active = onlyOriginalPoster,
                                onClick = onToggleOnlyOp
                            )
                            CircleActionButton(
                                icon = Icons.Default.Person,
                                label = "关注楼主",
                                onClick = onFollowOp
                            )
                            CircleActionButton(
                                icon = Icons.Default.ContentCopy,
                                label = "复制链接",
                                onClick = onCopyLink
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            CircleActionButton(
                                icon = if (isContinue) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                label = if (isContinue) "已在待续" else "加入待续",
                                active = isContinue,
                                onClick = onToggleContinue
                            )
                            CircleActionButton(
                                icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                label = if (isFavorite) "已收藏" else "加入收藏",
                                active = isFavorite,
                                onClick = onToggleFavorite
                            )
                            CircleActionButton(
                                icon = Icons.Default.Public,
                                label = "浏览器",
                                onClick = onOpenInBrowser
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            CircleActionButton(
                                icon = Icons.Default.Edit,
                                label = "快速回复",
                                onClick = onQuickReply
                            )
                            CircleActionButton(
                                icon = Icons.Default.Refresh,
                                label = "刷新本页",
                                onClick = onRefresh
                            )
                            CircleActionButton(
                                icon = Icons.Default.Download,
                                label = "导出文本",
                                onClick = onSaveFullText
                            )
                        }
                    }
                }
            }

            // 底部 4 键翻页控制条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawerBottomKey(
                    icon = Icons.Default.KeyboardArrowUp,
                    desc = "回顶",
                    modifier = Modifier.weight(1f),
                    onClick = onScrollTop
                )
                DrawerBottomKey(
                    icon = Icons.AutoMirrored.Filled.NavigateBefore,
                    desc = "上一页",
                    enabled = detail.currentPage > 1,
                    modifier = Modifier.weight(1f),
                    onClick = { onJumpPage(detail.currentPage - 1) }
                )
                DrawerBottomKey(
                    icon = Icons.AutoMirrored.Filled.NavigateNext,
                    desc = "下一页",
                    enabled = detail.currentPage < detail.totalPages,
                    modifier = Modifier.weight(1f),
                    onClick = { onJumpPage(detail.currentPage + 1) }
                )
                DrawerBottomKey(
                    icon = Icons.AutoMirrored.Filled.LastPage,
                    desc = "末页",
                    enabled = detail.currentPage < detail.totalPages,
                    modifier = Modifier.weight(1f),
                    onClick = { onJumpPage(detail.totalPages) }
                )
            }
        }
    }
}

@Composable
private fun CircleActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(78.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (active) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun DrawerBottomKey(
    icon: ImageVector,
    desc: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 1f else 0.4f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.35f)
            )
        }
    }
}

@Composable
private fun PostFloorCard(
    post: ThreadPost,
    isFollowedAuthor: Boolean,
    onToggleFollow: () -> Unit,
    onQuoteReply: () -> Unit,
    onImageClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = post.author,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                        text = "#${post.position}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(onClick = onToggleFollow) {
                        Icon(
                            imageVector = if (isFollowedAuthor) Icons.Default.PersonRemove else Icons.Default.PersonAdd,
                            contentDescription = "关注作者",
                            tint = if (isFollowedAuthor) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onQuoteReply) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = "引用回复",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (post.dateline.isNotBlank()) {
                Text(
                    text = post.dateline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(10.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            RichPostContent(
                text = post.cleanText,
                imageUrls = post.imageUrls,
                onImageClick = onImageClick
            )
        }
    }
}

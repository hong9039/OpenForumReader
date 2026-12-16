package com.openforum.reader.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openforum.reader.data.local.ReadingStatEntity
import com.openforum.reader.ui.MainViewModel
import com.openforum.reader.ui.theme.forumAccentColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    viewModel: MainViewModel,
    onOpenMixedTimeline: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSelectForum: () -> Unit,
    onOpenBoard: (siteId: Long, fid: String, boardName: String) -> Unit,
    onOpenThread: (siteId: Long, fid: String, tid: String, page: Int) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val sites by viewModel.sites.collectAsState()
    val subscribedBoards by viewModel.timelineBoards.collectAsState()
    val continueList by viewModel.continueBookmarks.collectAsState()
    val favoriteList by viewModel.favoriteBookmarks.collectAsState()
    val readingStats by viewModel.recentReadingStats.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val settings by viewModel.appSettings.collectAsState()

    val siteById = remember(sites) { sites.associateBy { it.id } }
    val latestContinue = continueList.firstOrNull()
    val totalBookmarks = continueList.size + favoriteList.size
    val newRepliesCount = remember(continueList) { continueList.count { it.hasNewReplies } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            ) {
                                append("Open:")
                            }
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Normal
                                )
                            ) {
                                append("Forum")
                            }
                        },
                        fontSize = 23.sp
                    )
                },
                actions = {
                    IconButton(onClick = onOpenMixedTimeline) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "搜索",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenNotifications) {
                        BadgedBox(
                            badge = {
                                if (notifications.isNotEmpty()) {
                                    Badge { Text(notifications.size.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsNone,
                                contentDescription = "通知",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "设置",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenSelectForum,
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(Icons.Default.Add, contentDescription = "选择论坛与板块")
            }
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 顶部整宽：阅读统计与 7 天柱状图卡片
            if (settings.showReadingOverview) {
                item(span = { GridItemSpan(2) }, key = "overview") {
                    DashboardStatsCard(stats = readingStats)
                }
            }

            // 左上卡片：最近待续 / 阅读历史快捷入口
            item(key = "recent_continue") {
                BentoCard(
                    modifier = Modifier.height(104.dp),
                    onClick = {
                        if (latestContinue != null) {
                            onOpenThread(
                                latestContinue.siteId,
                                latestContinue.fid,
                                latestContinue.tid,
                                latestContinue.lastReadPage
                            )
                        } else {
                            onOpenBookmarks()
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = latestContinue?.subject ?: "暂无待续帖子",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val site = latestContinue?.let { siteById[it.siteId] }
                            ForumDotLabel(
                                color = forumAccentColor(
                                    site?.name ?: latestContinue?.siteName.orEmpty(),
                                    site?.engine.orEmpty()
                                ),
                                text = latestContinue?.siteName ?: "阅读记录"
                            )
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 右上卡片：收藏与待续计数
            item(key = "bookmarks_summary") {
                BentoCard(
                    modifier = Modifier.height(104.dp),
                    onClick = onOpenBookmarks
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                    append("Mark")
                                }
                                append(" · 待续收藏")
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$totalBookmarks",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (newRepliesCount > 0) "帖 · $newRepliesCount 更新" else "帖",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (newRepliesCount > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }
            }

            // 第二行左卡片：多源聚合流 (Mix)
            item(key = "mixed_feed") {
                val previewNames = subscribedBoards.take(2).joinToString(" · ") { it.boardName }
                    .ifBlank { "点击查看全部" }
                BentoCard(
                    modifier = Modifier.height(104.dp),
                    onClick = onOpenMixedTimeline
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "聚合信息流",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 重叠彩色圆点
                            Box(modifier = Modifier.width(26.dp).height(12.dp)) {
                                val colors = listOf(Color(0xFFE5CE9E), Color(0xFF8CC084), Color(0xFF8B7BB8))
                                colors.forEachIndexed { idx, c ->
                                    Box(
                                        modifier = Modifier
                                            .offset(x = (idx * 7).dp)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                    )
                                }
                            }
                            Text(
                                text = previewNames,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 其余网格卡片：已订阅的各个论坛板块直达入口
            items(subscribedBoards, key = { "board_${it.siteId}_${it.fid}" }) { sub ->
                val site = siteById[sub.siteId]
                val siteName = site?.name ?: "论坛"
                val dotColor = forumAccentColor(siteName, site?.engine.orEmpty())
                BentoCard(
                    modifier = Modifier.height(104.dp),
                    onClick = { onOpenBoard(sub.siteId, sub.fid, sub.boardName) }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = sub.boardName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        ForumDotLabel(color = dotColor, text = siteName)
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoCard(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun ForumDotLabel(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DashboardStatsCard(stats: List<ReadingStatEntity>) {
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val statMap = remember(stats) { stats.associateBy { it.dateKey } }
    val weekdayChars = remember { listOf("日", "一", "二", "三", "四", "五", "六") }

    val last7Days = remember(statMap) {
        val cal = Calendar.getInstance()
        (6 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = dateFormat.format(c.time)
            val label = if (offset == 0) "今" else weekdayChars[c.get(Calendar.DAY_OF_WEEK) - 1]
            label to (statMap[key]?.threadsRead ?: 0)
        }
    }
    val todayCount = last7Days.lastOrNull()?.second ?: 0
    val totalRead = stats.sumOf { it.threadsRead }
    val avgPerDay = if (last7Days.isNotEmpty()) last7Days.sumOf { it.second } / 7.0 else 0.0
    val maxVal = (last7Days.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    val barInactive = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val barToday = MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "今日 ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$todayCount",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = " 帖",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = String.format(Locale.US, "日均 %.1f · 累计 %d", avgPerDay, totalRead),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier.width(156.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    val slotWidth = size.width / 7f
                    val barWidth = slotWidth * 0.62f
                    last7Days.forEachIndexed { idx, (_, value) ->
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val ratio = value.toFloat() / maxVal.toFloat()
                        val h = (size.height * ratio).coerceAtLeast(6f)
                        drawRoundRect(
                            color = if (idx == 6) barToday else barInactive,
                            topLeft = Offset(left, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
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
}

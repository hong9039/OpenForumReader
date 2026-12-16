package com.openforum.reader.domain.model

enum class ForumEngine(val displayName: String) {
    DISCUZ_X("Discuz! X (如 Stage1st)"),
    DISCUZ_CLASSIC("经典 Discuz! (如 4d4y / HiPDA)"),
    NGA("NGA 玩家社区")
}

data class ForumCategory(
    val catId: String,
    val name: String,
    val boards: List<ForumBoard>
)

data class ForumBoard(
    val siteId: Long,
    val fid: String,
    val name: String,
    val description: String = "",
    val todayPosts: Int = 0,
    val threadsCount: Int = 0,
    val isSubscribedToTimeline: Boolean = false
)

data class ThreadSummary(
    val siteId: Long,
    val siteName: String,
    val fid: String,
    val boardName: String,
    val tid: String,
    val subject: String,
    val author: String,
    val authorId: String,
    val replies: Int,
    val views: Int,
    val lastPostTimeText: String,
    val lastPostTimestamp: Long,
    val isRead: Boolean = false,
    val isContinue: Boolean = false,
    val isFavorite: Boolean = false,
    val isFollowedAuthor: Boolean = false
)

data class ThreadPost(
    val pid: String,
    val author: String,
    val authorId: String,
    val position: Int,
    val dateline: String,
    val rawHtml: String,
    val cleanText: String,
    val quoteText: String? = null,
    val imageUrls: List<String> = emptyList(),
    val isOriginalPoster: Boolean = false
)

data class ThreadDetail(
    val siteId: Long,
    val fid: String,
    val tid: String,
    val subject: String,
    val author: String,
    val authorId: String,
    val totalReplies: Int,
    val currentPage: Int,
    val totalPages: Int,
    val formHash: String,
    val posts: List<ThreadPost>
)

data class LoginResult(
    val success: Boolean,
    val uid: String = "",
    val username: String = "",
    val formHash: String = "",
    val message: String = ""
)

data class ActionResult(
    val success: Boolean,
    val message: String = "",
    val createdTid: String? = null
)

enum class BookmarkType {
    CONTINUE,
    FAVORITE
}

data class ForumNotification(
    val id: String,
    val siteId: Long,
    val siteName: String,
    val title: String,
    val snippet: String,
    val timeText: String,
    val tid: String = "",
    val fid: String = "",
    val isPm: Boolean = false
)

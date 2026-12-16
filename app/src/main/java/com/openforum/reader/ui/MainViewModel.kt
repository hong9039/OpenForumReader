package com.openforum.reader.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openforum.reader.data.local.AppSettings
import com.openforum.reader.data.local.BookmarkEntity
import com.openforum.reader.data.local.FollowedAuthorEntity
import com.openforum.reader.data.local.ForumSiteEntity
import com.openforum.reader.data.local.KeywordRuleEntity
import com.openforum.reader.data.local.ReadingStatEntity
import com.openforum.reader.data.local.SubscribedBoardEntity
import com.openforum.reader.data.local.UserPreferences
import com.openforum.reader.data.repository.ForumRepository
import com.openforum.reader.domain.model.BookmarkType
import com.openforum.reader.domain.model.ForumCategory
import com.openforum.reader.domain.model.ForumEngine
import com.openforum.reader.domain.model.ForumNotification
import com.openforum.reader.domain.model.ThreadDetail
import com.openforum.reader.domain.model.ThreadSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TimelineUiState(
    val isLoading: Boolean = false,
    val threads: List<ThreadSummary> = emptyList(),
    val searchQuery: String = "",
    val onlyFollowedAuthors: Boolean = false,
    val errors: List<String> = emptyList()
)

data class ForumsUiState(
    val selectedSiteId: Long? = null,
    val isLoading: Boolean = false,
    val categories: List<ForumCategory> = emptyList(),
    val error: String? = null
)

data class BoardThreadsUiState(
    val siteId: Long = 0,
    val fid: String = "",
    val boardName: String = "",
    val page: Int = 1,
    val isLoading: Boolean = false,
    val threads: List<ThreadSummary> = emptyList(),
    val error: String? = null
)

data class ThreadDetailUiState(
    val isLoading: Boolean = false,
    val detail: ThreadDetail? = null,
    val isContinue: Boolean = false,
    val isFavorite: Boolean = false,
    val isSubmittingReply: Boolean = false,
    val error: String? = null
)

class MainViewModel(
    private val repo: ForumRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    val appSettings: StateFlow<AppSettings> = prefs.settings

    val sites: StateFlow<List<ForumSiteEntity>> = repo.observeSites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val timelineBoards: StateFlow<List<SubscribedBoardEntity>> = repo.observeTimelineBoards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val keywordRules: StateFlow<List<KeywordRuleEntity>> = repo.observeKeywordRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueBookmarks: StateFlow<List<BookmarkEntity>> = repo.observeBookmarks(BookmarkType.CONTINUE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteBookmarks: StateFlow<List<BookmarkEntity>> = repo.observeBookmarks(BookmarkType.FAVORITE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val followedAuthors: StateFlow<List<FollowedAuthorEntity>> = repo.observeFollowedAuthors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentReadingStats: StateFlow<List<ReadingStatEntity>> = repo.observeRecentReadingStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _notifications = MutableStateFlow<List<ForumNotification>>(emptyList())
    val notifications: StateFlow<List<ForumNotification>> = _notifications.asStateFlow()

    private val _isLoadingNotifications = MutableStateFlow(false)
    val isLoadingNotifications: StateFlow<Boolean> = _isLoadingNotifications.asStateFlow()

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        prefs.update(transform)
    }

    fun toggleFollowAuthor(siteId: Long, authorName: String, authorId: String = "") {
        viewModelScope.launch {
            val followed = repo.toggleFollowAuthor(siteId, authorName, authorId)
            showMessage(if (followed) "已关注作者：$authorName" else "已取消关注：$authorName")
        }
    }

    fun toggleOnlyFollowedAuthors() {
        _timelineState.update { it.copy(onlyFollowedAuthors = !it.onlyFollowedAuthors) }
        refreshTimeline()
    }

    fun refreshNotifications() {
        viewModelScope.launch {
            _isLoadingNotifications.value = true
            _notifications.value = runCatching { repo.fetchAllNotifications() }.getOrDefault(emptyList())
            _isLoadingNotifications.value = false
        }
    }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { repo.exportBackupJson() }
                .onSuccess { onReady(it) }
                .onFailure { showMessage("导出失败：${it.message}") }
        }
    }

    fun importBackup(rawJson: String) {
        viewModelScope.launch {
            runCatching { repo.importBackupJson(rawJson) }
                .onSuccess { count -> showMessage("已成功导入 $count 条记录") }
                .onFailure { showMessage("导入失败，请检查 JSON 格式：${it.message}") }
        }
    }

    private val _timelineState = MutableStateFlow(TimelineUiState())
    val timelineState: StateFlow<TimelineUiState> = _timelineState.asStateFlow()

    private val _forumsState = MutableStateFlow(ForumsUiState())
    val forumsState: StateFlow<ForumsUiState> = _forumsState.asStateFlow()

    private val _boardThreadsState = MutableStateFlow(BoardThreadsUiState())
    val boardThreadsState: StateFlow<BoardThreadsUiState> = _boardThreadsState.asStateFlow()

    private val _threadDetailState = MutableStateFlow(ThreadDetailUiState())
    val threadDetailState: StateFlow<ThreadDetailUiState> = _threadDetailState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isCheckingContinue = MutableStateFlow(false)
    val isCheckingContinue: StateFlow<Boolean> = _isCheckingContinue.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- 站点与账号 ---

    fun getLoginPageUrl(site: ForumSiteEntity): String = repo.getLoginPageUrl(site)

    fun addSite(name: String, baseUrl: String, engine: ForumEngine = ForumEngine.DISCUZ_X) {
        if (name.isBlank() || baseUrl.isBlank()) {
            showMessage("请填写站点名称和网址")
            return
        }
        viewModelScope.launch {
            val id = repo.addSite(name, baseUrl, engine)
            showMessage("已添加站点：$name")
            if (_forumsState.value.selectedSiteId == null) {
                selectSiteAndLoadBoards(id)
            }
        }
    }

    fun restorePresetSites() {
        viewModelScope.launch {
            repo.seedDefaultSitesIfEmpty()
            showMessage("已恢复 NGA / Stage1st / 4d4y 预置站点")
        }
    }

    fun deleteSite(siteId: Long) {
        viewModelScope.launch {
            repo.deleteSite(siteId)
            if (_forumsState.value.selectedSiteId == siteId) {
                _forumsState.update { it.copy(selectedSiteId = null, categories = emptyList()) }
            }
            showMessage("已移除站点")
        }
    }

    fun loginWithPassword(siteId: Long, username: String, password: String) {
        viewModelScope.launch {
            val res = runCatching { repo.loginWithPassword(siteId, username, password) }
                .getOrElse { return@launch showMessage("登录异常：${it.message}") }
            showMessage(res.message)
        }
    }

    fun loginWithCookie(siteId: Long, rawCookie: String) {
        viewModelScope.launch {
            val res = runCatching { repo.loginWithCookie(siteId, rawCookie) }
                .getOrElse { return@launch showMessage("验证异常：${it.message}") }
            showMessage(res.message)
        }
    }

    fun logout(siteId: Long) {
        viewModelScope.launch {
            repo.logout(siteId)
            showMessage("已退出登录")
        }
    }

    // --- 聚合时间线与关键词 ---

    fun updateTimelineSearch(query: String) {
        _timelineState.update { it.copy(searchQuery = query) }
    }

    fun refreshTimeline() {
        viewModelScope.launch {
            _timelineState.update { it.copy(isLoading = true, errors = emptyList()) }
            val result = runCatching {
                repo.fetchAggregatedTimeline(
                    searchQuery = _timelineState.value.searchQuery,
                    onlyFollowedAuthors = _timelineState.value.onlyFollowedAuthors
                )
            }
            result.onSuccess { (threads, errors) ->
                _timelineState.update {
                    it.copy(isLoading = false, threads = threads, errors = errors)
                }
            }.onFailure { err ->
                _timelineState.update {
                    it.copy(isLoading = false, errors = listOf(err.message ?: "刷新失败"))
                }
            }
        }
    }

    fun addKeywordRule(keyword: String, isExclude: Boolean) {
        viewModelScope.launch {
            repo.addKeywordRule(keyword, isExclude)
            refreshTimeline()
        }
    }

    fun deleteKeywordRule(id: Long) {
        viewModelScope.launch {
            repo.deleteKeywordRule(id)
            refreshTimeline()
        }
    }

    // --- 板块浏览与订阅 ---

    fun selectSiteAndLoadBoards(siteId: Long) {
        viewModelScope.launch {
            _forumsState.update { it.copy(selectedSiteId = siteId, isLoading = true, error = null) }
            runCatching { repo.fetchForumIndex(siteId) }
                .onSuccess { categories ->
                    _forumsState.update { it.copy(isLoading = false, categories = categories) }
                }
                .onFailure { err ->
                    _forumsState.update {
                        it.copy(isLoading = false, categories = emptyList(), error = err.message ?: "加载板块失败")
                    }
                }
        }
    }

    fun toggleBoardSubscription(siteId: Long, fid: String, boardName: String, currentlySubscribed: Boolean) {
        viewModelScope.launch {
            repo.toggleBoardSubscription(siteId, fid, boardName, currentlySubscribed)
            showMessage(if (currentlySubscribed) "已从聚合时间线移除：$boardName" else "已加入聚合时间线：$boardName")
        }
    }

    fun loadBoardThreads(siteId: Long, fid: String, boardName: String, page: Int = 1) {
        viewModelScope.launch {
            _boardThreadsState.update {
                it.copy(siteId = siteId, fid = fid, boardName = boardName, page = page, isLoading = true, error = null)
            }
            runCatching { repo.fetchBoardThreads(siteId, fid, boardName, page) }
                .onSuccess { (resolvedName, threads) ->
                    _boardThreadsState.update {
                        it.copy(isLoading = false, boardName = resolvedName, threads = threads)
                    }
                }
                .onFailure { err ->
                    _boardThreadsState.update {
                        it.copy(isLoading = false, error = err.message ?: "加载帖子列表失败")
                    }
                }
        }
    }

    fun createThread(siteId: Long, fid: String, subject: String, message: String, onSuccess: () -> Unit) {
        if (subject.isBlank() || message.isBlank()) {
            showMessage("标题和正文不能为空")
            return
        }
        viewModelScope.launch {
            val res = repo.createThread(siteId, fid, subject.trim(), message.trim())
            showMessage(res.message)
            if (res.success) {
                onSuccess()
                val cur = _boardThreadsState.value
                if (cur.siteId == siteId && cur.fid == fid) {
                    loadBoardThreads(siteId, fid, cur.boardName, 1)
                }
            }
        }
    }

    // --- 帖子详情、回复与本地待续/收藏 ---

    fun loadThreadDetail(siteId: Long, fid: String, tid: String, page: Int = 1) {
        viewModelScope.launch {
            _threadDetailState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                repo.fetchThreadDetail(
                    siteId = siteId,
                    fid = fid,
                    tid = tid,
                    page = page,
                    markReadOnOpen = prefs.settings.value.markReadOnOpen
                )
            }
                .onSuccess { detail ->
                    val isCont = continueBookmarks.value.any { it.siteId == siteId && it.tid == tid }
                    val isFav = favoriteBookmarks.value.any { it.siteId == siteId && it.tid == tid }
                    _threadDetailState.update {
                        it.copy(
                            isLoading = false,
                            detail = detail,
                            isContinue = isCont,
                            isFavorite = isFav
                        )
                    }
                }
                .onFailure { err ->
                    _threadDetailState.update {
                        it.copy(isLoading = false, error = err.message ?: "加载帖子失败")
                    }
                }
        }
    }

    fun sendReply(message: String, quotePid: String? = null, onSuccess: () -> Unit = {}) {
        val detail = _threadDetailState.value.detail ?: return
        if (message.isBlank()) {
            showMessage("回复内容不能为空")
            return
        }
        viewModelScope.launch {
            _threadDetailState.update { it.copy(isSubmittingReply = true) }
            val res = repo.sendReply(
                siteId = detail.siteId,
                fid = detail.fid,
                tid = detail.tid,
                message = message.trim(),
                formHash = detail.formHash,
                quotePid = quotePid
            )
            _threadDetailState.update { it.copy(isSubmittingReply = false) }
            showMessage(res.message)
            if (res.success) {
                onSuccess()
                loadThreadDetail(detail.siteId, detail.fid, detail.tid, detail.totalPages)
            }
        }
    }

    fun toggleBookmarkFromThread(type: BookmarkType) {
        val detail = _threadDetailState.value.detail ?: return
        viewModelScope.launch {
            val siteName = repo.getSite(detail.siteId)?.name ?: "论坛"
            val added = repo.toggleBookmark(
                siteId = detail.siteId,
                siteName = siteName,
                fid = detail.fid,
                boardName = "",
                tid = detail.tid,
                subject = detail.subject,
                author = detail.author,
                replies = detail.totalReplies,
                page = detail.currentPage,
                type = type
            )
            _threadDetailState.update {
                when (type) {
                    BookmarkType.CONTINUE -> it.copy(isContinue = added)
                    BookmarkType.FAVORITE -> it.copy(isFavorite = added)
                }
            }
            val label = if (type == BookmarkType.CONTINUE) "待续" else "收藏"
            showMessage(if (added) "已加入$label（本地无上限）" else "已移出$label")
        }
    }

    fun toggleBookmarkFromSummary(thread: ThreadSummary, type: BookmarkType) {
        viewModelScope.launch {
            val added = repo.toggleBookmark(
                siteId = thread.siteId,
                siteName = thread.siteName,
                fid = thread.fid,
                boardName = thread.boardName,
                tid = thread.tid,
                subject = thread.subject,
                author = thread.author,
                replies = thread.replies,
                page = 1,
                type = type
            )
            val label = if (type == BookmarkType.CONTINUE) "待续" else "收藏"
            showMessage(if (added) "已加入$label" else "已移出$label")
            _timelineState.update { state ->
                state.copy(
                    threads = state.threads.map {
                        if (it.siteId == thread.siteId && it.tid == thread.tid) {
                            when (type) {
                                BookmarkType.CONTINUE -> it.copy(isContinue = added)
                                BookmarkType.FAVORITE -> it.copy(isFavorite = added)
                            }
                        } else it
                    }
                )
            }
        }
    }

    fun toggleReadStatus(thread: ThreadSummary) {
        viewModelScope.launch {
            repo.toggleReadStatus(thread.siteId, thread.tid, thread.isRead, thread.replies)
            _timelineState.update { state ->
                state.copy(
                    threads = state.threads.map {
                        if (it.siteId == thread.siteId && it.tid == thread.tid) {
                            it.copy(isRead = !thread.isRead)
                        } else it
                    }
                )
            }
        }
    }

    fun removeBookmark(siteId: Long, tid: String, type: BookmarkType) {
        viewModelScope.launch {
            repo.removeBookmark(siteId, tid, type)
            showMessage("已移除")
        }
    }

    fun checkContinueUpdates() {
        viewModelScope.launch {
            _isCheckingContinue.value = true
            val count = repo.checkContinueUpdates()
            _isCheckingContinue.value = false
            showMessage(if (count > 0) "发现 $count 个待续帖子有新回复" else "所有待续帖子均已是最新")
        }
    }

    class Factory(
        private val repo: ForumRepository,
        private val prefs: UserPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repo, prefs) as T
        }
    }
}

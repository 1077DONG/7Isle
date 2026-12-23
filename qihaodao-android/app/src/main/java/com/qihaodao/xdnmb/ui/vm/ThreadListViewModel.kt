package com.qihaodao.xdnmb.ui.vm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.ForumGroup
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.TimelineDto
import com.qihaodao.xdnmb.data.model.isByThreadOwner
import com.qihaodao.xdnmb.data.model.realTitle
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.net.NmbException
import com.qihaodao.xdnmb.data.net.PageAction
import com.qihaodao.xdnmb.data.net.PageTracker
import com.qihaodao.xdnmb.data.net.REPLIES_PER_PAGE
import com.qihaodao.xdnmb.data.net.TIPS_POST_ID
import com.qihaodao.xdnmb.data.net.fillKnownReplyCounts
import com.qihaodao.xdnmb.data.net.mergeFeedRefresh
import com.qihaodao.xdnmb.data.net.mergeThreadPage
import com.qihaodao.xdnmb.data.net.pageVerdict
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.math.ceil
import kotlin.math.max


/**
 * 一页的过滤结果（1.3.3c）。
 *
 * [rawCount] 是服务端给的条数，[items] 是滤掉屏蔽内容之后的条目。
 * 分页判定要同时看这两个数，见 [pageVerdict]。
 */
private data class FilteredPage(val rawCount: Int, val items: List<ThreadDto>)

class ThreadListViewModel(private val container: AppContainer) : ViewModel() {

    var source by mutableStateOf<ListSource>(ListSource.Forum(4L, "综合版1"))
        private set
    var state by mutableStateOf(ThreadListState())
        private set

    private val seenIds = HashSet<Long>()
    private var job: Job? = null

    /**
     * 连续「这一整页都已在列表里」的次数（1.3.3）。
     *
     * 大版块翻页期间若有几十个新串顶上来，页码会整体偏移，下一页取回的可能全是见过的；
     * 以前一页全重复就判定到底，用户会突然翻不动。连续两页如此才算。
     *
     * 规则本身在 [PageTracker] 里，与订阅页共用一份（1.3.4h 起）。
     */
    private val pageTracker = PageTracker()

    fun load(next: ListSource) {
        if (source.key == next.key && state.items.isNotEmpty()) return
        source = next
        restart()
    }

    fun forceLoad(next: ListSource) {
        source = next
        restart()
    }

    fun refresh() = restart(refreshing = true)

    /**
     * 屏蔽之后**立刻**从当前列表里移除，不等下一次刷新（1.2.2b）。
     *
     * 不这么做的话，用户屏蔽完回头一看那人还在列表上，会以为没生效——
     * 因为增量刷新是「合并」，旧条目本来就不会自己消失。
     */
    fun dropThread(tid: Long) {
        state = state.copy(items = state.items.filterNot { it.id == tid })
    }

    fun dropByCookie(userHash: String) {
        val key = userHash.trim().lowercase()
        if (key.isEmpty()) return
        state = state.copy(
            items = state.items.filterNot { it.userHash?.trim()?.lowercase() == key },
        )
    }

    private fun restart(refreshing: Boolean = false) {
        job?.cancel()
        seenIds.clear()
        pageTracker.reset()
        state = ThreadListState(loading = true, refreshing = refreshing)
        job = viewModelScope.launch {
            try {
                val page = fetchFiltered(1)
                page.items.forEach { seenIds.add(it.id) }
                state = state.copy(
                    items = page.items,
                    loadedPages = 1,
                    loading = false,
                    refreshing = false,
                    error = null,
                    // 只有服务端这一页本身是空的才算到底。被屏蔽规则滤空不算（1.3.3c）：
                    // 那是用户自己不想看，不代表站点没有内容。
                    endReached = page.rawCount == 0,
                )
            } catch (t: Throwable) {
                // 被新请求取消的旧任务不是错误：静默退出，别让「canceled」闪上屏（1.3.5）
                if (t.isCancellationLike()) return@launch
                state = state.copy(loading = false, refreshing = false, error = t.readable())
            }
        }
    }

    fun loadMore() {
        val current = state
        if (current.loading || current.loadingMore || current.refreshing) return
        if (current.endReached || current.items.isEmpty()) return
        if (current.loadedPages >= MAX_PAGES) {
            state = current.copy(endReached = true)
            return
        }
        val nextPage = current.loadedPages + 1
        state = current.copy(loadingMore = true)
        job = viewModelScope.launch {
            try {
                val page = fetchFiltered(nextPage)
                val merged = mergeThreadPage(seenIds, page.items)
                val verdict = pageVerdict(page.rawCount, page.items.size, merged.fresh.size)
                when (pageTracker.decide(verdict)) {
                    // 服务端这一页没有内容，或连续两页全是见过的串：到底了
                    PageAction.End -> {
                        state = state.copy(loadingMore = false, endReached = true)
                    }
                    // 这一页不产出内容（被屏蔽规则滤空，或重复页还没到两次）：只前进一页
                    PageAction.Skip -> {
                        state = state.copy(loadedPages = nextPage, loadingMore = false)
                    }
                    PageAction.Append -> {
                        state = state.copy(
                            items = state.items + merged.fresh,
                            loadedPages = nextPage,
                            loadingMore = false,
                            error = null,
                        )
                    }
                }
            } catch (t: Throwable) {
                if (t.isCancellationLike()) return@launch
                state = state.copy(loadingMore = false, error = t.readable())
            }
        }
    }

    fun consumeError() {
        state = state.copy(error = null)
    }

    private suspend fun fetch(page: Int): List<ThreadDto> = when (val s = source) {
        is ListSource.Forum -> container.api.getForumThreads(s.fid, page)
        is ListSource.Timeline -> container.api.getTimelineThreads(s.id, page)
    }

    /**
     * 拉一页并按屏蔽名单过滤。
     *
     * 两种屏蔽的作用范围不同：
     * - **单串**：贯穿所有列表，版块页与时间线都要滤。
     * - **来源版块**：只有时间线才有这个概念——时间线是多个版块的合成流，
     *   用户在这里决定「哪些版块的内容不要出现在这条线上」。**版块页不滤**：
     *   它本身就是单一版块，把整页滤空对用户没有任何意义。
     *
     * 顺便把这一页里出现过的来源版块记下来，供「管理来源版块」弹窗当候选。
     *
     * 返回 [FilteredPage] 而不是 `List`（1.3.3c）：过滤会把整页滤空，
     * 而「整页被滤空」与「服务端没有这一页」在分页语义上完全不同——
     * 前者还要继续往后翻，后者才是到底。只传过滤后的列表就分不出这两种情况。
     */
    private suspend fun fetchFiltered(page: Int): FilteredPage {
        val raw = fetch(page)
        val current = source
        val hiddenBoards = when (current) {
            is ListSource.Forum -> emptySet()
            is ListSource.Timeline -> {
                container.blocks.rememberSourceBoards(current.id, raw.mapNotNull { it.fid })
                container.blocks.blockedBoardIdsFlowFor(current.id).first()
            }
        }
        val blockedThreads = container.blocks.blockedThreadsFlow.first().map { it.tid }.toSet()
        // 屏蔽的饼干（1.2.2b）：由该饼干发布的串不再出现在列表里
        val blockedCookies = container.blocks.blockedCookieHashesFlow.first()
        if (blockedThreads.isEmpty() && hiddenBoards.isEmpty() && blockedCookies.isEmpty()) {
            return FilteredPage(raw.size, raw)
        }
        val shown = raw.filter { thread ->
            thread.id !in blockedThreads &&
                (thread.fid ?: -1L) !in hiddenBoards &&
                !isCookieBlocked(thread.userHash, blockedCookies)
        }
        return FilteredPage(raw.size, shown)
    }
}

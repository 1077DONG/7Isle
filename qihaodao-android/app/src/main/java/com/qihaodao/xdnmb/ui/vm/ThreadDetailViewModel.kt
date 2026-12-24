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
import com.qihaodao.xdnmb.ui.common.UpdateWatch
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


class ThreadDetailViewModel(private val container: AppContainer) : ViewModel() {

    var tid by mutableStateOf(0L)
        private set
    var thread by mutableStateOf<ThreadDto?>(null)
        private set
    var page by mutableStateOf(1)
        private set
    var totalPages by mutableStateOf(1)
        private set
    var replies by mutableStateOf<List<PostDto>>(emptyList())
        private set
    var tips by mutableStateOf<PostDto?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var endReached by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var onlyPo by mutableStateOf(false)
    var subscribed by mutableStateOf<Boolean?>(null)
        private set
    var scrollTarget by mutableStateOf<Long?>(null)
        private set
    var toast by mutableStateOf<String?>(null)

    /** 当前串所属版块名，浏览记录里要用 */
    var forumName by mutableStateOf("")

    /** >>No.xxxx 的小窗预览状态 */
    var quotePreview by mutableStateOf<PostDto?>(null)
        private set
    var quoteLoading by mutableStateOf(false)
        private set
    var quoteError by mutableStateOf<String?>(null)
        private set

    /**
     * 当前小窗里这条**本身就是一个串**（串首）——只有这种才能「打开原帖」。
     *
     * `Api/ref` / `Api/thread` 都不返回 `resto`（实测），所以这个判断只能由
     * [NmbApi.getRefKind] 探出来，不能靠字段。
     */
    var quoteIsThreadHead by mutableStateOf(false)
        private set

    /**
     * 引用小窗里要不要标 PO（1.3.4e）。
     *
     * 不能只看 [PostDto.isPo]：本串已载入的楼层走本地对象，`admin` 有值；
     * 但从 `Api/ref` 取回来的那条往往没有这个字段，于是「回应区有 PO、引用小窗没有」。
     * 判定口径见 [isByThreadOwner]：先按「与串首同一块饼干」比，再退到 `admin` 标记。
     */
    val quotePostIsPo: Boolean
        get() {
            val post = quotePreview ?: return false
            return isByThreadOwner(post.userHash, op?.userHash, post.admin)
        }

    /** 小窗往回退的栈：被引用的那条自己也带引用时，能一层层点下去再退回来。 */
    private val quoteBackStack = ArrayList<QuoteEntry>()

    /** 回退栈的一格：内容 + 它是不是串首（回退时状态要一起还原）。 */
    private data class QuoteEntry(val post: PostDto, val isThreadHead: Boolean)

    /** 还能往回退几层，0 表示当前是最初点开的那条。 */
    var quoteBackSteps by mutableStateOf(0)
        private set

    private var job: Job? = null
    private var quoteJob: Job? = null
    private val pageCache = mutableMapOf<Int, List<PostDto>>()

    /** 已并入列表的回应 id，跨页去重用 */
    private val seenIds = HashSet<Long>()

    /** 楼主的饼干标识，用来判断谁是 PO */
    val poUserHash: String?
        get() = thread?.userHash?.takeIf { it.isNotBlank() }

    /**
     * 只看 PO = 只显示楼主的回应，而不是「只显示主帖」。
     * 岛上同一个饼干发的内容 user_hash 相同，据此筛选。
     * 注意这是**在已载入的回应里筛选**，不是服务端视图。
     */
    fun isPo(post: PostDto): Boolean {
        val po = poUserHash ?: return false
        return post.userHash.equals(po, ignoreCase = true)
    }

    /** 屏蔽的饼干（1.2.2b）。由仓库流同步进来，界面不必每次自己去读。 */
    private var blockedCookieHashes: Set<String> = emptySet()

    val visibleReplies: List<PostDto>
        get() {
            val shown = replies.filter { !isCookieBlocked(it.userHash, blockedCookieHashes) }
            return if (onlyPo) shown.filter { isPo(it) } else shown
        }

    /** 进入串时把屏蔽名单读一次；之后名单变化靠界面重建时重新读。 */
    fun refreshBlockedCookies() {
        viewModelScope.launch {
            blockedCookieHashes = container.blocks.blockedCookieHashesFlow.first()
        }
    }

    val op: PostDto?
        get() = thread?.let {
            PostDto(
                id = it.id,
                fid = it.fid,
                resto = 0,
                userHash = it.userHash,
                name = it.name,
                title = it.title,
                content = it.content,
                img = it.img,
                ext = it.ext,
                now = it.now,
                sage = it.sage,
                admin = it.admin,
                replyCount = it.replyCount,
            )
        }

    fun open(tid: Long, page: Int = 1, forumName: String = "", openLatest: Boolean = false) {
        if (forumName.isNotBlank()) this.forumName = forumName
        val isNewThread = this.tid != tid
        if (isNewThread) {
            this.tid = tid
            pageCache.clear()
            pageOfPost.clear()
            thread = null
            replies = emptyList()
            subscribed = null
            quotePreview = null
            seenIds.clear()
            endReached = false
            visibleAnchor = null
            this.page = 1
            startPage = 1
            // 「只看 PO」只对当前串有效：换串后回到全部回应（1.3.0a）。
            // 以前只在进串时重置，换串沿用上一次的筛选，用户会以为回应丢了。
            onlyPo = false
            maxPageReached = 1
            totalPages = 1
        }

        // 恢复期间禁止任何阅读位置上报：列表重建的瞬间最上面是旧内容，
        // 不拦的话「楼主编号」会被当成当前位置写回去，把真正的锚点冲掉
        // （竖屏重进定位失效、不同来源位置不一致的根因）。
        // open() 在组合后的首个协程里同步执行，早于首帧布局，这个时序是安全的。
        restoring = true

        if (openLatest) onlyPo = false
        if (isNewThread || thread == null) {
            restoreOnFirstEntry(tid, preferLatest = openLatest)
        }

        viewModelScope.launch {
            subscribed = container.history.isSubscribed(tid)

            if (!isNewThread && thread != null) {
                if (openLatest) {
                    // 从更新 / 公告弹窗「前往发布串最新回复」：同一串已在栈里也强制去最后一页最新楼。
                    jumpToLatest()
                } else {
                    // 回到本串：列表还在，只是滚动位置的持有者没了，停回原来看的那一楼
                    restoreAnchor()
                }
                return@launch
            }
        }
    }

    /** 取当前回应数 → 最后一页 → 定位到最新一条真实回应；不复用旧阅读位置。 */
    private suspend fun loadLatestPage() {
        val probed = runCatching { container.api.getThreadReplyCountOrNull(tid) }.getOrNull()
            ?.takeIf { it >= 0 }
        val dto: ThreadDto
        val lastPage: Int
        if (probed != null) {
            lastPage = UpdateWatch.pageOf(probed).coerceAtLeast(1)
            dto = container.api.getThread(tid, lastPage)
        } else {
            // 回应数探针失败时退回先读第 1 页拿 ReplyCount，再决定最后一页。
            val first = container.api.getThread(tid, 1)
            lastPage = UpdateWatch.pageOf(first.replyCount ?: first.replies.size).coerceAtLeast(1)
            dto = if (lastPage <= 1) first else container.api.getThread(tid, lastPage)
        }
        applyPage(dto, lastPage, append = false)
        val newest = dto.replies.lastOrNull { it.id != TIPS_POST_ID }?.id
        setScrollTarget(newest ?: tid)
    }

    /** 同一串已载入时，从弹窗要求直达最新回复（1.3.22）。 */
    private fun jumpToLatest() {
        job?.cancel()
        loading = true
        error = null
        job = viewModelScope.launch {
            try {
                loadLatestPage()
            } catch (t: Throwable) {
                if (!t.isCancellationLike()) error = t.readable()
            } finally {
                loading = false
                if (scrollTarget == null) restoring = false
            }
        }
    }

    /**
     * 第一次进这个串：按浏览记录恢复阅读位置。
     *
     * 不再「先拉第 1 页再跳」——记了页码就直接以锚点页为起点建列表；
     * 页码漂移（删楼）时降级为二分查找；只有楼号的旧记录也走二分；
     * 都找不到就回第 1 页。
     */
    private fun restoreOnFirstEntry(tid: Long, preferLatest: Boolean = false) {
        job?.cancel()
        loading = true
        error = null
        job = viewModelScope.launch {
            if (preferLatest) {
                try {
                    loadLatestPage()
                } catch (t: Throwable) {
                    if (!t.isCancellationLike()) error = t.readable()
                } finally {
                    loading = false
                    if (scrollTarget == null) restoring = false
                }
                return@launch
            }
            val pos = runCatching { container.history.lastReadPosition(tid) }.getOrNull()
            // 先垫上上次的快照（1.3.1e）。
            //
            // 为什么不是「有缓存就不发请求」：串会变长，缓存永远只是旧的。
            // 正确的顺序是「先给内容、再补齐」——站点服务器很脆弱，502 时
            // 这一屏就是用户能看到的全部，而且它能把阅读位置一起定位回去。
            // 只在缓存页与上次停留页一致时才用：页对不上时先显示第 3 页、
            // 再跳到第 5 页，比直接等第 5 页更难受。
            val wantPage = if (pos != null && pos.page > 0) pos.page else 1
            val cachedShown = showCachedPage(tid, wantPage)
            if (cachedShown) {
                loading = false
                if (pos != null && hasPost(pos.postId)) setScrollTarget(pos.postId, pos.offset)
            }
            try {
                when {
                    pos == null || pos.postId == tid -> {
                        applyPage(container.api.getThread(tid, 1), 1, append = false)
                        // 锚点就是楼主帖本身：滚回第 0 项（楼主帖），楼内偏移一并还原
                        if (pos != null) setScrollTarget(tid, pos.offset)
                    }
                    pos.page > 0 -> {
                        applyPage(container.api.getThread(tid, pos.page), pos.page, append = false)
                        when {
                            hasPost(pos.postId) -> setScrollTarget(pos.postId, pos.offset)
                            // 页码漂移：用二分重新定位
                            else -> {
                                val located = locatePage(pos.postId)
                                if (located != null) {
                                    applyPage(container.api.getThread(tid, located), located, append = false)
                                    if (hasPost(pos.postId)) setScrollTarget(pos.postId, pos.offset)
                                } else {
                                    toast = "上次读到的楼层已不在本串"
                                }
                            }
                        }
                    }
                    else -> {
                        // 旧版记录只有楼号：先拉第 1 页拿总页数，再二分定位
                        applyPage(container.api.getThread(tid, 1), 1, append = false)
                        if (hasPost(pos.postId)) {
                            setScrollTarget(pos.postId, pos.offset)
                        } else {
                            val located = locatePage(pos.postId)
                            if (located != null && located != 1) {
                                applyPage(container.api.getThread(tid, located), located, append = false)
                            }
                            if (located != null && hasPost(pos.postId)) {
                                setScrollTarget(pos.postId, pos.offset)
                            } else if (located == null) {
                                toast = "上次读到的楼层已不在本串"
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                // 被取消（换页 / 离开串）不是错误：静默退出，内容保持原样（1.3.5）
                if (!t.isCancellationLike() && !cachedShown) {
                    // 缓存已经垫上了就别把整页换成报错：那条内容还能读。
                    // 也不提示「显示的是上次的内容」——用户明确要求不要这条提示
                    // （2026-10-23）：进串看到内容就行，多说一句只是噪音。
                    error = t.readable()
                }
            } finally {
                loading = false
                // 没有可兑现的滚动目标时，就地结束恢复态，恢复阅读位置上报
                if (scrollTarget == null) restoring = false
            }
        }
    }

    /**
     * 用磁盘缓存先把上一次的那一页垫出来（1.3.1e）。
     *
     * 返回是否真的垫上了：调用方据此决定「网络失败」是该报错还是该提示。
     * 只认同一页——见 [restoreOnFirstEntry] 里的说明。
     */
    private suspend fun showCachedPage(tid: Long, wantPage: Int): Boolean {
        val entry = runCatching { container.threadCache.load(tid) }.getOrNull() ?: return false
        if (entry.thread.id != tid || entry.page != wantPage) return false
        val raw = entry.thread.replies
        val real = raw.filterNot { it.id == TIPS_POST_ID }
        pageCache[entry.page] = real
        thread = entry.thread
        tips = raw.firstOrNull { it.id == TIPS_POST_ID }
        page = entry.page
        startPage = entry.page
        totalPages = max(entry.totalPages, 1)
        seenIds.clear()
        pageOfPost.clear()
        real.forEach {
            seenIds.add(it.id)
            pageOfPost[it.id] = entry.page
        }
        replies = real
        endReached = real.isEmpty()
        // 刻意不调用 recordVisit / markFeedSeen：
        // 前者会把访问时间改成现在，后者会拿**旧的** ReplyCount 去清掉订阅的「+N」，
        // 而用户其实还没看到那些新回应。等网络那一页回来后由 applyPage 正常写。
        return real.isNotEmpty() || entry.thread.content != null
    }

    /** 把刚载入的一页写进磁盘缓存（1.3.1e）。失败不影响阅读。 */
    private fun saveThreadCache(dto: ThreadDto, pageNum: Int) {
        viewModelScope.launch {
            runCatching {
                container.threadCache.save(
                    com.qihaodao.xdnmb.data.store.ThreadCacheEntry(
                        tid = dto.id,
                        page = pageNum,
                        totalPages = totalPages,
                        savedAt = System.currentTimeMillis(),
                        thread = dto,
                    )
                )
            }
        }
    }

    /**
     * 当前屏幕上最上面那一楼。
     *
     * 和落盘的浏览记录分开：浏览记录是用来「下次再进来接着看」的，
     * 这个只在本次会话里用，负责「刷新 / 发完回复之后停回原地」。
     */
    private var visibleAnchor: Long? = null

    /** 锚点那一楼被屏幕上门边缘吃掉的高度（像素），恢复时用来还原到同一个像素位置 */
    private var anchorOffset: Int = 0

    private var lastNotedPost: Long? = null
    private var lastNotedOffset: Int = -1

    /**
     * 界面在兑现 [scrollTarget] 时要带的楼内偏移。
     * 只有「按阅读位置恢复」会给出非 0 值；定位引用 / 跳页一律为 0（顶到最上面）。
     */
    var scrollOffsetTarget by mutableStateOf(0)
        private set

    /** 设定滚动目标及其楼内偏移。 */
    private fun setScrollTarget(postId: Long, offset: Int = 0) {
        scrollOffsetTarget = offset.coerceAtLeast(0)
        scrollTarget = postId
    }

    /**
     * 恢复阅读位置的窗口期。为 true 时 [noteReading] 不上报：
     * 列表重建 / 滚动动画期间的「最上面一楼」是过场内容，不是用户真在读的位置。
     * 由 [open] 置位，滚动目标兑现（[consumeScrollTarget]）或恢复失败时解除。
     */
    var restoring by mutableStateOf(false)
        private set

    /** 已载入列表的起始页码：定位恢复 / 跳页后不再从第 1 页开始，顶部要能向前翻 */
    var startPage by mutableStateOf(1)
        private set

    /**
     * 已经成功取到过的最大页码。
     *
     * 为什么需要它（1.3.0a）：站点的 `ReplyCount` 是滞后的——用户已经能打开第 3 页，
     * 说明服务端确有这一页，但 `ReplyCount` 还按两页的量算，于是 `totalPages` 算成 2，
     * 界面上出现「第 3 页 / 共 2 页」。页数是"取到过的事实"压过"滞后的计数"。
     */
    private var maxPageReached = 1

    /**
     * 刷新时发现末尾离得太远（中间隔着很多页）时说给用户的一句话。
     *
     * 不在列表中间硬拼出一段空洞，也不另外做一个「跳到最后一页」的按钮：
     * 站点自带跳页，把这个页号告诉用户，他自己一步就能过去。
     */
    var tailNotice by mutableStateOf<String?>(null)

    /** 每楼所在页码，持久化阅读位置时一并记下，恢复时免二分 */
    private val pageOfPost = HashMap<Long, Int>()

    /** 某一楼在第几页。界面拿它算「视线所在页」（1.3.0a）。 */
    fun pageOf(postId: Long): Int? = pageOfPost[postId]

    /**
     * 记下当前读到哪一楼。
     *
     * 同时干两件事：更新内存里的锚点（刷新用），以及落盘到浏览记录（下次进串用）。
     * 只在楼号真的变了才写盘，滚动过程中不会一直落盘。
     */
    fun noteReading(postId: Long?) = noteReading(postId, 0)

    /**
     * 记下当前读到哪一楼，以及这一楼**被上边缘吃掉的高度**（像素）。
     *
     * 同时干两件事：更新内存里的锚点（刷新用），以及落盘到浏览记录（下次进串用）。
     * 只在「楼号 + 偏移」真的变了才写盘，滚动过程中不会一直落盘。
     *
     * [offset] 很关键：竖屏一楼常常比一屏还高，如果恢复时只会把整楼顶到屏幕
     * 最上面，用户就会退回半屏之前读过的地方——这就是「定位不准」。
     */
    fun noteReading(postId: Long?, offset: Int) {
        val id = postId ?: return
        val px = offset.coerceAtLeast(0)
        if (restoring || tid == 0L) return
        if (id == lastNotedPost && px == lastNotedOffset) return
        lastNotedPost = id
        lastNotedOffset = px
        visibleAnchor = id
        anchorOffset = px
        val onPage = if (id == tid) 1 else (pageOfPost[id] ?: page)
        viewModelScope.launch { container.history.setLastRead(tid, id, onPage, px) }
    }

    /** 这个楼号是不是本串的（楼主也算）。 */
    private fun hasPost(postId: Long): Boolean =
        postId == tid || replies.any { it.id == postId }

    /** 把视图滚回锚点那一楼；锚点不在已载入的范围里就就地结束恢复态。 */
    private fun restoreAnchor() {
        val anchor = visibleAnchor
        if (anchor != null && hasPost(anchor)) {
            setScrollTarget(anchor, anchorOffset)
        } else {
            restoring = false
        }
    }

    /**
     * 刷新（1.1.1b 起改为**只重载当前页 + 末尾页**，不再重放所有已载入页）。
     *
     * 旧实现把已载入的页全部重放一遍——读到第 300 页时点一次刷新就是
     * 300 个请求，几百页的大串太费流量。岛上的帖子发出后不能编辑，
     * 旧页内容不会变，所以只重载锚点所在的那一页；
     * **末尾一定要看一眼**：自己刚发的那条、别人的新回应都只会长在末尾，
     * 只在「锚点恰好停在末页」时才抓末尾会让很多情况下刷不出新内容。
     * 一次刷新固定 2 个请求。
     */
    fun refreshLatest() {
        if (tid == 0L) return
        val anchor = visibleAnchor
        job?.cancel()
        loading = true
        error = null
        job = viewModelScope.launch {
            try {
                val anchorPage = (anchor?.let { pageOfPost[it] } ?: page).coerceIn(startPage, page)

                // 1) 探针：超大页码返回串信息 + 最新回应数，体积与一次 Api/ref 相当。
                //    只取 ReplyCount 算末页号；串信息由下面的末页/锚点页负责写入，
                //    免得在这里把 thread 覆盖成探针那份（它的 Replies 只有一条提示帖）。
                val latestCount = runCatching {
                    container.api.getThread(tid, TAIL_PAGE_PROBE).replyCount
                }.getOrNull()
                val expectedLast = latestCount?.let { lastPageOf(it) } ?: page

                // 2) 末尾：能接上就并进来；中间隔着很多页就只说一句「在第几页」，
                //    位置不动，用户按顶栏的「跳页」过去 —— 不做多余的按钮。
                if (expectedLast > page + 1) {
                    tailNotice = "串尾还有新回应，在第 $expectedLast 页，可用「跳页」前往"
                } else if (expectedLast >= 1) {
                    mergeTailPage(container.api.getThread(tid, expectedLast), expectedLast)
                }

                // 3) 锚点页（与末页重合时已由第 2 步覆盖，省一次请求）
                if (anchorPage != expectedLast) {
                    replacePage(container.api.getThread(tid, anchorPage), anchorPage)
                }

                runCatching { container.history.markFeedSeen(tid, thread?.replyCount ?: 0) }
                rebuildFromCache()
                recordVisit()
                // 楼被删了就回不去，此时别留一个永远兑现不了的滚动目标。
                // 偏移照旧带上：刷新前后列表内容相同，像素位置可以原样还原。
                if (anchor != null && hasPost(anchor)) setScrollTarget(anchor, anchorOffset)
            } catch (t: Throwable) {
                if (!t.isCancellationLike()) error = t.readable()
            } finally {
                loading = false
            }
        }
    }

    /** 回应数 → 末页页码。站点每页 19 条，第 1 页额外含楼主。 */
    private fun lastPageOf(replyCount: Int): Int {
        if (replyCount <= 0) return 1
        return max(1, ceil(replyCount / REPLIES_PER_PAGE.toDouble()).toInt())
    }

    /**
     * 把末尾页并进列表。
     *
     * 帖子的页码是稳定的（从第 1 页往后填），只有**最后一页会变长**，
     * 因此末页的新内容就是整个串的新回应——包括自己刚发的那条。
     */
    private fun mergeTailPage(dto: ThreadDto, pageNum: Int) {
        val raw = dto.replies
        val real = raw.filterNot { it.id == TIPS_POST_ID }
        val fresh = real.filterNot { it.id in seenIds }
        thread = dto
        notePageReached(pageNum, real.isNotEmpty())
        totalPages = computeTotalPages(dto)
        tailNotice = null
        if (fresh.isEmpty()) {
            // 末尾没有新内容；若这一页本来就在已载入范围内，说明确实读到头了
            if (pageNum <= page) endReached = true
        } else {
            pageCache[pageNum] = real
            page = max(page, pageNum)
            endReached = false
        }
    }

    /** 用刚拉来的一页替换页缓存中的同页（串信息 / Tips / 总页数一并更新）。 */
    private fun replacePage(dto: ThreadDto, pageNum: Int) {
        val raw = dto.replies
        val real = raw.filterNot { it.id == TIPS_POST_ID }
        pageCache[pageNum] = real
        thread = dto
        tips = raw.firstOrNull { it.id == TIPS_POST_ID }
        notePageReached(pageNum, real.isNotEmpty())
        totalPages = computeTotalPages(dto)
        error = null
        // 刷新后同样更新缓存，否则下次进串看到的是刷新前的内容（1.3.1e）
        saveThreadCache(dto, pageNum)
    }

    /** 按 startPage..page 从页缓存重建整个列表（id 去重），并同步每楼的页码索引。 */
    private fun rebuildFromCache() {
        val merged = mutableListOf<PostDto>()
        seenIds.clear()
        pageOfPost.clear()
        for (p in startPage..page) {
            pageCache[p].orEmpty().forEach { post ->
                if (seenIds.add(post.id)) {
                    merged.add(post)
                    pageOfPost[post.id] = p
                }
            }
        }
        replies = merged
    }

    /**
     * 载入一页回应。
     *
     * [append] 为 true 时把新一页接在已有列表后面（连续阅读用），
     * 为 false 时替换整个列表（跳页 / 定位用，此时 [startPage] 一并改写）。
     */
    fun loadPage(page: Int, append: Boolean = false) {
        if (page < 1 || tid == 0L) return
        if (append && endReached) return
        job?.cancel()
        loading = true
        error = null
        this.page = page
        job = viewModelScope.launch {
            try {
                applyPage(container.api.getThread(tid, page), page, append)
            } catch (t: Throwable) {
                if (!t.isCancellationLike()) error = t.readable()
            } finally {
                loading = false
            }
        }
    }

    /**
     * 向前翻一页：定位恢复 / 跳页后列表不从第 1 页开始，
     * 顶部提示条上的「加载前面的页」走这里，拿到的一页**插到列表最前**。
     */
    fun loadEarlier() {
        if (loading || tid == 0L || startPage <= 1) return
        val target = startPage - 1
        loading = true
        error = null
        job = viewModelScope.launch {
            try {
                applyPage(container.api.getThread(tid, target), target, prepend = true)
            } catch (t: Throwable) {
                if (!t.isCancellationLike()) error = t.readable()
            } finally {
                loading = false
            }
        }
    }

    /**
     * 把服务端返回的一页并进当前状态。
     *
     * [append] 为 true 时接在已有列表后面（连续阅读），
     * [prepend] 为 true 时插到列表最前（向前翻页），
     * 都为 false 时重建整个列表（首次进入、刷新、跳页）。
     */
    private suspend fun applyPage(
        dto: ThreadDto,
        pageNum: Int,
        append: Boolean = false,
        prepend: Boolean = false,
    ) {
        val raw = dto.replies
        val real = raw.filterNot { it.id == TIPS_POST_ID }
        pageCache[pageNum] = real
        thread = dto
        tips = raw.firstOrNull { it.id == TIPS_POST_ID }
        // page 语义 = 已载入的**最后一页**（loadMore 依据）；向前翻不动它
        if (!prepend) page = pageNum
        notePageReached(pageNum, real.isNotEmpty())
        totalPages = computeTotalPages(dto)
        real.forEach { pageOfPost[it.id] = pageNum }

        when {
            prepend -> {
                val fresh = real.filterNot { it.id in seenIds }
                fresh.forEach { seenIds.add(it.id) }
                replies = fresh + replies
                startPage = pageNum
            }
            append -> {
                // 站点会把超范围页夹回最后一页，所以「有没有新内容」只能靠 id 去重判断
                val fresh = real.filterNot { it.id in seenIds }
                if (fresh.isEmpty()) {
                    endReached = true
                } else {
                    fresh.forEach { seenIds.add(it.id) }
                    replies = replies + fresh
                }
            }
            else -> {
                seenIds.clear()
                real.forEach { seenIds.add(it.id) }
                replies = real
                startPage = pageNum
                endReached = real.isEmpty()
                // 换页之后「末尾离得远」的提示就作废了
                if (pageNum >= totalPages) tailNotice = null
            }
        }
        error = null
        recordVisit()
        // 订阅追更：用户确实点进了这个串，把「已看到多少条回应」记下来。
        // 只在**进串**时更新，订阅列表拉到新 ReplyCount 时不动——否则差值立刻归零。
        runCatching { container.history.markFeedSeen(dto.id, dto.replyCount ?: 0) }
        // 顺手落盘一份（1.3.1e）：下次进这个串先拿它垫屏。
        // 向前翻页（prepend）不写：那一页不是「用户停留的页」，写进去会让下次
        // 打开时停在半路。
        if (!prepend) saveThreadCache(dto, pageNum)
    }

    /** 滚到底时自动接下一页，连续看回复不用手动翻。 */
    fun loadMore() {
        if (loading || endReached || tid == 0L) return
        loadPage(page + 1, append = true)
    }

    /** 记下"这一页真的取到了内容"，作为总页数的下限。 */
    private fun notePageReached(pageNum: Int, hasContent: Boolean) {
        if (hasContent && pageNum > maxPageReached) maxPageReached = pageNum
    }

    private fun computeTotalPages(dto: ThreadDto): Int =
        threadTotalPages(dto.replyCount ?: 0, maxPageReached)

    private suspend fun recordVisit() {
        val dto = thread ?: return
        // 岛上大多没有标题，所以额外记一段正文摘要，历史列表才有辨识度
        val preview = htmlToPlainText(dto.content)
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(70)
        // 写历史失败**不该**让「载入这一页」失败（1.3.0a）：
        // 调用方把这个函数放在载入的 try 里，异常会冒到 catch 变成「载入失败」，
        // 于是网络明明正常、页面却报错。历史丢一条无所谓，页面得出来。
        runCatching {
            container.history.recordVisit(
                tid = dto.id,
                title = dto.realTitle.orEmpty(),
                preview = preview,
                forumId = dto.fid ?: 0L,
                forumName = forumName,
                replyCount = dto.replyCount ?: 0,
                page = page,
            )
        }
    }

    fun jumpToPost(page: Int) = loadPage(page)

    /**
     * 点 >>No.xxxx：按岛上其他客户端的做法**开小窗预览**，而不是跳到原回应。
     * 小窗里再提供「定位到本串该楼」作为次级操作。
     */
    fun onRefClick(postId: Long) {
        loadRef(postId)
    }

    /**
     * 本串**已载入的**号码里有没有这一条。命中就不用发请求。
     *
     * 给「正文里点裸号码」用（1.2.2a）：号码落在本串时不该再去网上问一遍
     * 「这是串还是楼」——本地列表已经知道答案了。
     */
    fun localPostOf(no: Long): PostDto? =
        if (no == tid) op else replies.firstOrNull { it.id == no }

    /**
     * 把一条**已经解析好**的帖子摆进引用小窗。
     *
     * [isThreadHead] 决定小窗里给不给「打开原帖」这一项。
     * 与 [loadRef] 的区别：这里不再发请求，调用方自己已经判定过性质了。
     */
    fun showQuote(post: PostDto, isThreadHead: Boolean) {
        quoteJob?.cancel()
        quoteLoading = false
        quoteError = null
        quotePreview = post
        quoteIsThreadHead = isThreadHead
    }

    fun loadRef(postId: Long) {
        quoteJob?.cancel()
        quotePreview = null
        quoteError = null
        quoteIsThreadHead = false
        // 打开之前先看这条是不是被屏蔽的饼干发的（1.2.2b）：本串列表里已经滤掉的那些，
        // 用户仍然可能从别人正文里的 >>No.xxxx 点进来，这里要给出明确说法，
        // 而不是弹一个空窗或照常展示——屏蔽应该是一致的。
        val localForCheck = replies.firstOrNull { it.id == postId }
        if (localForCheck != null && isCookieBlocked(localForCheck.userHash, blockedCookieHashes)) {
            quoteError = "这条内容来自您已屏蔽的饼干，已隐藏"
            return
        }
        // 本串已载入的内容可以直接用，省一次请求
        val local = localForCheck
        if (local != null) {
            quotePreview = local
            return
        }
        if (postId == tid) {
            if (op != null) {
                quotePreview = op
                quoteIsThreadHead = true
            }
            return
        }
        quoteLoading = true
        quoteJob = viewModelScope.launch {
            try {
                // 一次探测同时拿到「是不是串首」和正文：
                // 串首走 Api/thread（探针本身已带回内容），回应才补一次 Api/ref。
                when (val kind = container.api.getRefKind(postId)) {
                    is NmbApi.RefKind.ThreadHead -> {
                        quotePreview = kind.post
                        quoteIsThreadHead = true
                    }
                    is NmbApi.RefKind.Reply -> quotePreview = kind.post
                    NmbApi.RefKind.NotFound -> quoteError = "没找到 No.$postId，可能已被删除"
                }
            } catch (t: Throwable) {
                // 引用小窗的请求被下一次点击取消是常事，别把取消当「取不到」（1.3.5）
                if (!t.isCancellationLike()) quoteError = t.readable()
            } finally {
                quoteLoading = false
            }
        }
    }

    fun dismissQuote() {
        quoteJob?.cancel()
        quotePreview = null
        quoteError = null
        quoteIsThreadHead = false
        quoteLoading = false
        quoteBackStack.clear()
        quoteBackSteps = 0
    }

    /**
     * 小窗里又点了一条引用：把当前这条压栈，再往里看一条。
     *
     * 被引用的回应常常自己也带引用，只能一层层看下去；没有回退栈的话，
     * 点两下就不知道自己在看哪一条了。
     */
    fun openNestedRef(postId: Long) {
        val current = quotePreview
        if (current != null) {
            if (current.id == postId) return
            quoteBackStack.add(QuoteEntry(current, quoteIsThreadHead))
            quoteBackSteps = quoteBackStack.size
        }
        loadRef(postId)
    }

    /** 退回上一条引用。 */
    fun quoteBack() {
        val previous = quoteBackStack.removeLastOrNull() ?: return
        quoteBackSteps = quoteBackStack.size
        quoteJob?.cancel()
        quoteError = null
        quoteLoading = false
        quotePreview = previous.post
        quoteIsThreadHead = previous.isThreadHead
    }

    /** 该帖号是否就在本串、且当前页已载入——决定小窗里要不要给「定位」按钮 */
    fun locateInCurrentThread(postId: Long): Boolean =
        postId == tid || replies.any { it.id == postId }

    /** 小窗里的次级操作：定位到本串该楼（必要时翻页 + 二分查找） */
    fun jumpToPost(postId: Long) {
        dismissQuote()
        if (postId == tid) {
            setScrollTarget(postId)
            if (page != 1) loadPage(1)
            return
        }
        if (replies.any { it.id == postId }) {
            setScrollTarget(postId)
            return
        }
        viewModelScope.launch {
            loading = true
            val located = locatePage(postId)
            loading = false
            when (located) {
                null -> toast = "在本串里没找到 No.$postId"
                page -> setScrollTarget(postId)
                else -> {
                    setScrollTarget(postId)
                    loadPage(located)
                }
            }
        }
    }

    /** 回应 id 在串内单调递增，因此可以对页码二分查找。 */
    private suspend fun locatePage(postId: Long): Int? {
        var lo = 1
        var hi = max(totalPages, 1)
        var guard = 0
        while (lo <= hi && guard++ < 12) {
            val mid = (lo + hi) / 2
            val list = fetchPageCached(mid) ?: return null
            if (list.isEmpty()) {
                hi = mid - 1
                continue
            }
            val first = list.first().id
            val last = list.last().id
            when {
                postId < first -> hi = mid - 1
                postId > last -> lo = mid + 1
                else -> return mid
            }
        }
        return null
    }

    private suspend fun fetchPageCached(page: Int): List<PostDto>? {
        pageCache[page]?.let { return it }
        return try {
            val real = container.api.getThread(tid, page).replies.filterNot { it.id == TIPS_POST_ID }
            pageCache[page] = real
            real
        } catch (t: Throwable) {
            null
        }
    }

    fun consumeScrollTarget() {
        scrollTarget = null
        scrollOffsetTarget = 0
        // 滚动动画已停，之后的最上面一楼才是用户真在读的位置，恢复上报
        restoring = false
    }

    fun toggleSubscribe() {
        viewModelScope.launch {
            val uuid = container.settings.feedUuid()
            try {
                if (subscribed == true) {
                    container.api.delFeed(uuid, tid)
                    container.history.setSubscribed(tid, false)
                    subscribed = false
                    toast = "已取消订阅"
                } else {
                    container.api.addFeed(uuid, tid)
                    container.history.setSubscribed(tid, true)
                    subscribed = true
                    // 不复用服务端返回的那句「订阅大成功→_→」：它的措辞不适合直接
                    // 呈现给用户，而且这里正好可以告诉用户订阅去了哪里。
                    toast = "已订阅，可在底部「订阅」页查看"
                }
            } catch (t: Throwable) {
                if (!t.isCancellationLike()) toast = t.readable()
            }
        }
    }
}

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
import com.qihaodao.xdnmb.data.model.displayUserHashOrNull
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
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.math.ceil
import kotlin.math.max


class FeedViewModel(private val container: AppContainer) : ViewModel() {

    var state by mutableStateOf(ThreadListState())
        private set

    /** 订阅 ID：订阅关系的唯一凭据，与饼干无关。 */
    var subscriptionId by mutableStateOf("")
        private set

    var idMessage by mutableStateOf<String?>(null)


    private val seenIds = HashSet<Long>()
    private var job: Job? = null
    private var uuid: String = ""

    /**
     * 连续「这一页全是已见过的串」的次数（1.3.3）。
     *
     * 服务端把超范围页码夹回最后一页，所以单看一页无法区分「真到底」与「页码被夹」。
     * 连续两页如此才认定到底；中间只要有一页带来新串就清零。
     * 规则与版块列表共用 [PageTracker]（1.3.4h 起），别再各写一份。
     */
    private val pageTracker = PageTracker()

    /**
     * 回应数的世代闸门，见 [ReplyCountGate]。
     *
     * 每次刷新（或重新走进订阅页）都会 [ReplyCountGate.beginEpoch]，含义是
     * **此前问到的回应数一律作废**，可见的条目重新问一遍；看不见的串一个请求都不发。
     *
     * 为什么需要它：回应数只增不减，一旦缓存过就永远「看起来是对的」。
     * 早先的写法是每个串在一个进程里只问一次、问过就再也不问，于是——
     * 冷启动从缓存里读出来的是上次落盘时的旧回应数，刷新之后仍在显示旧值，
     * 「+N 新回应」自然就坏了（2026-09-29 定位）。
     */
    private val countEpochs = ReplyCountGate()

    /** 供界面当作 `LaunchedEffect` 键的可观察世代值，见 [ReplyCountGate.epoch]。 */
    val countEpoch: Int get() = countEpochs.epoch

    /**
     * 把已补到的回应数全部作废，要求可见条目重新问一次。
     *
     * 用在「重新走进订阅页」这种没有发起列表刷新的场合：用户此刻能看到的就是
     * 这几条，只更新这几条，不必去问其余几百个订阅。
     */
    fun invalidateCounts() = countEpochs.beginEpoch(force = false)

    /**
     * 各串已知的「当前回应数」。
     *
     * `feed/` 接口**不返回 `ReplyCount`**，回应数只能按需单独问一次
     * （见 [ensureReplyCount]）。而刷新/翻页合并时拿到的服务端数据里没有这个字段，
     * 直接替换会把刚补到的值冲掉（卡片上的「回应 N」闪一下就没）。
     * 所以这里存一份本地权威值，任何一次合并之后都用它回填。
     */
    private val knownCounts = HashMap<Long, Int>()

    /**
     * 用本地已知的回应数回填补齐。
     *
     * 规则见 [fillKnownReplyCounts]：**本地权威值优先于 DTO 自带的值**，
     * 否则刷新时旧 items 自带的旧回应数会把这一轮刚补到的新值覆盖回去。
     */
    private fun withCounts(list: List<ThreadDto>): List<ThreadDto> =
        fillKnownReplyCounts(list, knownCounts)

    /** 回应数的并发闸门：用户快速滑动时也不会同时打出一串请求 */
    private val countGate = Semaphore(FEED_META_CONCURRENCY)

    fun ensureLoaded() {
        if (cacheLoaded) return
        cacheLoaded = true
        viewModelScope.launch {
            // 先把上次加载过的整份列表摆出来（大退重进不再退回「没加载」的样子），
            // 再只拉第 1 页做增量合并 —— 不做整份重新下载。
            restoreCacheOnce()
            startRefresh(invalidateCounts = false)
        }
    }

    /** 缓存只读一次（每次进程生命周期） */
    private var cacheLoaded = false

    /** 落盘缓存是否已经读过一遍（独立于 [cacheLoaded]，因为 [refresh] 也会先等它） */
    private var cacheRestored = false

    /** 读盘只允许一个协程进行，其余等它读完 —— 见 [restoreCacheOnce] 的说明 */
    private val restoreGate = Mutex()

    /**
     * 读取上次落盘的订阅列表（每次进程只读一次，可被多处并发调用）。
     *
     * 为什么读盘不能被 [refresh] 抢跑：应用**一启动**就会调一次 [refresh]
     * （见 `AppRoot`），而原先读盘只发生在用户真正走进「订阅」页的时候。
     * 于是启动那次刷新的基准是空列表，走的必然是「首次加载」分支，把已经翻出
     * 好几页的缓存**当场改写成只有第 1 页**——大退重进看到的就是「加载完的订阅
     * 又没了」。现在 [refresh] 与 [ensureLoaded] 都先等这里读完，谁先来都不会抢跑。
     */
    private suspend fun restoreCacheOnce(): Boolean {
        if (cacheRestored) return state.items.isNotEmpty()
        return restoreGate.withLock {
            if (!cacheRestored) {
                val current = container.settings.feedUuid()
                uuid = current
                subscriptionId = current
                val cache = runCatching { container.history.feedCache(current) }.getOrNull()
                if (cache != null) {
                    seenIds.clear()
                    cache.items.forEach { seenIds.add(it.id) }
                    state = state.copy(
                        items = withCounts(cache.items),
                        // 页数按**实际条目数**推算，不采信缓存里那个数（1.3.4b）。
                        // 缓存里的 pages 有可能比条目「靠前」：只要列表里少过东西（比如
                        // 1.3.4 的订阅核对误删了一批），pages 仍停在 6 而条目只剩 50，
                        // 于是 loadMore 直接从第 7 页开始要，被删掉的那一页永远补不回来。
                        // 条目数才是唯一可信的事实，10 条一页向上取整即可。
                        loadedPages = ((cache.items.size + FEED_PAGE_SIZE - 1) / FEED_PAGE_SIZE)
                            .coerceAtLeast(1),
                        loading = false,
                        // 「到底」不采信缓存（1.3.3）：那是当时按服务端状态算的一次判断，
                        // 一旦被持久化就会粘住——曾经因为页数上限误判到底的用户，升级后
                        // 读到的仍是 true，滑到底也不会有下一次请求，永远翻不动。
                        // 一律从未到底起步，真到底时滑到底会用一次请求确认。
                        endReached = false,
                    )
                }
                cacheRestored = true
            }
            state.items.isNotEmpty()
        }
    }

    /** 把当前列表落盘，供下次冷启动直接显示 */
    private fun saveCache() {
        val id = subscriptionId.ifBlank { uuid }
        val snapshot = state.items
        val pages = state.loadedPages
        val ended = state.endReached
        if (id.isBlank() || snapshot.isEmpty()) return
        viewModelScope.launch {
            runCatching { container.history.saveFeedCache(id, snapshot, pages, ended) }
        }
    }

    /**
     * 刷新订阅（1.1.1b 起为**本地增量**）。
     *
     * 旧行为是整份推倒重来：列表清空、只留第 1 页，几十上百订阅的用户一刷新
     * 就只剩前十条。现在只拉第 1 页与本地合并——新串插到最前、已有串原位
     * 更新内容、已翻出的页数不动；滑动到底继续增量加载（[loadMore]）。
     * 列表为空（首次）时退化为整页载入。
     *
     * 同时把回应数的世代 +1：订阅接口不给回应数，刷新时**只更新当前可见的那几条**
     * （见 [countEpoch]），不向服务器逐个追问几百个订阅。
     */
    fun refresh() = startRefresh(invalidateCounts = true, force = true)

    /**
     * [invalidateCounts] 为 false 时不动回应数世代。
     *
     * 只有冷启动那次刷新这么用：那一刻进程内还没问过任何一次回应数，
     * 没有可作废的东西，作废反而会让可见条目白问两遍。
     */
    private fun startRefresh(invalidateCounts: Boolean, force: Boolean = false) {
        job?.cancel()
        // force：用户主动刷新，绕过 60 秒 TTL；冷启动与走进页面不绕，避免白问一遍。
        if (invalidateCounts) countEpochs.beginEpoch(force)
        // loadingMore 一并复位（1.3.5c 修）：刷新会 cancel 掉正在跑的「载入更多」，
        // 而那个协程被取消时不再写状态，旗标就会一直挂着 —— 底部「正在加载」永不消失，
        // 且 loadMore() 会被这道门永久挡住，等于翻不了页。
        state = state.copy(
            refreshing = true,
            error = null,
            loading = state.items.isEmpty(),
            loadingMore = false,
        )
        job = viewModelScope.launch {
            try {
                // 冷启动时（用户还没进过订阅页）缓存尚未读盘，必须先补上：
                // 否则下面的基准是空列表，会把已加载的多页缓存当成「首次加载」改写掉。
                restoreCacheOnce()
                uuid = container.settings.feedUuid()
                subscriptionId = uuid
                val page = container.api.getFeed(uuid, 1)
                // 以**此刻**的列表为准，不用发起请求时的快照：请求这段时间里
                // 可能已经补进了回应数（或读进了缓存），用旧快照合并会把它冲掉。
                val current = state.items
                val firstLoad = current.isEmpty()
                val merged = mergeFeedRefresh(seenIds, page, current)
                // 刷新拿到新数据，之前攒的「整页重复」计数作废
                pageTracker.reset()
                if (firstLoad) {
                    container.history.syncSubscribedFull(merged.fresh.map { it.id })
                    // 只有「这一页就是全部订阅」时才清理追更快照，否则会把第 2 页以后
                    // 的串的快照误删掉，那些串的「+N 新回应」会一起消失。
                    if (page.size < FEED_PAGE_SIZE) {
                        container.history.pruneFeedSeen(merged.fresh.map { it.id })
                        // 基线跟着同一份名单清理：两者生命周期必须一致，
                        // 否则取消订阅再重新订阅，旧基线会让「+N」一次报出很多条
                        container.history.pruneFeedBaseline(merged.fresh.map { it.id })
                    }
                } else {
                    container.history.syncSubscribed(merged.fresh.map { it.id })
                }
                state = state.copy(
                    // 服务端不给回应数，合并后用本地已知值回填（见 [withCounts]）
                    items = withCounts(merged.merged),
                    // 页数与「到底」只在真正的首次加载时重置。增量合并必须原样保留，
                    // 那是用户翻出来的进度，重置等于让他白滑一遍。
                    loadedPages = if (firstLoad) 1 else state.loadedPages,
                    loading = false,
                    refreshing = false,
                    error = null,
                    // 「到底」同样只在首次加载时重算，但要多留一道门：本地记着「已经到底」
                    // 而这次第 1 页冒出了新串，说明订阅有变化，后面可能又长出页来了，
                    // 于是把到底标记放开、允许继续往下翻。否则这个标记会被缓存带过重启，
                    // 用户新增订阅后反而翻不动了。
                    endReached = if (firstLoad) page.isEmpty()
                    else state.endReached && merged.fresh.isEmpty(),
                )
                saveCache()
            } catch (t: Throwable) {
                // 被新请求取消的旧任务不是错误：静默退出，别让「canceled」闪上屏（1.3.5）
                if (t.isCancellationLike()) return@launch
                state = state.copy(loading = false, refreshing = false, error = t.readable())
            }
        }
    }

    /**
     * 补一个串的「当前回应数」。
     *
     * 订阅接口 `feed/` 不返回 `ReplyCount`，卡片上的「回应 N」「+N 新回应」
     * 都只能另取一次元信息（见 `NmbApi.getThreadReplyCount`）。
     *
     * **按需触发、按世代作废**：由列表条目在**进入可见区域**时调用，没看到的串
     * 一个请求都不发；同一个串在同一个世代里只问一次。刷新 / 重新走进订阅页会把
     * 世代 +1（见 [countEpoch]），可见条目于是各重问一次——这既保证「您看到的串
     * 状态是新的」，又不会一次性向服务器请求几百上千个订阅。
     *
     * 失败允许同世代重试：宁可少一个徽章，也不能把列表拖成错误态。
     */
    fun ensureReplyCount(tid: Long) {
        if (!countEpochs.claim(tid)) return
        viewModelScope.launch {
            val count = runCatching {
                countGate.withPermit {
                    // 拿到许可后再等一小会儿，别让三个请求同一毫秒打出去
                    delay(FEED_META_SPACING_MS)
                    container.api.getThreadReplyCount(tid)
                }
            }.getOrNull()
            if (count != null) {
                knownCounts[tid] = count
                state = state.copy(
                    items = state.items.map { dto ->
                        if (dto.id == tid) dto.copy(replyCount = count) else dto
                    },
                )
            } else {
                countEpochs.release(tid)
            }
        }
    }

    /**
     * 给**已经展示出来**的订阅条目建立列表基线（1.2.2a）。
     *
     * 为什么放在界面侧调用：基线要的是「用户第一次在列表里看到这一串时它多少条回应」，
     * 而订阅接口本身不返回回应数——数是被 [ensureReplyCount] 按可见性补回来的。
     * 所以界面在条目拿到回应数之后回头喊一声，这里只负责落盘。
     *
     * 已经建立过基线的串不会重复写（判断在仓库层），所以刷新、翻页、重进都不会
     * 把基准往后推——否则差值永远是 0，「+N 新回应」就再也出不来了。
     */
    fun ensureBaseline(thread: ThreadDto) {
        val count = thread.replyCount ?: return
        viewModelScope.launch {
            container.history.markFeedBaseline(mapOf(thread.id to count))
        }
    }

    /** 屏蔽后立刻从订阅列表移除，理由同 [ThreadListViewModel.dropThread]。 */
    fun dropThread(tid: Long) {
        seenIds.remove(tid)
        state = state.copy(items = state.items.filterNot { it.id == tid })
    }

    fun dropByCookie(userHash: String) {
        val key = userHash.trim().lowercase()
        if (key.isEmpty()) return
        state = state.copy(
            items = state.items.filterNot { it.userHash?.trim()?.lowercase() == key },
        )
    }

    // ---------------- 换订阅 ID 后自动全量加载（1.3.9） ----------------
    /** 正在自动拉取；界面据此显示进度与「停止」。 */
    var autoLoading by mutableStateOf(false)
        private set
    /** 已经拉到的页数（含首页）。 */
    var autoLoadedPages by mutableStateOf(0)
        private set
    private var autoJob: kotlinx.coroutines.Job? = null
    /** 上一次自动加载是「自己跑完」还是「被停/失败」（1.3.9b）：界面据此给「继续」。 */
    var autoStoppedEarly by mutableStateOf(false)

    /**
     * 慢慢把全部订阅拉完：串行、每页之间停 350ms，随时可停。
     * 只在「换订阅 ID」那一次由调用方触发，不提供常驻入口。
     */
    fun startAutoLoadAll() {
        if (autoLoading) return
        autoLoading = true
        autoLoadedPages = state.loadedPages
        autoJob = viewModelScope.launch {
            try {
                while (isActive && !state.endReached) {
                    val before = state.loadedPages
                    loadMore()
                    val (pages, _) = kotlinx.coroutines.withTimeoutOrNull(20_000) {
                        snapshotFlow { state.loadedPages to state.loadingMore }
                            .first { !it.second && it.first != before }
                    } ?: break
                    autoLoadedPages = pages
                    delay(350)
                }
            } finally {
                autoLoading = false
                autoStoppedEarly = !state.endReached
            }
        }
    }

    fun stopAutoLoadAll() {
        autoJob?.cancel()
        autoJob = null
        autoLoading = false
    }

    fun loadMore() {
        val current = state
        if (current.loading || current.loadingMore || current.endReached || current.items.isEmpty()) return
        if (current.loadedPages >= MAX_PAGES) {
            state = current.copy(endReached = true)
            return
        }
        val nextPage = current.loadedPages + 1
        state = current.copy(loadingMore = true)
        job = viewModelScope.launch {
            try {
                if (uuid.isBlank()) uuid = container.settings.feedUuid()
                val page = container.api.getFeed(uuid, nextPage)
                val merged = mergeThreadPage(seenIds, page)
                // 订阅接口不做本地过滤，所以「服务端给了几条」「滤完剩几条」是同一个数；
                // 判定仍走 pageVerdict，与版块列表同源（1.3.4h）。
                val verdict = pageVerdict(page.size, page.size, merged.fresh.size)
                when (pageTracker.decide(verdict)) {
                    // 服务端确实没有下一页了，或连续两页全是见过的串（页码被夹回最后一页）
                    PageAction.End -> {
                        state = state.copy(loadingMore = false, endReached = true)
                    }
                    // 整页重复但还没到两次：再试一页，不产出内容
                    PageAction.Skip -> {
                        state = state.copy(loadedPages = nextPage, loadingMore = false)
                    }
                    PageAction.Append -> {
                        container.history.syncSubscribed(merged.fresh.map { it.id })
                        state = state.copy(
                            items = withCounts(state.items + merged.fresh),
                            loadedPages = nextPage,
                            loadingMore = false,
                            error = null,
                        )
                        saveCache()
                    }
                }
            } catch (t: Throwable) {
                // 被刷新取消时只复位自己的旗标、不报错（1.3.5c）：
                // 留着 loadingMore=true 会让底部进度永挂、翻页被永久挡住。
                if (t.isCancellationLike()) {
                    state = state.copy(loadingMore = false)
                    return@launch
                }
                state = state.copy(loadingMore = false, error = t.readable())
            }
        }
    }

    /**
     * 换成另一个订阅 ID。
     * 服务端的订阅是挂在 ID 上的，所以换 ID 等于换一整套订阅；
     * 把之前备份过的 ID 填回来，就能把订阅找回来。
     */
    fun switchSubscriptionId(raw: String): Boolean {
        val cleaned = com.qihaodao.xdnmb.data.store.SettingsStore.sanitizeFeedId(raw)
        if (cleaned == null) {
            idMessage = "订阅 ID 不合法，应为 1-64 位字母、数字、连字符或下划线"
            return false
        }
        if (cleaned == subscriptionId) {
            idMessage = "这就是当前的订阅 ID"
            return false
        }
        job?.cancel()
        viewModelScope.launch {
            container.settings.setFeedUuid(cleaned)
            // 换了 ID 就是另一套订阅，本地缓存对不上了，清掉
            container.history.clearFeedCache()
            uuid = cleaned
            subscriptionId = cleaned
            idMessage = "已切换，正在重新读取订阅"
            seenIds.clear()
            // 换了订阅 ID，上一套订阅攒下的「整页重复」次数一并作废，
            // 否则新订阅的第一个重复页就会被判到底（1.3.3c）
            pageTracker.reset()
            countEpochs.clear()
            // 换了订阅 ID 就是另一套订阅，本地补到的回应数一并作废
            knownCounts.clear()
            state = ThreadListState(loading = true)
            runCatching {
                val page = container.api.getFeed(cleaned, 1)
                page.forEach { seenIds.add(it.id) }
                container.history.syncSubscribedFull(page.map { it.id })
                state = state.copy(
                    items = withCounts(page),
                    loadedPages = 1,
                    loading = false,
                    endReached = page.isEmpty(),
                )
                saveCache()
                // 只在「换成另一个订阅 ID」这一次自动慢慢拉全量（1.3.9）；
                // 生成新 ID 不走这里，避免每次开 App 都去打站点。
                if (container.settings.autoFeedAllFlow.first()) startAutoLoadAll()
            }.onFailure {
                state = state.copy(loading = false, error = it.readable())
            }
        }
        return true
    }

    /** 生成一个全新的订阅 ID（会与旧 ID 的订阅脱钩）。 */
    fun resetSubscriptionId() {
        job?.cancel()
        viewModelScope.launch {
            val newId = com.qihaodao.xdnmb.data.store.SettingsStore.generateFeedId()
            container.settings.setFeedUuid(newId)
            container.history.clearFeedCache()
            uuid = newId
            subscriptionId = newId
            idMessage = "已生成新的订阅 ID（原 ID 的订阅仍在服务端，填回去即可找回）"
            seenIds.clear()
            // 同 switchSubscriptionId：换了订阅就换了一套上下文，计数不能带过去
            pageTracker.reset()
            countEpochs.clear()
            knownCounts.clear()
            state = ThreadListState()
        }
    }

    fun consumeIdMessage() {
        idMessage = null
    }

    /**
     * 批量取消订阅。
     *
     * 站点没有批量接口，只能逐个调用；先把它们从本地列表摘掉，界面立刻有反馈，
     * 全部发完再刷新一次，以服务端为准。
     *
     * 逐个之间留一点间隔（1.3.1g）：一次勾四十个，就是四十个 `delFeed`。
     * 顺序发本来就不会并发，但紧挨着连发在小站看来仍是一串密集写入；
     * 加上与补回应数同一个间隔量级，多花几秒，换对方不被连着打。
     */
    fun unsubscribe(tids: Collection<Long>) {
        val doomed = tids.toSet()
        if (doomed.isEmpty()) return
        viewModelScope.launch {
            if (uuid.isBlank()) uuid = container.settings.feedUuid()
            var failed = 0
            doomed.forEachIndexed { index, tid ->
                if (index > 0) delay(FEED_META_SPACING_MS)
                try {
                    container.api.delFeed(uuid, tid)
                    container.history.setSubscribed(tid, false)
                } catch (t: Throwable) {
                    // 取消（离开订阅页 / 停掉批量操作）不算失败次数
                    if (t.isCancellationLike()) return@forEachIndexed
                    failed++
                }
            }
            state = state.copy(items = state.items.filterNot { it.id in doomed })
            // 取消订阅的串不再需要记住归在哪一类；留着的话，将来重新订阅会
            // 悄悄带着旧分类回来，用户会以为「我明明没设过」
            container.subGroups.dropTies(doomed)
            idMessage = if (failed == 0) {
                "已取消订阅 ${doomed.size} 个串"
            } else {
                "已取消 ${doomed.size - failed} 个串，${failed} 个未能取消"
            }
            refresh()
        }
    }

    fun consumeError() {
        state = state.copy(error = null)
    }
}


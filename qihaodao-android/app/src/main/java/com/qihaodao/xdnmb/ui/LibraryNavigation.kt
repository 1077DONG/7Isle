package com.qihaodao.xdnmb.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.SubGroup
import com.qihaodao.xdnmb.data.model.VisitedThread
import com.qihaodao.xdnmb.ui.screens.GROUP_ALL
import com.qihaodao.xdnmb.ui.screens.groupFilterAlive

/**
 * 「订阅」页（订阅 / 历史 / 发言三段）的视图状态（1.3.19 #8）。
 *
 * 原先这些字段都是 `LibraryScreen` 里的 `remember`：单栏点开串时整页离开组合，
 * 状态跟着丢，只能靠 `feedReturnGroup` 这一个一次性槽在返回后补回分类 ——
 * 恢复发生在第一帧之后，位置用的又是相对于原分类的旧下标，于是先闪一帧「全部」，
 * 再错位或被夹到末尾。
 *
 * 现在整个状态对象放在 [AppNavState] 里（即路由之上）：在订阅 tab 内进串 / 进详情再回来，
 * 原样保留；离开订阅 tab（切别的 tab、返回板块、从「我的」进入）或切换订阅分段时，
 * 用 [resetForLeave] 回到「全部」并清掉搜索 / 筛选 / 展开态。
 *
 * 这是不可变数据类：所有变化都走 `copy`，重置是一个纯函数，便于单测。
 */
data class LibraryViewState(
    /** 当前分类：`GROUP_ALL` / `GROUP_DEFAULT` / 自建分类 id / 虚拟分类「静音」。 */
    val groupFilter: String = GROUP_ALL,
    /** 搜索词（三段共用）。 */
    val query: String = "",
    /** 搜索框是否展开；返回时要保持，否则搜索词还在却看不到输入框。 */
    val searching: Boolean = false,
    /** 来源版块筛选；null = 不限。 */
    val boardFilter: Long? = null,
    /** 仅看有更新。 */
    val onlyFresh: Boolean = false,
    /** 分类条是否展开成多行。 */
    val groupBarExpanded: Boolean = false,
    /** 来源版块筛选条是否展开成多行。 */
    val boardBarExpanded: Boolean = false,
    /** 我的发言的饼干（站点身份编号）筛选。 */
    val cookieFilter: String? = null,
) {
    /**
     * 离开订阅 tab / 切换订阅分段时回到「全部」并清搜索、筛选和展开态。
     * 不跨 tab 永久记住（用户 2026-12 再次确认：仍按既有约定回到「全部」）。
     */
    fun resetForLeave(): LibraryViewState = LibraryViewState()

    /**
     * 只切换订阅页内的分段：Feed 相关筛选 / 搜索清掉，但「我的发言」的饼干筛选保留
     * （它只作用于发言段，不应被顺带清空）。
     */
    fun resetForSegmentChange(): LibraryViewState =
        resetForLeave().copy(cookieFilter = cookieFilter)
}

/**
 * 分类失效（被解散 / 不存在）时回到「全部」；但分类列表还没读出来时不能误判。
 *
 * 分类列表是异步读出来的：若首帧拿到的是空列表就照「分类还活着吗」判一遍，
 * 刚恢复出来的分类会被当成已解散、立刻打回「全部」。所以等至少读到过一次再判。
 * 抽成纯函数，恢复第一帧与既有 `groupFilterAlive` 的口径都能单测。
 */
fun effectiveGroupFilter(
    filter: String,
    groupIds: Collection<String>,
    groupsReady: Boolean,
): String = if (!groupsReady || groupFilterAlive(filter, groupIds)) filter else GROUP_ALL

/**
 * 分类数据「已经至少真正收到过一次」之后，把视图里的分类筛选归一化：
 * 已删 / 不存在的分类回「全部」，仍然有效的分类与系统分类保持原样。
 *
 * [groupsLoaded] 必须区分「还没读出」与「读出来真的是空表」：前者不能判已删
 * （否则冷启动 / 从串返回第一帧会把有效恢复的分类误打回全部）；后者必须判已删
 * （否则自建分类全部删光后，旧的分类 id 会卡住列表）。这个标志放在
 * [LibraryDataState]（路由之上），单栏返回 / 离开组合也不会退回「未读出」。
 */
fun LibraryViewState.settleGroupFilter(
    groupIds: Collection<String>,
    groupsLoaded: Boolean,
): LibraryViewState {
    if (!groupsLoaded) return this
    val next = effectiveGroupFilter(groupFilter, groupIds, groupsReady = true)
    return if (next == groupFilter) this else copy(groupFilter = next)
}

/**
 * 离开订阅列表时记下的位置锚点：**首条可见串的 id + 偏移**，外加当时在它前后相邻的串。
 *
 * 为什么不记数字下标：返回时列表可能已因取消订阅、屏蔽、刷新、分类筛选变化而重排，
 * 旧下标会落到另一条串上。按串号定位不受顺序变化影响。
 *
 * [offsetPx] 是锚点串顶部被屏幕上边缘吃掉的像素（等价于 LazyListState 的
 * `firstVisibleItemScrollOffset`）；锚点上面压着提示条时记 0，回来时把锚点串顶到视口上方。
 * [nextTid] / [prevTid] 是离开时在当前筛选结果里紧挨着锚点的下一条 / 上一条串，
 * 用于锚点本身消失后的兜底（优先下一条，其次上一条，再没有就回顶部）。
 */
data class FeedListAnchor(
    val tid: Long,
    val offsetPx: Int = 0,
    val nextTid: Long? = null,
    val prevTid: Long? = null,
)

/** 锚点解析结果。 */
enum class FeedRestoreKind {
    /** 原锚点串仍在当前列表：按它的 index + 原偏移恢复。 */
    Anchor,

    /** 原串没了，但离开时记录的下一条串还在。 */
    Next,

    /** 下一条也不在，退到离开时记录的上一条串。 */
    Prev,

    /** 锚点与上下相邻串都不在：回到列表顶部。 */
    Top,

    /** 当前列表为空：不做数字定位，让页面正常显示空态。 */
    Empty,

    /** 本次进入没有任何锚点（例如冷启动首次进入）：不干预现有位置。 */
    NoAnchor,
}

/**
 * 锚点解析计划（纯函数结果）。
 *
 * [threadIndex] 是**当前筛选结果** `currentThreadIds` 里的下标；Top / Empty / NoAnchor 恒为 0。
 * [offsetPx] 只在命中 Anchor 时沿用离开时的偏移，其余兜底都是 0（旧偏移对另一条串没有意义）。
 */
data class FeedRestorePlan(
    val kind: FeedRestoreKind,
    val threadIndex: Int = 0,
    val offsetPx: Int = 0,
)

/**
 * 从离开时的列表与可见位置生成锚点（纯函数）。
 *
 * @param threadIds 离开时**当前筛选结果**里的串号顺序（即界面上真正显示的那份列表）。
 * @param firstVisibleTid 屏幕上第一条可见串的串号；没有可见串时为 null。
 * @param offsetPx 首条可见串被顶出视口的像素；负数 / 无意义值按 0。
 * @return 锚点；没看到串、或首条可见串已经不在当前筛选结果里时返回 null（不记录脏锚点）。
 */
fun captureFeedAnchor(
    threadIds: List<Long>,
    firstVisibleTid: Long?,
    offsetPx: Int,
): FeedListAnchor? {
    val tid = firstVisibleTid ?: return null
    val index = threadIds.indexOf(tid)
    if (index < 0) return null
    return FeedListAnchor(
        tid = tid,
        offsetPx = offsetPx.coerceAtLeast(0),
        nextTid = threadIds.getOrNull(index + 1),
        prevTid = threadIds.getOrNull(index - 1),
    )
}

/**
 * 按任务书确认的兜底顺序解析返回位置（纯函数，不发任何网络请求）：
 *
 * 1. 原锚点串仍在当前列表 → 它的 index + 离开时的偏移；
 * 2. 否则 → 离开时记录的下一条串；
 * 3. 再否则 → 离开时记录的上一条串；
 * 4. 都没有 → 顶部；
 * 5. 当前列表为空 → 空态（不拿旧下标硬顶）。
 *
 * 所有下标都在调用处夹到有效范围；这里命中 `indexOf` 的结果天然合法，仍显式夹一次。
 */
fun planFeedRestore(
    anchor: FeedListAnchor?,
    currentThreadIds: List<Long>,
): FeedRestorePlan {
    if (anchor == null) return FeedRestorePlan(FeedRestoreKind.NoAnchor)
    if (currentThreadIds.isEmpty()) return FeedRestorePlan(FeedRestoreKind.Empty)
    val last = currentThreadIds.lastIndex
    fun indexOfTid(tid: Long?): Int? =
        tid?.let { currentThreadIds.indexOf(it) }?.takeIf { it >= 0 }

    indexOfTid(anchor.tid)?.let {
        return FeedRestorePlan(
            kind = FeedRestoreKind.Anchor,
            threadIndex = it.coerceIn(0, last),
            offsetPx = anchor.offsetPx.coerceAtLeast(0),
        )
    }
    indexOfTid(anchor.nextTid)?.let {
        return FeedRestorePlan(
            kind = FeedRestoreKind.Next,
            threadIndex = it.coerceIn(0, last),
        )
    }
    indexOfTid(anchor.prevTid)?.let {
        return FeedRestorePlan(
            kind = FeedRestoreKind.Prev,
            threadIndex = it.coerceIn(0, last),
        )
    }
    return FeedRestorePlan(kind = FeedRestoreKind.Top, threadIndex = 0, offsetPx = 0)
}

/**
 * 把「筛选结果里的串下标」换算成 LazyColumn 的 item 下标并夹在有效范围内。
 *
 * 订阅列表的 LazyColumn 在串前面还有 0~3 个提示条（自动加载进度 / 停止后可继续 / 全量加载说明），
 * 末尾固定一个 footer。返回后要滚到锚点串，必须把这些头部项数加回来，否则会错位。
 * [headerCount] 由列表组件按它当次组合实际渲染的提示条数直接给出（不用可能还是旧值的
 * layoutInfo.totalItemsCount 反推）；[totalItemsCount] 同样按「头部 + 串 + footer」算好后传入。
 */
fun feedLazyIndex(
    threadIndex: Int,
    headerCount: Int,
    totalItemsCount: Int,
): Int {
    if (totalItemsCount <= 0) return 0
    val raw = threadIndex.coerceAtLeast(0) + headerCount.coerceAtLeast(0)
    return raw.coerceIn(0, totalItemsCount - 1)
}

/**
 * 恢复滚动位置的最终目标（纯函数结果，由 [feedRestoreTarget] 给出）。
 *
 * 只有明确算出目标时才返回 [ToItem]；空列表 / 无 LazyColumn / 没有锚点 / 已读出的
 * 计划为空时一律 [None]——**不滚**，让页面按正常空态呈现，而不是拿旧下标硬顶。
 */
sealed interface FeedScrollTarget {
    /** 不滚动；保持列表现状（空态 / 空列表 / 无锚点）。 */
    data object None : FeedScrollTarget

    /** `scrollToItem(lazyIndex, offsetPx)`。 */
    data class ToItem(val lazyIndex: Int, val offsetPx: Int) : FeedScrollTarget
}

/**
 * 返回恢复时真正要执行的滚动目标（纯函数，可单测）。
 *
 * 为什么要在**等布局之后**再算一次：等待期间数据 / 筛选可能又变了，原先算的是 Anchor，
 * 现在可能变成 Top 或 Empty。这里按重算后的结果分派：
 * - Anchor / Next / Prev → 头部提示数 + 串下标（再夹到有效范围）+ 对应偏移；
 * - Top → **真正的列表顶部 index 0**（不是「头部提示之后的第一条串」，旧实现就是错在这里）；
 * - Empty / NoAnchor → 不滚（空列表正常空态）；
 * - [listExists] = false（没有 LazyColumn，例如整份订阅为空 / 初始加载中）→ 不滚。
 *
 * @param anchor 离开时记录的锚点（可为 null）
 * @param currentThreadIds 此刻**当前筛选结果**里的串号顺序
 * @param headerCount 此刻列表实际渲染的头部提示条数（与 LazyColumn 的 item 条件同源）
 * @param listExists 此刻页面是否真的挂着 LazyColumn（`vm.state.items.isNotEmpty()`）
 */
fun feedRestoreTarget(
    anchor: FeedListAnchor?,
    currentThreadIds: List<Long>,
    headerCount: Int,
    listExists: Boolean,
): FeedScrollTarget {
    if (!listExists) return FeedScrollTarget.None
    val plan = planFeedRestore(anchor, currentThreadIds)
    return when (plan.kind) {
        FeedRestoreKind.NoAnchor, FeedRestoreKind.Empty -> FeedScrollTarget.None
        // 锚点与上下相邻串都不在：回列表真正的顶部（index 0），不是串列表的第 0 条。
        FeedRestoreKind.Top -> FeedScrollTarget.ToItem(lazyIndex = 0, offsetPx = 0)
        FeedRestoreKind.Anchor, FeedRestoreKind.Next, FeedRestoreKind.Prev -> {
            val headers = headerCount.coerceAtLeast(0)
            val total = headers + currentThreadIds.size + 1
            FeedScrollTarget.ToItem(
                lazyIndex = feedLazyIndex(plan.threadIndex, headers, total),
                offsetPx = plan.offsetPx,
            )
        }
    }
}

/**
 * 系统返回键 / 返回手势该做什么（1.3.19 #9 用户确认的层级表，纯函数，便于逐层单测）。
 *
 * - 任意二级页面（栈非空）：先逐层 pop；
 * - 订阅 tab 的发言 / 历史分段：回订阅分段；
 * - 订阅 tab 的订阅分段：回板块 tab（保留当前版块 / 时间线）；
 * - 我的 tab 根：回板块 tab；
 * - 板块 tab 根：交回系统（退出应用）。
 *
 * 「我的 → 我的发言」实际是切到订阅 tab 的发言分段，因此同样先回订阅分段、再回板块，
 * 不额外回「我的」。
 */
enum class BackAction {
    PopStack,
    ToFeedSegment,
    ToHomeTab,
    SystemBack,
}

/** 纯决策表，不读取任何界面宽度：单栏 / 侧栏单栏 / 双栏返回层级一致。 */
fun decideBackAction(
    tab: AppTab,
    stackSize: Int,
    libraryTab: LibraryTab,
): BackAction = when {
    stackSize > 0 -> BackAction.PopStack
    tab == AppTab.Feed ->
        if (libraryTab == LibraryTab.Feed) BackAction.ToHomeTab else BackAction.ToFeedSegment
    tab == AppTab.Me -> BackAction.ToHomeTab
    else -> BackAction.SystemBack
}

/**
 * 订阅页在路由之上持有的数据快照（1.3.19 #8）。
 *
 * 这些原先都在 `LibraryScreen` 里 `collectAsStateWithLifecycle`：单栏进串时整页离开组合，
 * 回来先拿到的又是空初值 —— 恢复出来的分类因拿不到分类归属，首帧会先渲染成空列表 / 空态，
 * 然后才补齐。把收集放到 `AppRoot` 并让数据留在内存里，返回第一帧就能按原分类与筛选渲染。
 *
 * 刻意做成 Compose 状态容器、只由 `LibraryScreen` 读取：`AppRoot` 只持有不读，
 * 所以这里的数据更新只重组列表页，不会每来一条历史 / 基线就把整棵树重组一遍。
 */
class LibraryDataState {
    var visited by mutableStateOf<List<VisitedThread>>(emptyList())
    var myPosts by mutableStateOf<List<LocalPostRecord>>(emptyList())
    var feedSeen by mutableStateOf<Map<Long, Int>>(emptyMap())
    var feedBaseline by mutableStateOf<Map<Long, Int>>(emptyMap())
    var subGroups by mutableStateOf<List<SubGroup>>(emptyList())
        private set
    var subTies by mutableStateOf<Map<Long, String>>(emptyMap())
    var mutedTids by mutableStateOf<Set<Long>>(emptySet())
    var defaultGroupIndex by mutableStateOf(0)

    /**
     * 分类列表是否已经**至少真正收到过一次**（包括收到空表）。
     *
     * 这个标志必须放在路由之上：原先 `groupsEverLoaded` 是 `LibraryScreen` 里的 `remember`，
     * 单栏从串返回时组合重建，标志退回 false；若此时自建分类已经全部删光（subGroups 为空），
     * 就会一直按「还没读出」处理，旧的已删分类 id 卡住列表、永远回不到「全部」。
     * 现在首次收到（哪怕空表）即置位，之后不会退回；首次收到前仍不判已删，避免冷启动 /
     * 恢复首帧把有效分类误判成已解散。
     */
    var groupsLoaded by mutableStateOf(false)
        private set

    /** 收到一次分类列表（空表也算「读出来了」）→ 写入并置位 [groupsLoaded]。 */
    fun onGroupsReceived(groups: List<SubGroup>) {
        subGroups = groups
        groupsLoaded = true
    }
}

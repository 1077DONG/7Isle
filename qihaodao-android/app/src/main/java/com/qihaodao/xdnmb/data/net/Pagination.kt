package com.qihaodao.xdnmb.data.net

import com.qihaodao.xdnmb.data.model.ThreadDto

/**
 * 一页列表的合并结果。
 *
 * 为什么需要这个：站点的列表接口在请求「超出范围」的页时不会返回空数组，
 * 而是**把页码夹到最后一页**（实测 page=999 返回的仍是真实最后一页的内容）。
 * 所以「到底了」不能靠「返回空」判断，只能靠 id 去重：
 * 如果这一页拿到的串全都已经见过，就说明翻到底了。
 */
data class PageMerge(
    val fresh: List<ThreadDto>,
    val endReached: Boolean,
)

/**
 * @param seen 已展示过的串 id，会被就地更新
 * @param page 新取回的页
 */
fun mergeThreadPage(seen: MutableSet<Long>, page: List<ThreadDto>): PageMerge {
    if (page.isEmpty()) {
        return PageMerge(emptyList(), endReached = true)
    }
    val fresh = page.filterNot { it.id in seen }
    if (fresh.isEmpty()) {
        return PageMerge(emptyList(), endReached = true)
    }
    fresh.forEach { seen.add(it.id) }
    return PageMerge(fresh, endReached = false)
}

/**
 * 一页拉回之后该怎么处理（1.3.3c）。
 *
 * [mergeThreadPage] 只看「有没有新串」，看不出**这一页被滤空**的情况。
 * 版块列表与时间线会按屏蔽名单过滤（`ThreadListViewModel.fetchFiltered`），
 * 一页十几条全被滤掉时送进合并函数的是空列表——那时若按「空页 = 到底」处理，
 * 用户会看到假的「已到最后一页」，明明后面还有内容却翻不动。
 * 所以判定必须把「服务端给了几条」与「滤完还剩几条」分开看。
 */
enum class PageVerdict {
    /** 服务端这一页没有内容，真的到底了 */
    End,

    /** 这一页有内容，但全被屏蔽规则滤掉：跳过，继续往后翻 */
    Skipped,

    /** 整页都是见过的串：可能页码被夹回最后一页，也可能只是新串把旧串顶下去了 */
    Duplicate,

    /** 有新内容 */
    Fresh,
}

/**
 * @param rawCount 服务端这一页实际返回的条数（过滤之前）
 * @param shownCount 过滤之后剩下的条数
 * @param freshCount 过滤之后**没见过**的条数
 */
fun pageVerdict(rawCount: Int, shownCount: Int, freshCount: Int): PageVerdict = when {
    rawCount <= 0 -> PageVerdict.End
    shownCount <= 0 -> PageVerdict.Skipped
    freshCount <= 0 -> PageVerdict.Duplicate
    else -> PageVerdict.Fresh
}

/** 一页拉回之后，调用方该做什么（见 [PageTracker]）。 */
enum class PageAction {
    /** 有新内容：追加进列表，页数前进 */
    Append,

    /** 这一页不产出内容（被屏蔽规则滤空，或整页重复但还没到两次）：只把页数前进 */
    Skip,

    /** 认定到底 */
    End,
}

/**
 * 连续多少「整页都是见过的串」才认定到底。
 *
 * 一页不够：服务端对超范围的页码会**夹回最后一页**，于是「整页重复」既可能是真到底，
 * 也可能是页码被夹回来的假象。连续两页如此才收手，中间只要有一页带来新串就清零。
 */
const val DUPLICATE_PAGE_LIMIT = 2

/**
 * 分页推进器：把「本页判定 → 下一步动作」这条规则收在一处。
 *
 * 此前这条规则在 `ThreadListViewModel.loadMore` 与 `FeedViewModel.loadMore` 里
 * 各写了一遍（判定用 `pageVerdict`，分支各写各的），1.3.3b 的「翻到一半翻不动」
 * 就是两边漂移出来的：一处改了重复页的处理，另一处没跟上。
 * 现在两边都只调 [decide]，判定本身仍由 [pageVerdict] 决定。
 *
 * 注意两种「没有新串」的差别，别把它们合并处理：
 * - [PageVerdict.Skipped] 是**用户不想看**（整页被屏蔽规则滤掉），跳过继续翻，且不动重复计数；
 * - [PageVerdict.Duplicate] 是**可能到底**，要连续 [DUPLICATE_PAGE_LIMIT] 页才收手。
 */
class PageTracker {
    private var duplicateStreak = 0

    /** 已连续遇到几页「整页都是见过的串」。只给单测与排查用。 */
    val streak: Int get() = duplicateStreak

    fun reset() {
        duplicateStreak = 0
    }

    fun decide(verdict: PageVerdict): PageAction = when (verdict) {
        PageVerdict.End -> PageAction.End
        PageVerdict.Skipped -> PageAction.Skip
        PageVerdict.Duplicate -> {
            duplicateStreak++
            if (duplicateStreak >= DUPLICATE_PAGE_LIMIT) PageAction.End else PageAction.Skip
        }
        PageVerdict.Fresh -> {
            duplicateStreak = 0
            PageAction.Append
        }
    }
}

/** 订阅列表刷新的合并结果（[fresh] 是这次新冒出来的串，落盘与订阅镜像要用）。 */
data class FeedRefreshMerge(
    val fresh: List<ThreadDto>,
    val merged: List<ThreadDto>,
)

/**
 * 订阅页「只拉第 1 页做增量更新」时的合并规则。
 *
 * 与版块列表的 [mergeThreadPage] 不同：订阅列表是**长期驻留**的，用户可能已经
 * 往下翻了几十页，而刷新只取第 1 页。所以规则必须**只增不减**：
 *
 * 1. 第 1 页里本地没有的串，按服务端顺序插到最前面；
 * 2. 第 1 页里本地已有的串，**原位**换成服务端的新数据（标题、回应数等会变）；
 * 3. 本地其余的串（第 2 页往后）一条不动，顺序也不动。
 *
 * 第 3 条是订阅缓存存在的意义：任何「用第 1 页覆盖整份列表」的写法都会让
 * 「大退重进还在原处」失效——用户翻出来的内容会被当场清掉。
 *
 * @param seen 已展示过的串 id，会被就地更新为合并后的全集
 * @param page 取回的第 1 页
 * @param current **此刻**内存里的列表（不是发起请求时的快照）
 */
fun mergeFeedRefresh(
    seen: MutableSet<Long>,
    page: List<ThreadDto>,
    current: List<ThreadDto>,
): FeedRefreshMerge {
    if (current.isEmpty()) {
        seen.clear()
        page.forEach { seen.add(it.id) }
        return FeedRefreshMerge(fresh = page, merged = page)
    }
    val fresh = page.filterNot { it.id in seen }
    val freshById = page.associateBy { it.id }
    val merged = fresh + current.map { freshById[it.id] ?: it }
    seen.clear()
    merged.forEach { seen.add(it.id) }
    return FeedRefreshMerge(fresh = fresh, merged = merged)
}

/**
 * 用本地已知的回应数回填订阅列表。
 *
 * 订阅接口 `Api/feed/` 不返回 `ReplyCount`（客户端只能逐个补一次，见
 * `FeedViewModel.ensureReplyCount`），而刷新/翻页合并出的列表是从旧 items 拼出来的，
 * 旧 items 身上带着**上一轮的**旧回应数。所以这里定一条规矩：
 *
 * **本地已知值优先于 DTO 自带的值。**
 *
 * 反过来的写法（DTO 优先）会在刷新时用旧值把这一轮刚补到的新值覆盖回去——
 * 表现为「刷新之后数字纹丝不动，+N 新回应永远不出现」，而且会把已知值一并改回旧值
 * （2026-09-30 真机复现）。本地没有时（冷启动刚读缓存）才把 DTO 自带的值收下当基准，
 * 好让列表一上来就有数字可显示。
 *
 * @param known 本地权威值，会被就地补入 DTO 里带来的新条目
 */
fun fillKnownReplyCounts(
    list: List<ThreadDto>,
    known: MutableMap<Long, Int>,
): List<ThreadDto> = list.map { dto ->
    val cached = known[dto.id]
    when {
        cached != null -> dto.copy(replyCount = cached)
        dto.replyCount != null -> {
            known[dto.id] = dto.replyCount
            dto
        }
        else -> dto
    }
}

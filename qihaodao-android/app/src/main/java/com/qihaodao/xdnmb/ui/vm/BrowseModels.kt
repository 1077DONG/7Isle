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
 * 这条异常是不是「上一个请求被取消」的产物（1.3.5）。
 *
 * 用户看到的是「q0 was canceled 闪一下又自动好了」——首页加载、点进串、
 * 查看引用回复都出现过。成因：所有页面都是「先 cancel 旧 job 再发新请求」，
 * 被取消的旧协程抛出的取消异常被 `catch (t: Throwable)` 当成网络错误写进
 * `error`，随后刷新成功又把 error 清掉，于是闪一下。
 *
 * 取消不是错误，**既不该显示、也不该清掉已加载的内容**。除了
 * [kotlinx.coroutines.CancellationException] 本身，某些库把取消包装成
 * 普通异常（OkHttp 的 `Canceled`、指针/组合层的 "… was canceled"），
 * 所以再按句柄文本兜一层：真实的网络失败不会说「被取消」。
 */
internal fun Throwable.isCancellationLike(): Boolean {
    var current: Throwable? = this
    var depth = 0
    while (current != null && depth < 5) {
        if (current is kotlinx.coroutines.CancellationException) return true
        val text = current.message.orEmpty()
        if (CANCEL_TEXT.containsMatchIn(text)) return true
        current = current.cause
        depth++
    }
    return false
}

private val CANCEL_TEXT = Regex(
    // 「was canceled」「was cancelled」「Canceled」（OkHttp）、
    // 「canceled due to …」（指针层）都算取消
    pattern = """(?i)(^canceled$)|(was cancel+ed)|(canceled due to)""",
)

internal fun Throwable.readable(): String =
    (this as? NmbException)?.userMessage ?: (message ?: "出错了")

/** 列表来源：普通版块或时间线。 */
sealed interface ListSource {
    val key: String
    val displayName: String

    data class Forum(val fid: Long, val name: String) : ListSource {
        override val key: String get() = "f$fid"
        override val displayName: String get() = name
    }

    data class Timeline(val id: Long, val name: String) : ListSource {
        override val key: String get() = "t$id"
        override val displayName: String get() = name
    }
}

/**
 * 串列表状态。
 *
 * 这个列表用「无限下滑」而不是分页：版块列表在服务端的帖子是无止境的，
 * 页码对用户没有意义。注意站点在请求超出范围的页时会**夹到最后一页**
 * （page=999 返回的仍是真实最后一页），所以「到底了」只能靠 id 去重判断。
 */
data class ThreadListState(
    val items: List<ThreadDto> = emptyList(),
    val loadedPages: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val endReached: Boolean = false,
) {
    val showInitialLoading: Boolean get() = loading && items.isEmpty()
}

/**
 * 无限下滑的公共实现：版块列表与订阅列表共用。
 *
 * 1.3.3：由 80 提到 1000。80 页在订阅页只有约 800 条，订阅多的用户翻到 766 条左右
 * 就被这个上限截断，界面显示「已到最后一页」，看着像服务端没数据了。
 * 翻页仍然一次一页、由用户滑动触发，不会因为上限变大而多发请求；上限只是防死循环。
 */
internal const val MAX_PAGES = 1000

/**
 * 订阅列表一页的条数（站点对 `Api/feed/` 的固定分页大小）。
 * 取回的条数**少于**它就说明这一页已经是最后一页，可以用来判断「订阅列表是否完整」。
 *
 * 实测（2026-09-30，`Api/feed/?uuid=…&page=1/2/3` 都是 10 条）：**是 10，不是 20**。
 * 这里曾经写 20，于是「这一页就是全部订阅」恒成立，每次冷启动/换订阅 ID 都会把
 * 第 2 页往后所有串的追更快照删掉——那些串的「+N 新回应」再也出不来。
 * 注意这与串内回应的每页 19 条（`REPLIES_PER_PAGE`）不是一回事。
 */
internal const val FEED_PAGE_SIZE = 10

/**
 * 补订阅列表回应数时的并发上限。
 * 每补一个串要多打一次 `Api/thread`。1.2.2b 由 4 降到 3：小站并发差，
 * 宁可多几百毫秒，也不要把对方顶出限流（限流之后是整列表都刷不出来）。
 */
internal const val FEED_META_CONCURRENCY = 3

/**
 * 两次补回应数之间的间隔（毫秒）。
 *
 * 光有并发上限不够：3 个并发仍然是在「同一瞬间」发出三个请求。
 * 留一点间隔，落在站点看来就是一串平稳的小请求，而不是三连发。
 */
internal const val FEED_META_SPACING_MS = 120L

/**
 * 探测串末尾用的超大页码（与「判定串首」共用一个常量）。
 *
 * 实测（2026-09-28）：站点对超范围页码不会夹回最后一页，而是照常返回串首的
 * id / fid / title / content / ReplyCount，`Replies` 里只剩全站提示帖（客户端本来就过滤）。
 * 所以一个小请求就能同时问出「最新回应数」和「串信息」，不必另开一次 `Api/thread`。
 */
internal const val TAIL_PAGE_PROBE = com.qihaodao.xdnmb.data.net.OUT_OF_RANGE_PAGE

/**
 * userHash 是否在屏蔽名单里（1.2.2b）。
 *
 * 名单里的值统一存小写，比较时同样转小写——站点给的 user_hash 大小写不稳定，
 * 逐字比较会漏。空值一律不屏蔽：匿名内容本来就没有可屏蔽的身份。
 */
internal fun isCookieBlocked(userHash: String?, blocked: Set<String>): Boolean {
    val value = userHash?.trim().orEmpty()
    if (value.isEmpty() || blocked.isEmpty()) return false
    return blocked.contains(value.lowercase())
}

/**
 * 串的总页数（1.3.0a 抽成纯函数，便于单测）。
 *
 * 规则：**页数不能小于"已经取到过的最大页"**。
 * 站点的 `ReplyCount` 是滞后的——用户已经能打开第 3 页，说明服务端确有这页，
 * 但计数仍按两页的量算；以前只在"本页满 19 条"时才抬高页数，最后一页往往不满，
 * 于是界面上出现「第 3 页 / 共 2 页」。
 */
internal fun threadTotalPages(
    replyCount: Int,
    maxPageReached: Int,
    perPage: Int = REPLIES_PER_PAGE,
): Int {
    val byCount = if (replyCount <= 0) 1 else ceil(replyCount / perPage.toDouble()).toInt()
    return max(1, max(byCount, maxPageReached))
}

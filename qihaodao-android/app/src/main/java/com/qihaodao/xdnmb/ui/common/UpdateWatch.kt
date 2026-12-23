package com.qihaodao.xdnmb.ui.common

import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.net.REPLIES_PER_PAGE

/**
 * 版本更新提示（1.3.2）。
 *
 * 岛上的更新是「更新串里发新回应」这种形式，没有版本接口可查。所以客户端只在
 * **冷启动时静默看一眼标记串的回应数**：比上次多，就认为那边可能有新内容。
 *
 * 三条自我约束：
 * 1. 只读回应数（`Api/thread` 的超大页码探针，一次约 1 KB），不打开、不缓存正文；
 * 2. 不写浏览历史、不记阅读位置、不进「我的发言」——用户不该在自己的记录里看到它；
 * 3. 失败就当没发生：不提示、不重试，下次启动再说。
 *
 * 1.3.5b 起多一步：**回应数真的变大时**才去取一页（标记串的最后一页），
 * 从中挑出白名单饼干的回应内容一起显示。平时仍然只有 1 次探针，请求量不变。
 */
object UpdateWatch {

    /** 标记串：只读它的回应数。内容是什么无所谓，它只是一个计数器。 */
    const val MARKER_TID = 69661067L

    /** 更新串：新版本公告发在这里。提示里的按钮指向它。 */
    const val UPDATE_TID = 69655993L

    /**
     * 能在提示里出现的那几块饼干（比较前统一去空白、转小写）。
     *
     * 用户指定：不是谁在标记串里回复都会变成公告，只有这几块和管理员算。
     * 这里写死而不是做成设置项——它是运营口径，不该由用户改。
     */
    val ANNOUNCER_HASHES = setOf("wwss6al", "qhikhqh", "8izcsf7")

    /** 这次回复算不算一条可展示的公告。管理员一律算。 */
    fun isAnnouncer(userHash: String?, admin: Boolean?): Boolean {
        if (admin == true) return true
        val hash = userHash?.trim()?.lowercase() ?: return false
        return hash.isNotEmpty() && hash in ANNOUNCER_HASHES
    }

    /**
     * 回应数落在第几页（串内每页 [REPLIES_PER_PAGE] 条）。
     *
     * 只用来取「最后一页」看最新几条；页数至少为 1，回应数为 0 时也读第 1 页。
     */
    fun pageOf(replyCount: Int, perPage: Int = REPLIES_PER_PAGE): Int {
        if (replyCount <= 0 || perPage <= 0) return 1
        return (replyCount + perPage - 1) / perPage
    }

    /**
     * 从一页回应里挑出可展示的公告，最多 [max] 条，按时间顺序返回。
     *
     * 返回的是 [PostDto] 本身而不是处理好的字符串：正文怎么变成纯文本属于
     * `ui/content` 的事（那里有唯一入口 `htmlToPlainText`），这里只管「哪几条算」。
     */
    fun pickAnnouncements(posts: List<PostDto>, max: Int = 3): List<PostDto> =
        posts.asSequence()
            .filter { it.content?.isNotBlank() == true }
            .filter { isAnnouncer(it.userHash, it.admin) }
            .toList()
            .takeLast(max.coerceAtLeast(1))

    /**
     * 该不该提示。
     *
     * [lastCount] 为 **null** 表示还没有基线（第一次装、第一次启动）——此时只记基线、
     * 不提示，否则每个新用户第一次打开就会收到一条没头没尾的「可能有更新」。
     *
     * **必须用 null 而不是 0 表示「没有基线」**：标记串本来就是从 0 条回应开始的，
     * 用 0 当哨兵的话，「0 → 1」这条最关键的变化会被当成「首次启动」吞掉，
     * 等于第一次更新永远不提示（2026-10-23 实测：标记串当时正是 0 条回应）。
     *
     * 回应数变少（管理员删楼）也不提示，但基线照样跟着降，免得之后再涨回来时判断失真。
     */
    fun shouldPrompt(lastCount: Long?, currentCount: Int): Boolean {
        // 当前是 0 条（或异常负数）时不提示：没有新内容可看
        if (currentCount <= 0) return false
        if (lastCount == null) return false
        return currentCount > lastCount
    }
}

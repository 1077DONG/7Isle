package com.qihaodao.xdnmb.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qihaodao.xdnmb.ui.vm.ListSource

/**
 * 主导航只有三项：看串是主线，其余都收进「我的」。
 * 东西多了反而找不到，所以这里刻意保持少。
 */
enum class AppTab(val label: String) {
    Home("版块"),
    Feed("订阅"),
    Me("我的"),
}

/**
 * 「订阅」页的三段。
 * 订阅 = 我在追的；浏览历史 = 我看过的；我的发言 = 我写下的。
 */
enum class LibraryTab { Feed, History, Posts }

/** 「我的发言」内部：自己开的串 / 自己的回应（需求第 22 条）。 */
enum class PostsTab { Threads, Replies }

data class QuoteSeed(
    val postId: Long,
    val author: String?,
)

sealed interface Route {
    val title: String

    data class Thread(
        val tid: Long,
        override val title: String,
        val forumId: Long,
        val forumName: String,
        /** 新版本弹窗的「前往发布串最新回复」：进入后直达最后一页并定位最新回应。 */
        val openLatest: Boolean = false,
    ) : Route

    data class PostThread(
        val forumId: Long,
        val forumName: String,
    ) : Route {
        override val title: String get() = "在「$forumName」发新串"
    }

    data class Reply(
        val tid: Long,
        val threadTitle: String,
        val forumName: String,
        val quote: QuoteSeed? = null,
    ) : Route {
        override val title: String get() = "回复串"
    }

    data object Cookies : Route {
        override val title: String get() = "饼干"
    }

    data object Settings : Route {
        override val title: String get() = "设置"
    }

    data object Blocked : Route {
        override val title: String get() = "屏蔽管理"
    }

    data object LookupThread : Route {
        override val title: String get() = "按串号打开"
    }

    data object Usage : Route {
        override val title: String get() = "使用说明"
    }

    data object Backup : Route {
        override val title: String get() = "数据备份与迁移"
    }

    data object Agreements : Route {
        override val title: String get() = "服务条款与隐私"
    }
}

/**
 * 自己维护一份极简导航栈：平板双栏时「左列表右详情」的形态比 NavHost 更好控制，
 * 不需要为响应式布局做额外适配。
 */
class AppNavState {

    var tab by mutableStateOf(AppTab.Home)
        private set

    var boardId by mutableStateOf(4L)
        private set
    var boardName by mutableStateOf("综合版1")
        private set
    var timelineId by mutableStateOf<Long?>(null)
        private set
    var timelineName by mutableStateOf("")
        private set

    /**
     * 「订阅」页里的分段与「我的发言」的二级分段。
     *
     * 放在这里而不是页面内部 `remember`：进串详情时整页会离开组合，
     * 用 remember 的话回来会跳回第一段。与滚动位置提级是同一个道理。
     */
    var libraryTab by mutableStateOf(LibraryTab.Feed)
        private set
    var postsSubTab by mutableStateOf(PostsTab.Threads)
        private set

    /**
     * 「订阅」页的视图状态（1.3.19 #8）：分类、搜索、来源版块、仅看有更新、展开态。
     *
     * 放在路由之上：进串 / 进详情时整页离开组合也还在，回来第一帧就按原分类与筛选渲染；
     * 离开订阅 tab 或切换订阅分段时用 [LibraryViewState.resetForLeave] 重置回「全部」。
     */
    var libraryView by mutableStateOf(LibraryViewState())
        private set

    /**
     * 订阅列表的位置锚点（1.3.19 #8）：首条可见串 id + 偏移 + 上下相邻串。
     *
     * 由列表页在滚动停下 / 点开串时写回；返回订阅列表时按 id 在当前列表里重新定位，
     * 不再拿旧数字下标硬顶。是普通 Compose 状态（值相同不会触发重组），不落盘。
     */
    var feedAnchor by mutableStateOf<FeedListAnchor?>(null)

    /** 订阅页视图状态的统一更新入口（不可变数据类，所有改动走 copy）。 */
    fun updateLibraryView(transform: (LibraryViewState) -> LibraryViewState) {
        libraryView = transform(libraryView)
    }

    /** 离开订阅 tab / 切换订阅分段：回到「全部」，清搜索、筛选与展开态。 */
    fun resetLibraryView() {
        libraryView = libraryView.resetForLeave()
        // 位置锚点也属于上一次筛选上下文：切 tab / 离开订阅后不能拿旧列表的位置滚动新列表。
        feedAnchor = null
    }

    /** 三个入口都指向同一页，只是定位到不同分段。「我的」里的两个入口走这里。 */
    fun openLibrary(segment: LibraryTab) {
        libraryTab = segment
        tab = AppTab.Feed
        stack.clear()
        resetLibraryView()
    }

    fun selectLibraryTab(value: LibraryTab) {
        // 换段沿既有约定清掉搜索与筛选（避免把「历史」里搜的词带到「订阅」）；
        // 重复点当前段不重置（与旧的 LaunchedEffect(segment) 行为一致）。
        if (value != libraryTab) {
            libraryView = libraryView.resetForSegmentChange()
            feedAnchor = null
        }
        libraryTab = value
    }

    fun selectPostsSubTab(value: PostsTab) {
        postsSubTab = value
    }

    val stack = mutableStateListOf<Route>()

    val current: Route? get() = stack.lastOrNull()

    val source: ListSource
        get() = timelineId?.let { ListSource.Timeline(it, timelineName) }
            ?: ListSource.Forum(boardId, boardName)

    /**
     * 切换底部/侧边标签。
     * 宽屏时保留详情栏（可以一边翻版块一边看串），窄屏时必须清栈，
     * 否则点了标签界面看起来没反应。
     */
    /**
     * 切换主功能区。
     *
     * 三个区域相互独立：换区域时把原来的二级界面（串详情、编辑器等）一并关掉，
     * 切回来看到的是该区域的根页面，而不会停在上次打开的详情里。
     */
    fun switchTab(next: AppTab) {
        tab = next
        // 从底栏点回「订阅」时落到第一段；「我的」里的入口走 openLibrary 定位到指定段
        if (next == AppTab.Feed) libraryTab = LibraryTab.Feed
        stack.clear()
        // 离开订阅 tab（或从别处进入）一律回到「全部」并清搜索 / 筛选，不跨 tab 永久记住。
        resetLibraryView()
    }

    fun selectForum(id: Long, name: String) {
        boardId = id
        boardName = name
        timelineId = null
        timelineName = ""
        tab = AppTab.Home
        stack.clear()
        resetLibraryView()
    }

    fun selectTimeline(id: Long, name: String) {
        timelineId = id
        timelineName = name
        tab = AppTab.Home
        stack.clear()
        resetLibraryView()
    }

    fun push(route: Route) {
        // 避免同一个串被连续压栈两次
        val last = stack.lastOrNull()
        if (last is Route.Thread && route is Route.Thread && last.tid == route.tid) return
        stack.add(route)
    }

    fun replaceTop(route: Route) {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
        stack.add(route)
    }

    fun pop(): Boolean {
        if (stack.isEmpty()) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun popTo(tid: Long) {
        while (stack.size > 1 && (stack.last() as? Route.Thread)?.tid != tid) {
            stack.removeAt(stack.lastIndex)
        }
    }

    fun clearStack() = stack.clear()

    /**
     * 系统返回 / 返回手势该做什么（1.3.19 #9）。规则本身在 [decideBackAction] 纯函数里，
     * 与界面宽度无关：单栏、600–839dp 侧栏单栏、840dp+ 双栏走同一套层级。
     */
    fun backAction(): BackAction = decideBackAction(tab, stack.size, libraryTab)

    /** BackHandler 的启用条件：所有可回退的层级都要启用，板块根交回系统。 */
    fun canGoBack(): Boolean = backAction() != BackAction.SystemBack

    /**
     * 执行系统返回。返回 true = 已由应用处理；false = 应交给系统（板块根，退出应用）。
     *
     * 订阅 tab 的发言 / 历史分段回到订阅分段；订阅分段与我的根都回板块 tab，
     * 且回板块不清版块 / 时间线。「我的 → 我的发言」走订阅 tab 的发言分段，
     * 所以先回订阅分段再回板块，不额外回「我的」。
     */
    fun handleBack(): Boolean = when (backAction()) {
        BackAction.PopStack -> pop()
        BackAction.ToFeedSegment -> {
            selectLibraryTab(LibraryTab.Feed)
            true
        }
        BackAction.ToHomeTab -> {
            switchTab(AppTab.Home)
            true
        }
        BackAction.SystemBack -> false
    }

    fun openThread(
        tid: Long,
        title: String,
        forumId: Long,
        forumName: String,
        openLatest: Boolean = false,
    ) {
        val existingIndex = stack.indexOfFirst { it is Route.Thread && it.tid == tid }
        if (existingIndex >= 0) {
            // 重访已在栈里的串（1.3.17c 修）：旧实现是「把它上面的全弹掉」，
            // 于是 A→B 在 B 里点 A 只留下 [A]，返回直接回列表，与「返回上一个串」相反。
            // 现在：先摘掉旧位置，再按「只保留一层上一个串」重新压入，
            // 保证不管跳回哪个旧串，返回都能回到刚才看的那一个。
            stack.removeAt(existingIndex)
            while (stack.size >= 2 && stack[stack.size - 2] is Route.Thread) {
                stack.removeAt(stack.size - 2)
            }
            stack.add(Route.Thread(tid, title, forumId, forumName, openLatest))
            return
        }
        // 正在看另一个串时（从串内点串号/链接跳转）：
        // 用户明确要求「返回应回到上一个串」，而不是直接回主页/列表。
        // 但为了不让栈无限变长（连着跳五六个串要按五次返回），这里只保留**一层**上一个串：
        // A → B → C 时栈里是 [B, C]，返回一次回 B，再返回回列表。
        if (stack.lastOrNull() is Route.Thread) {
            while (stack.size >= 2 && stack[stack.size - 2] is Route.Thread) {
                stack.removeAt(stack.size - 2)
            }
            stack.add(Route.Thread(tid, title, forumId, forumName, openLatest))
            return
        }
        push(Route.Thread(tid, title, forumId, forumName, openLatest))
    }
}

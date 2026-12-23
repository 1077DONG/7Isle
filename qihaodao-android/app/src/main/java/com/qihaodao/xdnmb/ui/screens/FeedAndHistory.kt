package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.SubGroup
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.displayUserHashOrNull
import com.qihaodao.xdnmb.data.model.VisitedThread
import com.qihaodao.xdnmb.data.store.GroupCreate
import com.qihaodao.xdnmb.data.store.SubGroupStore
import com.qihaodao.xdnmb.ui.AppNavState
import com.qihaodao.xdnmb.ui.FeedListAnchor
import com.qihaodao.xdnmb.ui.LibraryDataState
import com.qihaodao.xdnmb.ui.LibraryTab
import com.qihaodao.xdnmb.ui.LibraryViewState
import com.qihaodao.xdnmb.ui.PostsTab
import com.qihaodao.xdnmb.ui.captureFeedAnchor
import com.qihaodao.xdnmb.ui.common.EmptyBox
import com.qihaodao.xdnmb.ui.common.ErrorBox
import com.qihaodao.xdnmb.ui.common.InlineLoading
import com.qihaodao.xdnmb.ui.common.LoadingBox
import com.qihaodao.xdnmb.ui.common.displayTime
import com.qihaodao.xdnmb.ui.common.generateQrImageBitmap
import com.qihaodao.xdnmb.ui.common.onDoubleTap
import com.qihaodao.xdnmb.ui.common.rememberCopyToClipboard
import com.qihaodao.xdnmb.ui.components.CookieChip
import com.qihaodao.xdnmb.ui.components.ThreadCard
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import com.qihaodao.xdnmb.ui.effectiveGroupFilter
import com.qihaodao.xdnmb.ui.settleGroupFilter
import com.qihaodao.xdnmb.ui.vm.FeedViewModel
import kotlinx.coroutines.launch

/**
 * 「订阅」页。
 *
 * 这一页合了原先三处内容：订阅列表、浏览历史、我的发言。
 * 三者都是「我追的内容 + 我留下痕迹的内容」，合成一页后每一段都不至于太空。
 *
 * **分段序号与「我的发言」内部的二级分段都由 `AppNavState` 持有**，
 * 不是这里的 `remember`：进串详情时整页会离开组合，用 remember 的话
 * 回来会跳回订阅段（这正是第 3 条「自动跳顶」的同一类毛病）。
 * 同理，三个列表的滚动状态、视图状态（[LibraryViewState]）、筛选所需的数据
 * （[LibraryDataState]）与位置锚点（[FeedListAnchor]）都由调用方在路由之上持有：
 * 进串再回来第一帧就能按原分类 / 搜索 / 筛选与锚点恢复（1.3.19 #8）。
 *
 * 视图状态与锚点**由本 composable 自己从 [AppNavState] 读取**（不经过 AppRoot / TabContent
 * 传值）：搜索每敲一个字只重组列表页；位置锚点在滚动停下时更新时，本页不读它、仅在
 * 效果启动 / 写回时访问，所以连列表页都不会因写锚点而重组（1.3.19 审查 P2）。
 */

@Composable
fun LibraryScreen(
    container: AppContainer,
    vm: FeedViewModel,
    segment: LibraryTab,
    onSegmentChange: (LibraryTab) -> Unit,
    postsSubTab: PostsTab,
    onPostsSubTabChange: (PostsTab) -> Unit,
    boardNameOf: (Long) -> String?,
    onOpenThread: (Long, String, Long, String) -> Unit,
    onToast: (String) -> Unit,
    /** 主导航状态（路由之上）：本页直接读其中的视图状态 / 位置锚点，避免父级重组。 */
    nav: AppNavState,
    /** 路由之上的订阅页数据：分类归属、静音、阅读基线、历史、发言等。 */
    libraryData: LibraryDataState,
    modifier: Modifier = Modifier,
    feedListState: LazyListState = rememberLazyListState(),
    historyListState: LazyListState = rememberLazyListState(),
    postsListState: LazyListState = rememberLazyListState(),
    /** 进页面就打开分类管理（1.3.8c）：「我的 → 订阅分类」直达用。 */
    openGroupManage: Boolean = false,
    onGroupManageOpened: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()

    /**
     * 视图状态一律从路由之上读（读发生在**本 composable 自己的重组作用域**里，
     * 而不是 AppRoot / TabContent 的 Box scope），改的时候整对象 copy 回去。
     */
    val view = nav.libraryView
    val updateView: ((LibraryViewState) -> LibraryViewState) -> Unit = { nav.updateLibraryView(it) }
    val query = view.query
    val searching = view.searching
    val boardFilter = view.boardFilter
    val onlyFresh = view.onlyFresh
    val groupBarExpanded = view.groupBarExpanded
    val boardBarExpanded = view.boardBarExpanded
    val cookieFilter = view.cookieFilter

    var showIdDialog by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    /** 分类索引面板（1.3.6e）：分类多时用搜索面板代替横滑条。 */
    var groupIndexOpen by remember { mutableStateOf(false) }
    /** 选中的键：订阅 / 历史用串号，我的发言用记录时间戳。 */
    val selected = remember { mutableStateListOf<Long>() }

    /** 统一复制入口（长按卡片菜单用），提示语口径由它一处决定。 */
    val copy = rememberCopyToClipboard(onToast)

    // 订阅页的数据也在路由之上（AppRoot 持续收集、只让本页读取）：进串回来第一帧就有
    // 分类归属 / 静音名单 / 阅读基线，不会先按空数据闪一下空列表再补齐（1.3.19 #8）。
    val visited = libraryData.visited
    val myPosts = libraryData.myPosts
    val feedSeen = libraryData.feedSeen
    /**
     * 列表基线（1.2.2a）：从没点开过的串拿它当比较基准，
     * 于是「+N 新回应」不再只属于第 1 页或点开过的串。
     */
    val feedBaseline = libraryData.feedBaseline
    val feedState = vm.state

    // ------------------------------------------------------------ 订阅分类（1.3.1a）
    val subGroups = libraryData.subGroups
    val subTies = libraryData.subTies
    // 静音名单（1.3.9）：只影响「有没有新回应」的提示，不影响订阅与内容
    val mutedTids = libraryData.mutedTids

    /**
     * 当前分类筛选（1.3.19 #8）。语义：
     * - 从「板块」「我的」或冷启动进入 → **全部**（离开订阅 tab / 换分段时由 AppNavState 重置）；
     * - 在某个分类里点开串、看完返回 → 仍是那个分类，且**第一帧**就按它渲染
     *   （状态在路由之上，不再靠 LaunchedEffect 在首帧之后补回）。
     *
     * 分类已删仍回「全部」；分类列表尚未读出时不误判。关键：「是否已经真正收到过一次分类
     * 数据（含空表）」的标志放在路由之上的 [LibraryDataState.groupsLoaded] —— 单栏返回
     * 组合重建也不会退回 false，所以自建分类全部删光后旧 id 也能回「全部」；而首次收到前
     * 不判已删，不会把冷启动 / 恢复中的有效分类误打回全部。数据流已在 AppRoot 持有，
     * 恢复时一般已就绪；用 effectiveGroupFilter 在组合期直接得到有效值，避免先空一帧。
     */
    val groupsReady = libraryData.groupsLoaded
    val groupIds = remember(subGroups) { subGroups.map { it.id } }
    val groupFilter = effectiveGroupFilter(view.groupFilter, groupIds, groupsReady)
    LaunchedEffect(groupsReady, view.groupFilter, groupIds) {
        if (!groupsReady) return@LaunchedEffect
        // 已删分类回「全部」；虚拟分类「静音」与系统分类由 settleGroupFilter 一并认。
        updateView { it.settleGroupFilter(groupIds, groupsLoaded = true) }
    }
    // 自动全量加载跑完（不是被停）：给一句结果，免得用户以为一直没动（1.3.9b）。
    // 必须记住"刚才真的在跑"，否则每次进这一页都会误报一次"已全部加载完成"。
    var autoWasActive by remember { mutableStateOf(false) }
    LaunchedEffect(vm.autoLoading) {
        if (vm.autoLoading) {
            autoWasActive = true
        } else if (autoWasActive) {
            autoWasActive = false
            if (!vm.autoStoppedEarly && vm.state.endReached && vm.state.items.isNotEmpty()) {
                onToast("订阅已全部加载完成：${vm.state.items.size} 条")
            }
        }
    }
    val defaultGroupIndex = libraryData.defaultGroupIndex

    /** 长按或「归类」要处理的那几条。非空即弹分类弹窗。 */
    var assignTargets by remember { mutableStateOf<List<ThreadDto>>(emptyList()) }
    var assignOpen by remember { mutableStateOf(false) }
    var groupsOpen by remember { mutableStateOf(false) }
    /**
     * 双栏时订阅列表常驻组合，不再像单栏那样「离开后返回」自动获得新的提示机会。
     * 从串详情返回、或关上分类相关弹层时换代，只让**下一条尚未看过的**订阅提示出现。
     */
    var feedHintEpoch by remember { mutableIntStateOf(0) }
    val feedHintCovered = nav.current != null || assignOpen || groupsOpen || groupIndexOpen || showIdDialog
    var feedHintWasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(feedHintCovered) {
        if (feedHintWasCovered && !feedHintCovered) feedHintEpoch++
        feedHintWasCovered = feedHintCovered
    }
    LaunchedEffect(openGroupManage) {
        if (openGroupManage) {
            groupsOpen = true
            onGroupManageOpened()
        }
    }

    /** 分类条末端「新建」的输入弹窗（1.3.7c）。 */
    var createGroupOpen by remember { mutableStateOf(false) }

    /** 每个分类下有多少条（含默认与全部），分类条上直接标出来。 */
    val groupCounts = remember(feedState.items, subGroups, subTies) {
        val counts = LinkedHashMap<String, Int>()
        counts[GROUP_ALL] = feedState.items.size
        counts[GROUP_DEFAULT] = feedState.items.count { subTies[it.id] == null }
        subGroups.forEach { g -> counts[g.id] = feedState.items.count { subTies[it.id] == g.id } }
        counts
    }

    // 每次走进订阅页都补一次「这些串现在有多少回应」：世代 +1 之后，
    // 当前可见的条目会各自重问一次，看不见的订阅一个请求都不发。
    LaunchedEffect(Unit) {
        vm.ensureLoaded()
        vm.invalidateCounts()
    }
    LaunchedEffect(vm.idMessage) {
        vm.idMessage?.let {
            onToast(it)
            vm.consumeIdMessage()
        }
    }
    // 切段就把多选清干净；搜索 / 筛选 / 分类已由 AppNavState.selectLibraryTab 在切段时重置
    // （同一套重置规则是 LibraryViewState 的纯函数，便于单测），这里不再逐项手写。
    var segmentInited by remember { mutableStateOf(false) }
    LaunchedEffect(segment) {
        if (!segmentInited) { segmentInited = true; return@LaunchedEffect }
        selecting = false
        selected.clear()
    }

    val outgoing = remember(myPosts) { myPosts.filter { it.resto == 0L } }
    val replies = remember(myPosts) { myPosts.filter { it.resto != 0L } }
    val postsSource = if (postsSubTab == PostsTab.Replies) replies else outgoing

    // 按**站点身份编号**分组（1.3.18 定稿）：直接用每条发言记录里的 userHash。
    // 纯本地、不联网，也不需要和饼干管理里的原始饼干值做任何对应。
    // 编号原样显示，大小写敏感（用户明确要求「大小写也要一样」）。
    val cookieOptions = remember(myPosts) {
        myPosts.map { com.qihaodao.xdnmb.ui.common.CookieFilter.key(it.userHash) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
            .map { hash -> hash to hash }
    }

    // 选中的饼干从记录里消失（删光了 / 被清理）时自动取消筛选，否则列表会卡在空态（1.3.17c）
    LaunchedEffect(cookieOptions) {
        if (cookieFilter != null && cookieOptions.none { it.first == cookieFilter }) {
            updateView { it.copy(cookieFilter = null) }
        }
    }

    /**
     * 过滤后的三段清单都在这里算。
     *
     * 多选的「全选」必须按**过滤后**的清单来，否则在「筛选到某个版块」或
     * 「搜索中」时点全选再删除，会把当前看不见的条目一起删掉。
     */
    val feedItems = remember(
        feedState.items, query, boardFilter, onlyFresh, feedSeen, feedBaseline,
        groupFilter, subTies, mutedTids,
    ) {
        feedState.items.filter { thread ->
            val tid = thread.id
            val inGroup = when (groupFilter) {
                GROUP_ALL -> true
                GROUP_DEFAULT -> subTies[tid] == null
                // 虚拟分类「静音」：只看被静音提示的那几条，用于集中管理
                GROUP_MUTED -> mutedTids.contains(tid)
                else -> subTies[tid] == groupFilter
            }
            inGroup &&
                (boardFilter == null || thread.fid == boardFilter) &&
                // 「仅看有更新」放在同一处筛，多选「全选」自然只覆盖看得见的条目
                (!onlyFresh || (!mutedTids.contains(tid) && freshCountOf(thread, feedSeen, feedBaseline) > 0)) &&
                matches(query, thread.title, thread.content, thread.id.toString())
        }
    }
    val historyItems = remember(visited, query) {
        visited.filter { matches(query, it.preview, it.title, it.forumName, it.tid.toString()) }
    }
    val postsItems = remember(postsSource, query, cookieFilter) {
        postsSource.filter {
            com.qihaodao.xdnmb.ui.common.CookieFilter.matches(it.userHash, cookieFilter) &&
                matches(query, it.content, it.title, it.forumName, it.tid.toString())
        }
    }

    /**
     * 点开串之前，把订阅列表此刻的位置记到路由之上（1.3.19 #8）。
     *
     * 记的是「首条可见串 id + 它被屏幕上边缘吃掉的偏移」，外加它在当前筛选结果里的
     * 下一条 / 上一条相邻串；返回时按 id 在当前列表里重新定位，不再拿旧数字下标硬顶。
     * 只在订阅段记录——历史 / 发言段没有分类，列表本身在路由之上，不需要锚点。
     */
    val openThreadFromLibrary: (Long, String, Long, String) -> Unit = { tid, title, fid, fname ->
        if (segment == LibraryTab.Feed) {
            val visible = feedListState.layoutInfo.visibleItemsInfo
            val firstThread = visible.firstOrNull { it.key is Long }
            // 只有锚点串就是屏幕上最上面那一项时，firstVisibleItemScrollOffset 才是它自己的偏移；
            // 上面还压着提示条时记 0（与串内阅读位置同一口径，见 ThreadDetailScreen）。
            val offset = if (firstThread != null && visible.firstOrNull()?.key == firstThread.key) {
                feedListState.firstVisibleItemScrollOffset
            } else {
                0
            }
            captureFeedAnchor(
                threadIds = feedItems.map { it.id },
                firstVisibleTid = firstThread?.key as? Long,
                offsetPx = offset,
            )?.let { nav.feedAnchor = it }
        }
        onOpenThread(tid, title, fid, fname)
    }

    // 分段器上的数字用「总量」而不是「过滤后的数量」，这样它同时就是一枚概览
    val feedCount = feedState.items.size
    val historyCount = visited.size
    val postsCount = myPosts.size

    /**
     * 订阅列表为空时的说明。要分清两件事：
     * 「筛选/检索把它筛没了」与「这个分类里确实一条都没有」——
     * 后者不是出错，而是用户还没开始归类，提示要指向下一步动作。
     */
    val feedEmptyHint: Pair<String, String?> = remember(
        query, boardFilter, onlyFresh, groupFilter, subGroups,
    ) {
        val filtered = query.isNotBlank() || boardFilter != null || onlyFresh
        when {
            filtered -> "没有匹配的串" to "可更换关键词，或把上方的筛选条件放宽。"
            groupFilter == GROUP_MUTED -> "没有被静音的串" to
                "在订阅长按面板里开启「不再提示新回应」后，它会出现在这里。"
            groupFilter == GROUP_DEFAULT -> "默认分类里没有串" to
                "您已经把订阅全部分好了类。点分类条上的其他分类，或「全部」查看订阅。"
            else -> {
                val name = subGroups.firstOrNull { it.id == groupFilter }?.name ?: "该分类"
                "「$name」里还没有串" to "长按任意订阅，或在多选后点「归类」，即可把串分到这里。"
            }
        }
    }

    Column(modifier.fillMaxSize()) {

        // ---------------------------------------------------------------- 分段 + 检索
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 2.dp)
                // 双击这一行的空白处 = 回到本段列表顶部（1.2.2a）。
                // 订阅段顺带刷新一次；历史/发言是本地数据，没有「刷新」这回事。
                .onDoubleTap {
                    val target = when (segment) {
                        LibraryTab.Feed -> feedListState
                        LibraryTab.History -> historyListState
                        LibraryTab.Posts -> postsListState
                    }
                    scope.launch { target.animateScrollToItem(0) }
                    if (segment == LibraryTab.Feed) vm.refresh()
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 刻意不给它 weight：Row 会先量不加权的子项，分段控件因此能拿到自己的
            // 完整固有宽度。若写成 weight(1f, fill = false)，它会和后面的 Spacer
            // 平分剩余宽度，被压窄后「订阅 12」就折成两行（2026-09-27 真机复现）。
            SingleChoiceSegmentedButtonRow {
                SegmentLabel("订阅", feedCount, segment == LibraryTab.Feed, 0, 3, LibraryTab.Feed, onSegmentChange)
                SegmentLabel("历史", historyCount, segment == LibraryTab.History, 1, 3, LibraryTab.History, onSegmentChange)
                SegmentLabel("发言", postsCount, segment == LibraryTab.Posts, 2, 3, LibraryTab.Posts, onSegmentChange)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                updateView { v ->
                    val next = !v.searching
                    v.copy(searching = next, query = if (next) v.query else "")
                }
            }) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = if (searching) "关闭搜索" else "搜索",
                    tint = if (searching) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 三段都能多选：订阅是多选取消订阅，后两段是多选删除
            IconButton(onClick = {
                selecting = !selecting
                if (!selecting) selected.clear()
            }) {
                Icon(
                    Icons.Rounded.Checklist,
                    contentDescription = if (selecting) "退出多选" else "多选",
                    tint = if (selecting) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 订阅段专属的身份条（1.2.1b）：这一页的内容形态与版块列表很像，
        // 靠它一眼分清「我是在订阅还是在版块」。
        // 1.3.1a 起订阅 ID 也收进这一条（原先单独占一行），腾出的位置给分类条。
        if (segment == LibraryTab.Feed) {
            FeedBanner(
                count = feedCount,
                refreshing = feedState.refreshing,
                // 1.3.5b：订阅段刷新也回顶（这是列表页，不是串内）
                onRefresh = {
                    scope.launch { feedListState.animateScrollToItem(0) }
                    vm.refresh()
                },
                onManageId = { showIdDialog = true },
            )
        }

        if (searching) {
            OutlinedTextField(
                value = query,
                onValueChange = { text -> updateView { it.copy(query = text) } },
                placeholder = { Text("在本段内检索", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { updateView { it.copy(query = "") } }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "清除", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }

        if (selecting) {
            val candidates = when (segment) {
                LibraryTab.Feed -> feedItems.map { it.id }
                LibraryTab.History -> historyItems.map { it.tid }
                else -> postsItems.map { it.timestamp }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "已选 ${selected.size} 项",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    if (selected.size == candidates.size) selected.clear()
                    else {
                        selected.clear()
                        selected.addAll(candidates)
                    }
                }) {
                    Text(if (candidates.isNotEmpty() && selected.size == candidates.size) "全不选" else "全选")
                }
                // 多选后再归类：逐条长按太慢，一次勾一批统一归类（1.3.1a）
                if (segment == LibraryTab.Feed) {
                    TextButton(
                        onClick = {
                            assignTargets = feedState.items.filter { it.id in selected }
                            assignOpen = true
                        },
                        enabled = selected.isNotEmpty(),
                    ) { Text("归类") }
                }
                TextButton(
                    onClick = {
                        val picked = selected.toList()
                        if (picked.isEmpty()) return@TextButton
                        scope.launch {
                            when (segment) {
                                LibraryTab.Feed -> vm.unsubscribe(picked)
                                LibraryTab.History -> container.history.removeVisits(picked)
                                else -> container.history.removeMyPosts(picked)
                            }
                        }
                        onToast(
                            when (segment) {
                                LibraryTab.Feed -> "已取消订阅 ${picked.size} 个串"
                                LibraryTab.History -> "已移除 ${picked.size} 条浏览记录"
                                else -> "已删除 ${picked.size} 条发言记录"
                            },
                        )
                        selecting = false
                        selected.clear()
                    },
                    enabled = selected.isNotEmpty(),
                ) {
                    Text(
                        when (segment) {
                            LibraryTab.Feed -> "取消订阅"
                            else -> "删除"
                        },
                    )
                }
            }
        }

        // 订阅段的分类条（1.3.1a）。取代了原先单独一行的「订阅 ID」条：
        // 分类是本页的主要动作，而订阅 ID 属于「偶尔看一眼」，收进上面的身份条即可。
        if (segment == LibraryTab.Feed) {
            FeedGroupBar(
                groups = subGroups,
                selected = groupFilter,
                counts = groupCounts,
                onSelect = { picked ->
                    updateView { it.copy(groupFilter = picked) }
                    selected.clear()
                },
                onManage = { groupsOpen = true },
                expanded = groupBarExpanded,
                onToggleExpand = { updateView { it.copy(groupBarExpanded = !it.groupBarExpanded) } },
                onOpenIndex = { groupIndexOpen = true },
                onCreateGroup = { createGroupOpen = true },
                defaultIndex = defaultGroupIndex,
                mutedCount = mutedTids.size,
            )

            // 分类索引面板（1.3.6e）：分类一多，横滑条就不好使了。
            // 面板里能搜索、能看到每个分类有多少条，比在一条缝里左右划快得多。
            if (groupIndexOpen) {
                GroupIndexSheet(
                    groups = subGroups,
                    defaultIndex = defaultGroupIndex,
                    selected = groupFilter,
                    counts = groupCounts,
                    onSelect = { picked ->
                        updateView { it.copy(groupFilter = picked) }
                        selected.clear()
                        groupIndexOpen = false
                    },
                    onManage = { groupIndexOpen = false; groupsOpen = true },
                    onDismiss = { groupIndexOpen = false },
                )
            }
        }

        // 订阅段：筛选行。左边「仅看有更新」恒在，右边来源版块筛选只在国内来源≥2 时出现。
        // 放在这一行而不是顶部那条（三段 + 检索 + 多选）里：顶部那行在窄屏本来就紧。
        if (segment == LibraryTab.Feed) {
            val chips = remember(feedState.items, boardNameOf) {
                feedState.items.mapNotNull { it.fid?.takeIf { fid -> fid > 0L } }
                    .distinct()
                    // 按版块编号从小到大排（用户第 3 条），找起来有顺序可循
                    .sorted()
                    .mapNotNull { fid -> boardNameOf(fid)?.let { fid to it } }
            }
            // 来源版块多了也能展开成多行（1.3.3），与分类条同一个组件
            CollapsibleFilterBar(
                expanded = boardBarExpanded,
                itemCount = if (chips.size >= 2) chips.size + 2 else 1,
                onToggleExpand = { updateView { it.copy(boardBarExpanded = !it.boardBarExpanded) } },
            ) {
                FilterChip(
                    selected = onlyFresh,
                    onClick = { updateView { it.copy(onlyFresh = !it.onlyFresh) } },
                    label = { Text("仅看有更新", style = MaterialTheme.typography.labelSmall) },
                )
                if (chips.size >= 2) {
                    FilterChip(
                        selected = boardFilter == null,
                        onClick = { updateView { it.copy(boardFilter = null) } },
                        label = { Text("全部", style = MaterialTheme.typography.labelSmall) },
                    )
                    chips.forEach { (fid, name) ->
                        FilterChip(
                            selected = boardFilter == fid,
                            onClick = {
                                updateView { it.copy(boardFilter = if (it.boardFilter == fid) null else fid) }
                            },
                            label = { Text(name, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // ---------------------------------------------------------------- 段内容
        Box(Modifier.weight(1f)) {
            when (segment) {
                LibraryTab.Feed -> FeedSegment(
                    container = container,
                    vm = vm,
                    items = feedItems,
                    autoPage = query.isBlank() && boardFilter == null,
                    selecting = selecting,
                    selected = selected,
                    seen = feedSeen,
                    baseline = feedBaseline,
                    boardNameOf = boardNameOf,
                    listState = feedListState,
                    // 位置锚点交给列表自己处理：头部提示条就在 FeedSegment 里，它能精确算出
                    // 头部项数，不依赖可能还是旧值的 layoutInfo（见 FeedSegment 的恢复逻辑）。
                    // 用 provider 延迟到效果启动 / 写回时才读 nav 的 State：锚点变化不触发重组。
                    anchorProvider = { nav.feedAnchor },
                    onAnchorChange = { nav.feedAnchor = it },
                    onToast = onToast,
                    onOpenThread = { thread ->
                        openThreadFromLibrary(
                            thread.id,
                            thread.displayTitle,
                            thread.fid ?: 0L,
                            boardNameOf(thread.fid ?: 0L).orEmpty().ifBlank { "订阅" },
                        )
                    },
                    onCopy = copy,
                    onLongPressThread = { thread ->
                        // 多选模式下走勾选，不弹分类；否则长按直接开分类弹窗
                        if (!selecting) {
                            assignTargets = listOf(thread)
                            assignOpen = true
                        }
                    },
                    emptyHint = feedEmptyHint,
                    muted = mutedTids,
                    guideEpoch = feedHintEpoch,
                )

                LibraryTab.History -> {
                    if (historyItems.isEmpty()) {
                        EmptyBox(
                            if (query.isBlank()) "暂无浏览记录" else "没有匹配的浏览记录",
                            if (query.isBlank()) "浏览过的串将自动记录于此。" else null,
                        )
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), state = historyListState) {
                            items(historyItems, key = { it.tid }) { item ->
                                VisitedRow(
                                    item = item,
                                    selecting = selecting,
                                    checked = item.tid in selected,
                                    onClick = {
                                        if (selecting) toggle(selected, item.tid)
                                        else openThreadFromLibrary(item.tid, item.title, item.forumId, item.forumName)
                                    },
                                )
                                HorizontalDivider(
                                    Modifier.padding(horizontal = 14.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }
                    }
                }

                else -> PostsSegment(
                    items = postsItems,
                    subTab = postsSubTab,
                    onSubTabChange = onPostsSubTabChange,
                    outgoingCount = outgoing.size,
                    replyCount = replies.size,
                    filtered = query.isNotBlank() || cookieFilter != null,
                    selecting = selecting,
                    selected = selected,
                    listState = postsListState,
                    cookieOptions = cookieOptions,

                    filterCookie = cookieFilter,
                    onCookieFilter = { picked -> updateView { it.copy(cookieFilter = picked) } },
                    onOpen = { item ->
                        val tid = if (item.resto != 0L) item.resto else item.id
                        openThreadFromLibrary(tid, item.title, item.forumId, item.forumName)
                    },
                )
            }
        }
    }

    if (showIdDialog) {
        SubscriptionIdDialog(
            currentId = vm.subscriptionId,
            onDismiss = { showIdDialog = false },
            onApply = { input ->
                if (vm.switchSubscriptionId(input)) showIdDialog = false
            },
            onReset = { vm.resetSubscriptionId() },
        )
    }

    // 分类条「新建」：只建分类、不归入任何串（1.3.7c）。
    // 归入动作仍走长按/归类面板里的那条路径，这里保持单一职责。
    if (createGroupOpen) {
        var newGroupName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { createGroupOpen = false },
            title = { Text("新建分类", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it.take(SubGroupStore.MAX_NAME_LENGTH) },
                    singleLine = true,
                    placeholder = { Text("分类名", style = MaterialTheme.typography.bodySmall) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            when (val result = container.subGroups.create(newGroupName)) {
                                is GroupCreate.Ok -> {
                                    updateView { it.copy(groupFilter = result.group.id) }
                                    onToast("已新建「${result.group.name}」")
                                    createGroupOpen = false
                                }
                                GroupCreate.Blank -> onToast("分类名不能为空")
                                GroupCreate.Duplicate -> onToast("已有同名分类")
                                GroupCreate.Reserved ->
                                    onToast("「默认分类」「全部」是保留名，请换一个")
                                GroupCreate.TooMany ->
                                    onToast("最多 ${SubGroupStore.MAX_GROUPS} 个分类，请先解散一些")
                            }
                        }
                    },
                ) { Text("新建") }
            },
            dismissButton = {
                TextButton(onClick = { createGroupOpen = false }) { Text("取消") }
            },
        )
    }

    if (assignOpen && assignTargets.isNotEmpty()) {
        SubscriptionGroupSheet(
            threads = assignTargets,
            groups = subGroups,
            defaultIndex = defaultGroupIndex,
            currentGroupId = assignTargets.singleOrNull()?.let { subTies[it.id] },
            onDismiss = { assignOpen = false },
            onPick = { groupId ->
                val tids = assignTargets.map { it.id }
                val name = subGroups.firstOrNull { it.id == groupId }?.name
                scope.launch {
                    container.subGroups.assign(tids, groupId)
                    onToast(
                        if (groupId == null) "已移回默认分类"
                        else "已归入「${name.orEmpty()}」",
                    )
                }
                // 归完之后多半已经不在当前分类里了，留着勾选只会让人以为还得再点一次
                selected.clear()
                assignOpen = false
            },
            onCreateAndPick = { rawName ->
                val tids = assignTargets.map { it.id }
                scope.launch {
                    when (val result = container.subGroups.create(rawName)) {
                        is GroupCreate.Ok -> {
                            container.subGroups.assign(tids, result.group.id)
                            // 新建之后直接切到新分类：刚归进去的串就在眼前，看得见结果
                            updateView { it.copy(groupFilter = result.group.id) }
                            onToast("已新建「${result.group.name}」并归入")
                        }
                        GroupCreate.Blank -> onToast("分类名不能为空")
                        GroupCreate.Duplicate -> onToast("已有同名分类")
                        GroupCreate.Reserved -> onToast("「默认分类」「全部」是保留名，请换一个")
                        GroupCreate.TooMany ->
                            onToast("最多 ${SubGroupStore.MAX_GROUPS} 个分类，请先解散一些")
                    }
                }
                selected.clear()
                assignOpen = false
            },
            onCopy = copy,
            muted = assignTargets.any { mutedTids.contains(it.id) },
            onToggleMute = {
                val targets = assignTargets.map { it.id }
                scope.launch {
                    val anyOn = targets.any { mutedTids.contains(it) }
                    targets.forEach { tid ->
                        if ((mutedTids.contains(tid)) == anyOn) container.subGroups.toggleMuted(tid)
                    }
                    onToast(
                        if (anyOn) "已恢复新回应提示"
                        else "已静音；分类条上的「静音」里可以集中恢复",
                    )
                }
            },
            onUnsubscribe = {
                vm.unsubscribe(assignTargets.map { it.id })
                assignOpen = false
            },
            // 「屏蔽此饼干」只在单条、且这一串带饼干时提供。
            // 先把 userHash 取成非空局部变量：智能转换在这里不可用（可空属性）。
            onBlockCookie = assignTargets.singleOrNull()
                ?.let { thread -> thread.userHash?.takeIf { it.isNotBlank() }?.let { it to thread } }
                ?.let { (hash, thread) ->
                    {
                        scope.launch {
                            container.blocks.blockCookie(hash, thread.displayName)
                            vm.dropByCookie(hash)
                            onToast("已屏蔽这块饼干，其发布的内容不再显示")
                        }
                        assignOpen = false
                    }
                },
        )
    }

    if (groupsOpen) {
        GroupManageDialog(
            container = container,
            groups = subGroups,
            counts = groupCounts,
            initialDefaultIndex = defaultGroupIndex,
            onDismiss = { groupsOpen = false },
            onToast = onToast,
        )
    }
}

/**
 * 分段按钮：名字后面跟上该段的条目数。
 *
 * 必须写成 [SingleChoiceSegmentedButtonRowScope] 的扩展——`SegmentedButton`
 * 本身就是这个作用域上的扩展函数，抽成普通 composable 会找不到它。
 */

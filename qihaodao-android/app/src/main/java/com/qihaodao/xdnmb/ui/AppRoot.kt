package com.qihaodao.xdnmb.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.BlockedBoard
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.headlineTitle
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import com.qihaodao.xdnmb.data.store.BlockStore
import com.qihaodao.xdnmb.data.store.ContentWidth
import com.qihaodao.xdnmb.data.store.SettingsStore
import com.qihaodao.xdnmb.data.store.clampPaneSplit
import com.qihaodao.xdnmb.ui.screens.AgreementsScreen
import com.qihaodao.xdnmb.ui.screens.BlockedScreen
import com.qihaodao.xdnmb.ui.screens.BoardPickerSheet
import com.qihaodao.xdnmb.ui.screens.CookiesScreen
import com.qihaodao.xdnmb.ui.screens.EditorMode
import com.qihaodao.xdnmb.ui.screens.EditorScreen
import com.qihaodao.xdnmb.ui.screens.LibraryScreen
import com.qihaodao.xdnmb.ui.screens.LookupThreadScreen
import com.qihaodao.xdnmb.ui.screens.BackupScreen
import com.qihaodao.xdnmb.ui.screens.ProfileScreen
import com.qihaodao.xdnmb.ui.screens.SettingsScreen
import com.qihaodao.xdnmb.ui.screens.ThreadDetailScreen
import com.qihaodao.xdnmb.ui.screens.ThreadListScreen
import com.qihaodao.xdnmb.ui.screens.UsageScreen
import com.qihaodao.xdnmb.data.net.NoticeDto
import com.qihaodao.xdnmb.data.net.NmbException
import com.qihaodao.xdnmb.ui.components.BoardRuleSheet
import com.qihaodao.xdnmb.ui.components.BoardSourcesSheet
import com.qihaodao.xdnmb.ui.common.BackHeader
import com.qihaodao.xdnmb.ui.components.ImageLoadMode
import com.qihaodao.xdnmb.ui.components.ImageViewerHost
import com.qihaodao.xdnmb.ui.components.ImageViewerState
import com.qihaodao.xdnmb.ui.components.LocalOpenImage
import com.qihaodao.xdnmb.ui.components.LocalOpenImageAt
import com.qihaodao.xdnmb.ui.components.RichText
import com.qihaodao.xdnmb.ui.common.openInBrowser
import com.qihaodao.xdnmb.ui.common.PostNoTarget
import com.qihaodao.xdnmb.ui.common.resolvePostNo
import com.qihaodao.xdnmb.ui.common.UpdateWatch
import com.qihaodao.xdnmb.ui.content.LinkAction
import com.qihaodao.xdnmb.ui.content.parsePostContent
import com.qihaodao.xdnmb.ui.components.FirstRunGuide
import com.qihaodao.xdnmb.ui.components.TermsGate
import com.qihaodao.xdnmb.ui.theme.LocalAppColors
import com.qihaodao.xdnmb.ui.vm.CatalogViewModel
import com.qihaodao.xdnmb.ui.vm.CookieViewModel
import com.qihaodao.xdnmb.ui.vm.EditorViewModel
import com.qihaodao.xdnmb.ui.vm.FeedViewModel
import com.qihaodao.xdnmb.ui.vm.ListSource
import com.qihaodao.xdnmb.ui.vm.ThreadDetailViewModel
import com.qihaodao.xdnmb.ui.vm.ThreadListViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 宽度分档，参照 Material 3 窗口尺寸等级：
 * - 紧凑（<600dp）：底部导航 + 单栏
 * - 中等（600-839dp）：侧边导航栏 + 单栏
 * - 扩展（≥840dp）：侧边导航栏 + 左右双栏
 *
 * 之所以不在 600dp 就上双栏：1080×1920 @280dpi 这类设备宽度约 617dp，
 * 硬拆两栏两边都会挤得难受。
 */
private val RAIL_BREAKPOINT = 600.dp
private val TWO_PANE_BREAKPOINT = 840.dp

/**
 * 宽屏阅读栏：内容最宽 [maxWidth]，超出时两侧留白、整体居中。0dp 表示不限宽。
 *
 * 宽度来自设置项（`ContentWidth`，1.3.4g）：平板横屏此前铺满整屏，1920px 宽时一行排到
 * 六十余字，视线要反复横移。用户 2026-10-28 定下「手机与平板都要读得舒服」的基底原则后，
 * 先把默认值定在 840dp；「多宽算舒服」因人而异，所以再交给设置项的三档。
 */
@Composable
private fun ContentColumn(maxWidth: Dp, content: @Composable () -> Unit) {
    if (maxWidth <= 0.dp) {
        content()
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxSize()) {
            content()
        }
    }
}

/**
 * 双栏之间那条可拖动的分隔条（1.3.4h）。
 *
 * 命中区 12dp，比 1dp 的分割线宽得多——手指要能抓住。拖动时只认横向位移，
 * 竖向手势不消费，所以两边的列表照常滚动、下拉刷新照常触发。
 */
@Composable
private fun PaneDragHandle(onDrag: (Float) -> Unit, onDragEnd: () -> Unit) {
    Box(
        Modifier
            .width(12.dp)
            .fillMaxHeight()
            .semantics { contentDescription = "拖动调整两栏宽度" }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                ) { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun AppRoot(container: AppContainer) {
    val nav = remember { AppNavState() }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    /**
     * 列表缩略图点开的大图（1.3.5，用户第 5 条：时间线/板块首页直接点图片能看大图）。
     *
     * 状态挂在外壳这一层，任何列表页（首页 / 订阅 / 时间线）都能开；
     * 动作通过 [LocalOpenImage] 往下传，ThreadCard 不必逐层加参数。
     */
    val imageViewer = remember { ImageViewerState() }
    val openImage: (String) -> Unit = remember(imageViewer) { { imageViewer.openOne(it) } }
    /** 串内看图：整串图片一起打开，可以左右翻（1.3.6c） */
    val openImageAt: (List<String>, Int) -> Unit = remember(imageViewer) {
        { urls, index -> imageViewer.open(urls, index) }
    }

    val catalog: CatalogViewModel = viewModel { CatalogViewModel(container) }
    val threadListVm: ThreadListViewModel = viewModel { ThreadListViewModel(container) }
    val feedVm: FeedViewModel = viewModel { FeedViewModel(container) }
    val detailVm: ThreadDetailViewModel = viewModel { ThreadDetailViewModel(container) }
    val cookieVm: CookieViewModel = viewModel { CookieViewModel(container) }

    var showBoardPicker by remember { mutableStateOf(false) }
    /** 「我的 → 订阅分类」：切到订阅页后让它自动弹出分类管理（1.3.8c）。 */
    var pendingGroupManage by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    /**
     * 时间线的「来源版块」。
     *
     * 屏蔽名单按时间线分桶保存（见 [BlockStore]）：时间线是多个版块的合成流，
     * 用户可以自己决定哪些版块的内容不出现在**这条**时间线上。
     * 候选清单只能从已加载到的串里归纳——站点没有「某条时间线包含哪些版块」的接口。
     */
    val boardScopes by container.blocks.blockedBoardsFlow
        .collectAsStateWithLifecycle(emptyMap<String, List<BlockedBoard>>())
    val sourceBoardIds by container.blocks.sourceBoardsFlow
        .collectAsStateWithLifecycle(emptyMap<String, List<Long>>())
    var sourcesTarget by remember { mutableStateOf<ListSource.Timeline?>(null) }

    /**
     * 列表的滚动状态在这里持有，而不是放在列表页内部。
     *
     * 进串详情时列表所在的 TabContent 会离开组合，若状态跟着它走，
     * 回来就从头开始了（用户说的「回主页自动跳顶」）。放在路由之上就不会丢。
     */
    val homeListState = rememberLazyListState()
    val feedListState = rememberLazyListState()
    /** 「订阅」页三段的滚动状态各自一份，否则换一段会串位置（与第 3 条同一个坑）。 */
    val historyListState = rememberLazyListState()
    val postsListState = rememberLazyListState()

    /**
     * 「订阅」页的数据也放在路由之上（1.3.19 #8）。
     *
     * 原先 `visited` / `myPosts` / 分类归属 / 静音名单 / 阅读基线都在 `LibraryScreen` 里
     * `collectAsStateWithLifecycle`；单栏进串时整页离开组合，回来先拿到的又是空初值 ——
     * 恢复出来的分类因拿不到分类归属，首帧会先渲染成空列表 / 空态，然后才补齐。
     * 现在在 AppRoot 持续收集进 [LibraryDataState]，列表页只读它；AppRoot 自己不读，
     * 所以这些本地数据的更新只会重组列表页，不会带动整棵树重组。
     */
    val libraryData = remember { LibraryDataState() }
    LaunchedEffect(libraryData) {
        launch { container.history.visitedFlow.collect { libraryData.visited = it } }
        launch { container.history.myPostsFlow.collect { libraryData.myPosts = it } }
        launch { container.history.feedSeenFlow.collect { libraryData.feedSeen = it } }
        launch { container.history.feedBaselineFlow.collect { libraryData.feedBaseline = it } }
        // 分类流用 onGroupsReceived：首次真正收到（**包括空表**）即置位 groupsLoaded（1.3.19 审查）。
        launch { container.subGroups.groupsFlow.collect { libraryData.onGroupsReceived(it) } }
        launch { container.subGroups.tiesFlow.collect { libraryData.subTies = it } }
        launch { container.subGroups.mutedFlow.collect { libraryData.mutedTids = it } }
        launch { container.subGroups.defaultIndexFlow.collect { libraryData.defaultGroupIndex = it } }
    }

    // 站点公告：版本号比本机记录的新就弹一次，看过之后不再提示
    var notice by remember { mutableStateOf<NoticeDto?>(null) }
    LaunchedEffect(Unit) {
        val fetched = container.api.getNotice() ?: return@LaunchedEffect
        if (fetched.enable && fetched.content.isNotBlank() &&
            fetched.date > container.settings.seenNoticeDate()
        ) {
            notice = fetched
        }
    }

    /**
     * 更新提示（1.3.2）：冷启动时静默看一次标记串的回应数。
     *
     * 刻意延迟 1.5 秒，让首屏自己的请求先走完——这个探针对用户毫无用处，
     * 不该去和版块列表抢那一下。
     *
     * 全程静默：失败不提示、不重试（下次启动再看）；不写浏览历史、不记阅读位置，
     * 也不进「我的发言」。用户只会看到「可能有更新」这一句，看不到它是怎么判断的。
     */
    var updatePrompt by remember { mutableStateOf(false) }
    /**
     * 提示里要展示的公告正文（1.3.5b）。
     *
     * 只有**回应数真的变大**时才去取这一页，平时仍然只有 1 次探针。
     * 内容已经过白名单过滤与纯文本化：不含串号、不含来源、不可点击（用户明确要求）。
     */
    var updateNews by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        delay(1_500)
        // 用可空版本：0 条回应是有效值（要记成基线），「没取到」才算失败
        val count = runCatching {
            container.api.getThreadReplyCountOrNull(UpdateWatch.MARKER_TID)
        }.getOrNull() ?: return@LaunchedEffect
        if (count < 0) return@LaunchedEffect
        // 读不到基线（null）= 首次启动：只建基线、不提示。注意 0 是正常值，不是「没有基线」。
        val last = runCatching { container.settings.updateMarkerCount() }.getOrNull()
        runCatching { container.settings.setUpdateMarkerCount(count.toLong()) }
        if (UpdateWatch.shouldPrompt(last, count)) {
            // 多取一页（标记串的最后一页），从中挑白名单饼干的最新几条。
            // 失败一律当作「没有可预览的内容」，提示照弹，只是不带正文。
            updateNews = runCatching {
                val page = UpdateWatch.pageOf(count)
                val thread = container.api.getThread(UpdateWatch.MARKER_TID, page)
                // 1.3.7d：用户要求只提示最新一条回复，多列反而喧宾夺主
                UpdateWatch.pickAnnouncements(thread.replies, max = 1).map { post ->
                    htmlToPlainText(post.content.orEmpty())
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .take(220)
                }.filter { it.isNotBlank() }
            }.getOrDefault(emptyList())
            updatePrompt = true
        }
    }

    // 默认先当作已看过，等偏好读出来再决定要不要弹，避免启动瞬间闪一下
    val guideSeen by container.settings.guideSeenFlow.collectAsStateWithLifecycle(true)

    /**
     * 条款是否已同意（1.3.5b）。
     *
     * 存的是版本号：`0` 表示从未同意，旧版本用户升级上来同样是 0 —— 他们也要看一次。
     * 未同意时整层 [TermsGate] 盖在最上面，首启引导、公告、更新提示全都等它先过。
     *
     * 初始值刻意用 [SettingsStore.TERMS_VERSION]（当作已同意），与上面 `guideSeen` 同一个理由：
     * 偏好是异步读出来的，若先用 0 铺底，**每次冷启动都会闪一下全屏条款**再消失。
     * 真正没同意的用户，DataStore 一读出来（毫秒级）这一层就上来了。
     */
    val termsVersion by container.settings.termsVersionFlow
        .collectAsStateWithLifecycle(SettingsStore.TERMS_VERSION)
    val termsAccepted = termsVersion >= SettingsStore.TERMS_VERSION

    /** 宽屏内容栏宽度（1.3.4g）：标准 / 宽松 / 全宽，只影响 >=840dp 的场景。 */
    val contentWidth by container.settings.contentWidthFlow
        .collectAsStateWithLifecycle(ContentWidth.STANDARD)
    val contentMaxWidth = contentWidth.maxDp.dp

    /** 位置恢复完之前不许回写，否则恢复途中会把刚读出来的位置改成 0。 */
    var positionsReady by remember { mutableStateOf(false) }

    /**
     * 冷启动回到上次停留的位置（1.2.2b）。
     *
     * 只做**冷启动**这一种恢复：进程内切 tab、进串再回来，本来就不会丢位置
     * （滚动状态提级在路由之上）。这一条解决的是「大退之后重新打开，回到第一个版块第一屏」。
     *
     * 顺序很重要：先切 tab 再选段（`switchTab(Feed)` 会把段重置成第一段），
     * 最后才滚列表——列表要等真的拿到数据才滚得动，所以用 totalItemsCount 等一小段。
     */
    LaunchedEffect(Unit) {
        try {
            val tabName = runCatching { container.settings.lastTab() }.getOrDefault("")
            val libName = runCatching { container.settings.lastLibraryTab() }.getOrDefault("")
            if (tabName.isNotBlank()) {
                runCatching { AppTab.valueOf(tabName) }.getOrNull()
                    ?.takeIf { it != nav.tab }
                    ?.let {
                        nav.switchTab(it)
                    }
            }
            if (libName.isNotBlank()) {
                runCatching { LibraryTab.valueOf(libName) }.getOrNull()
                    ?.let { nav.selectLibraryTab(it) }
            }
            val saved = runCatching { container.settings.scrollPositions() }.getOrDefault(emptyMap())
            listOf(
                "home" to homeListState,
                "feed" to feedListState,
                "history" to historyListState,
                "posts" to postsListState,
            ).forEach { (key, state) ->
                val raw = saved[key] ?: return@forEach
                val index = raw.substringBefore(':').toIntOrNull() ?: return@forEach
                val offset = raw.substringAfter(':', "0").toIntOrNull() ?: 0
                if (index <= 0) return@forEach
                // 等列表真的有这么多条再滚，否则会被夹到末尾
                val ready = withTimeoutOrNull(6_000) {
                    snapshotFlow { state.layoutInfo.totalItemsCount }.first { it > index }
                }
                if (ready != null) runCatching { state.scrollToItem(index, offset) }
            }
        } finally {
            positionsReady = true
        }
    }

    /** 滚动停下时把位置落盘（一个手势只写一次）。 */
    LaunchedEffect(Unit) {
        suspend fun watch(key: String, state: LazyListState) {
            snapshotFlow {
                Triple(
                    state.firstVisibleItemIndex,
                    state.firstVisibleItemScrollOffset,
                    state.isScrollInProgress,
                )
            }.collect { (index, offset, scrolling) ->
                // 空列表写 0:0 会把别的页面记下的位置抹掉
                if (!scrolling && positionsReady && state.layoutInfo.totalItemsCount > 0) {
                    runCatching { container.settings.saveScrollPosition(key, "$index:$offset") }
                }
            }
        }
        launch { watch("home", homeListState) }
        launch { watch("feed", feedListState) }
        launch { watch("history", historyListState) }
        launch { watch("posts", postsListState) }
    }

    LaunchedEffect(nav.tab, nav.libraryTab) {
        runCatching { container.settings.setLastTab(nav.tab.name, nav.libraryTab.name) }
    }

    // 图片加载策略下发给所有配图，避免逐层传参
    val imageMode by container.settings.imageModeFlow.collectAsStateWithLifecycle(1)
    val imageLoadMode = when (imageMode) {
        0 -> ImageLoadMode.NONE
        2 -> ImageLoadMode.FULL
        else -> ImageLoadMode.THUMB
    }

    LaunchedEffect(guideSeen) {
        if (!guideSeen) showGuide = true
    }

    val favorites by container.settings.favoriteBoardsFlow
        .collectAsStateWithLifecycle(emptyList())

    val toast: (String) -> Unit = { message ->
        scope.launch { snackbar.showSnackbar(message) }
    }

    /**
     * 回到当前列表的顶部并刷新。
     *
     * 「订阅」页有三段，各自一份滚动状态，所以按当前段取；
     * 「我的」页没有长列表，直接不给动作。
     */
    val scrollTabToTopAndRefresh: (AppTab) -> Unit = { tab ->
        val listState = when (tab) {
            AppTab.Home -> homeListState
            AppTab.Feed -> when (nav.libraryTab) {
                LibraryTab.Feed -> feedListState
                LibraryTab.History -> historyListState
                LibraryTab.Posts -> postsListState
            }
            AppTab.Me -> null
        }
        listState?.let { state -> scope.launch { state.animateScrollToItem(0) } }
        when (tab) {
            AppTab.Home -> threadListVm.refresh()
            AppTab.Feed -> feedVm.refresh()
            AppTab.Me -> Unit
        }
    }

    /**
     * 双击**当前所在**的底部 tab / 侧栏项 → 回到顶部并刷新（1.2.2a）。
     *
     * 这里刻意不用双击手势识别器：底部 tab 本身就是点击目标，
     * 再叠一层 `pointerInput` 只会跟 NavigationBarItem 抢事件。
     * 记两次点击的间隔最省事，也完全不会误伤单击——
     * 而且只在「点的就是当前 tab」时才计入，避免「快速切到某 tab 又点一下」被误判成双击。
     */
    var lastTabTap by remember { mutableStateOf<Pair<AppTab, Long>?>(null) }
    val onTabClick: (AppTab) -> Unit = { tab ->
        if (nav.tab == tab) {
            val now = System.currentTimeMillis()
            val prev = lastTabTap
            if (prev != null && prev.first == tab && now - prev.second <= 400L) {
                lastTabTap = null
                scrollTabToTopAndRefresh(tab)
            } else {
                lastTabTap = tab to now
            }
        } else {
            lastTabTap = null
            // 离开订阅去别的区域：AppNavState.switchTab 会把订阅页视图重置为「全部」并清筛选（1.3.19 #8）
            nav.switchTab(tab)
        }
    }

    /**
     * 时间线专属的两个入口：条目上的来源版块标签、顶栏的「管理来源版块」。
     * 版块页只有单一来源，两者都给 null（标了是废话，也没有可管理的东西）。
     */
    val currentTimeline = nav.source as? ListSource.Timeline
    val timelineBoardLabel: ((ThreadDto) -> String?)? = currentTimeline?.let {
        { thread -> catalog.findBoardName(thread.fid ?: -1L) }
    }
    /** 订阅段按来源版块筛选时要把 fid 显示成名字。 */
    val boardNameOf: (Long) -> String? = { fid -> catalog.findBoardName(fid) }
    val onManageSources: (() -> Unit)? = currentTimeline?.let { tl ->
        { sourcesTarget = tl }
    }

    /** 屏蔽管理页要把「按时间线分开的名单」按名字显示，只能从目录里查。 */
    val timelineNameOf: (Long) -> String? = { id ->
        catalog.timelines.firstOrNull { it.id == id }?.title
    }

    // 启动：恢复上次的版块
    LaunchedEffect(Unit) {
        val (lastId, lastName) = container.settings.lastBoardFlow.first()
        nav.selectForum(lastId, lastName)
    }

    // 目录、图床探测、订阅镜像三件事互相独立，绝不能串行——否则一件慢就拖住全部
    LaunchedEffect(Unit) { catalog.ensureLoaded() }

    LaunchedEffect(Unit) {
        container.cdnBase = container.api.getPreferredCdn()
        container.settings.setCdn(container.cdnBase.orEmpty())
    }

    LaunchedEffect(Unit) {
        runCatching { feedVm.refresh() }
    }

    LaunchedEffect(nav.source.key) {
        threadListVm.load(nav.source)
        // 换版块 / 换时间线才回顶；同一个列表来回进出串详情则保持原位置
        homeListState.scrollToItem(0)
    }

    // 返回层级（1.3.19 #9，规则见 AppNavState.backAction / decideBackAction 纯函数）：
    // 先逐层弹二级栈；栈空后「订阅/历史/发言 → 订阅分段 → 板块」「我的根 → 板块」；
    // 板块根交回系统（BackHandler 不启用）。所有可回退层级都启用，单栏 / 侧栏单栏 / 双栏一致。
    //
    // 这里在 BoxWithConstraints 之前声明：串内引用小窗、看图、编辑器退出确认、条款页等
    // 稍后组合的 BackHandler 会先收到返回；对话框 / 底部弹层是独立窗口，也仍先于这里处理。
    BackHandler(enabled = nav.canGoBack()) { nav.handleBack() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 「点开大图」的动作在整棵树里可用：列表缩略图、订阅行、时间线都从这里取
        CompositionLocalProvider(
            LocalOpenImage provides openImage,
            LocalOpenImageAt provides openImageAt,
        ) {
        val useRail = maxWidth >= RAIL_BREAKPOINT
        val twoPane = maxWidth >= TWO_PANE_BREAKPOINT
        // 「紧凑」在这里的含义是「详情不能与列表并排」，决定要不要显示返回箭头
        val compact = !twoPane

        val openThread: (Long, String, Long, String) -> Unit = { tid, title, forumId, forumName ->
            nav.openThread(tid, title, forumId, forumName)
        }

        if (!useRail) {
            /**
             * 竖屏进了二级界面就把底栏收起来，屏幕全留给内容。
             *
             * 代价是少了底栏这个「总能回到主功能区」的出口，所以每个二级页面
             * 都必须自带返回入口：串详情、编辑器自己是有的；饼干 / 设置 / 历史
             * 由下面的 [SecondaryPage] 统一补一个顶栏。系统返回手势始终可用。
             */
            val showBottomBar = nav.current == null
            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (showBottomBar) {
                        NavigationBar {
                            AppTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = nav.tab == tab,
                                    onClick = { onTabClick(tab) },
                                    icon = { Icon(tab.icon(), contentDescription = null) },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    val current = nav.current
                    if (current == null) {
                        TabContent(
                            tab = nav.tab,
                            container = container,
                            nav = nav,
                            threadListVm = threadListVm,
                            feedVm = feedVm,
                            twoPane = false,
                            homeListState = homeListState,
                            feedListState = feedListState,
                            historyListState = historyListState,
                            postsListState = postsListState,
                            libraryData = libraryData,
                            openGroupManage = pendingGroupManage,
                            onGroupManageOpened = { pendingGroupManage = false },
                            onOpenGroupManage = {
                                pendingGroupManage = true
                                nav.openLibrary(LibraryTab.Feed)
                            },
                            onOpenThread = openThread,
                            onToast = toast,
                            onNavigate = { nav.push(it) },
                            onPickBoard = { showBoardPicker = true },
                            boardNameOf = boardNameOf,
                            timelineBoardLabel = timelineBoardLabel,
                            onManageSources = onManageSources,
                        )
                    } else {
                        RouteHost(
                            route = current,
                            container = container,
                            nav = nav,
                            detailVm = detailVm,
                            cookieVm = cookieVm,
                            threadListVm = threadListVm,
                            compact = compact,
                            onOpenThread = openThread,
                            onToast = toast,
                            timelineNameOf = timelineNameOf,
                            boardNameOf = boardNameOf,
                            onDataImported = { runCatching { feedVm.refresh() } },
                        )
                    }
                }
            }
        } else {
            Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    NavigationRail(Modifier.fillMaxHeight()) {
                        AppTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = nav.tab == tab,
                                onClick = { onTabClick(tab) },
                                icon = { Icon(tab.icon(), contentDescription = null) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    val current = nav.current
                    if (current == null) {
                        Box(Modifier.weight(1f)) {
                            // 宽屏下把主功能区收进阅读栏，见 CONTENT_MAX_WIDTH 的说明
                            ContentColumn(contentMaxWidth) {
                                TabContent(
                                    tab = nav.tab,
                                    container = container,
                                    nav = nav,
                                    threadListVm = threadListVm,
                                    feedVm = feedVm,
                                    twoPane = twoPane,
                                    homeListState = homeListState,
                                    feedListState = feedListState,
                                    historyListState = historyListState,
                                    postsListState = postsListState,
                                    libraryData = libraryData,
                            openGroupManage = pendingGroupManage,
                            onGroupManageOpened = { pendingGroupManage = false },
                            onOpenGroupManage = {
                                pendingGroupManage = true
                                nav.openLibrary(LibraryTab.Feed)
                            },
                                    onOpenThread = openThread,
                                    onToast = toast,
                                    onNavigate = { nav.push(it) },
                                    onPickBoard = { showBoardPicker = true },
                                    boardNameOf = boardNameOf,
                                    timelineBoardLabel = timelineBoardLabel,
                                    onManageSources = onManageSources,
                                )
                            }
                        }
                    } else if (twoPane) {
                        /**
                         * 双栏：左列表、右详情，中间是可拖动的分隔条（1.3.4h）。
                         *
                         * 比例默认 0.42，拖动结果落盘（paneSplitFlow），下次进来还在原处。
                         * 夹在 0.30~0.70：再窄列表只剩标题、再窄详情读不了。
                         * 用 detectHorizontalDragGestures 只接管横向拖动，竖向滚动仍归两边的
                         * 列表，不会与翻页、下拉刷新抢手势。
                         */
                        var paneSplit by remember { mutableFloatStateOf(0.42f) }
                        LaunchedEffect(container) {
                            container.settings.paneSplitFlow.collect { paneSplit = it }
                        }
                        var panesWidthPx by remember { mutableIntStateOf(0) }
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .onSizeChanged { panesWidthPx = it.width },
                        ) {
                            Row(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(paneSplit).fillMaxHeight()) {
                                    TabContent(
                                        tab = nav.tab,
                                        container = container,
                                        nav = nav,
                                        threadListVm = threadListVm,
                                        feedVm = feedVm,
                                        twoPane = twoPane,
                                        homeListState = homeListState,
                                        feedListState = feedListState,
                                        historyListState = historyListState,
                                        postsListState = postsListState,
                                        libraryData = libraryData,
                            openGroupManage = pendingGroupManage,
                            onGroupManageOpened = { pendingGroupManage = false },
                            onOpenGroupManage = {
                                pendingGroupManage = true
                                nav.openLibrary(LibraryTab.Feed)
                            },
                                        onOpenThread = openThread,
                                        onToast = toast,
                                        onNavigate = { nav.push(it) },
                                        onPickBoard = { showBoardPicker = true },
                                        boardNameOf = boardNameOf,
                                        timelineBoardLabel = timelineBoardLabel,
                                        onManageSources = onManageSources,
                                    )
                                }
                                PaneDragHandle(
                                    onDrag = { deltaPx ->
                                        if (panesWidthPx > 0) {
                                            paneSplit = clampPaneSplit(
                                                paneSplit + deltaPx / panesWidthPx,
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        scope.launch { container.settings.setPaneSplit(paneSplit) }
                                    },
                                )
                                Surface(
                                    Modifier.weight(1f - paneSplit).fillMaxHeight(),
                                    color = MaterialTheme.colorScheme.background,
                                ) {
                                    RouteHost(
                                        route = current,
                                        container = container,
                                        nav = nav,
                                        detailVm = detailVm,
                                        cookieVm = cookieVm,
                                        threadListVm = threadListVm,
                                        compact = compact,
                                        onOpenThread = openThread,
                                        onToast = toast,
                                        timelineNameOf = timelineNameOf,
                                        boardNameOf = boardNameOf,
                                        onDataImported = { runCatching { feedVm.refresh() } },
                                    )
                                }
                            }
                        }
                    } else {
                        /**
                         * 中等宽度（600–839dp）：侧边栏 + **单栏**。
                         *
                         * 这一段以前是无条件拆双栏的，等于把「宽屏手机竖屏」和小平板
                         * 竖屏也拖进了双栏：正文只剩 500dp 出头，标题折行、图片缩水，
                         * 比单栏更难读。现在按上面注释写明的档位来，840dp 才拆。
                         */
                        Box(Modifier.weight(1f)) {
                            // 设置、备份、使用说明这类二级页同样收进阅读栏（1.3.4f）
                            ContentColumn(contentMaxWidth) {
                                RouteHost(
                                    route = current,
                                    container = container,
                                    nav = nav,
                                    detailVm = detailVm,
                                    cookieVm = cookieVm,
                                    threadListVm = threadListVm,
                                    compact = compact,
                                    onOpenThread = openThread,
                                    onToast = toast,
                                    timelineNameOf = timelineNameOf,
                                    boardNameOf = boardNameOf,
                                    onDataImported = { runCatching { feedVm.refresh() } },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showGuide && termsAccepted) {
            FirstRunGuide(
                onDismiss = {
                    showGuide = false
                    scope.launch { container.settings.markGuideSeen() }
                },
                onOpenUsage = { nav.push(Route.Usage) },
            )
        }

        // 条款没同意之前，一切提示都让位：同意是使用的前提，先弹公告再要同意讲不通。
        if (!termsAccepted) {
            TermsGate(
                onAccept = { scope.launch { container.settings.markTermsAccepted() } },
            )
        }

        // 首次引导是底部弹窗，公告是对话框，两者同弹会互相压住（首次使用就看不到引导）。
        // 让公告给引导让位：引导关闭后重组，公告自然补上。
        if (!showGuide && termsAccepted) notice?.let { n ->            AlertDialog(
                onDismissRequest = {
                    scope.launch { container.settings.markNoticeSeen(n.date) }
                    notice = null
                },
                title = { Text("站点公告") },
                text = {
                    Column(
                        Modifier
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        val appColors = LocalAppColors.current
                        RichText(
                            parsed = remember(n.content, appColors.link, appColors.quote) {
                                parsePostContent(
                                    n.content,
                                    linkColor = appColors.link,
                                    quoteColor = appColors.quote,
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            onAction = { action ->
                                when (action) {
                                    is LinkAction.Ref -> Unit
                                    is LinkAction.OpenThread ->
                                        nav.openThread(action.tid, "", 0L, "")
                                    // 公告里的裸号码：与别处同一套判定（1.2.2a）。
                                    // 公告里没有引用小窗可开，号码是回应时只能如实说明。
                                    is LinkAction.OpenPostNo -> scope.launch {
                                        try {
                                            when (val target = container.api.resolvePostNo(action.no)) {
                                                is PostNoTarget.Thread -> nav.openThread(
                                                    target.post.id,
                                                    target.post.title.orEmpty(),
                                                    target.post.fid ?: 0L,
                                                    "",
                                                )
                                                is PostNoTarget.Reply -> toast(
                                                    "No.${action.no} 是一条回应，不是串；" +
                                                        "可改用「按串号打开」查看它的内容。",
                                                )
                                                PostNoTarget.NotFound ->
                                                    toast("未找到 No.${action.no}，可能已被删除")
                                            }
                                        } catch (t: Throwable) {
                                            toast(
                                                (t as? NmbException)?.userMessage
                                                    ?: "打开失败，请稍后重试",
                                            )
                                        }
                                    }
                                    is LinkAction.OpenUrl -> openInBrowser(context, action.url)
                                }
                            },
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch { container.settings.markNoticeSeen(n.date) }
                        notice = null
                    }) { Text("知道了") }
                },
            )
        }

        // 更新提示（1.3.2）。与公告、引导串行显示：同一时刻只弹一个，
        // 否则三个对话框会互相压住，用户关掉最上面那个就再也看不到下面两个。
        if (!showGuide && notice == null && termsAccepted && updatePrompt) {
            AlertDialog(
                onDismissRequest = { updatePrompt = false },
                // 用户指定：标题固定为「七号岛提示：」，内容只写新回复的正文
                title = { Text("七号岛提示：") },
                text = {
                    Column {
                        if (updateNews.isEmpty()) {
                            // 拿不到可预览的正文时退回原来的说法：
                            // 只说结论，不说怎么判断的（用户要求不暴露检测方式）
                            Text(
                                "可能已经发布了新版本，可以前往查看更新说明。",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            // 只显示内容：不带串号、不带来源、也不可点击跳转
                            updateNews.forEachIndexed { index, body ->
                                if (index > 0) Spacer(Modifier.height(8.dp))
                                Text(
                                    body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        updatePrompt = false
                        nav.openThread(UpdateWatch.UPDATE_TID, "", 0L, "")
                    }) { Text("前往查看") }
                },
                dismissButton = {
                    TextButton(onClick = { updatePrompt = false }) { Text("稍后") }
                },
            )
        }

        if (showBoardPicker) {
            BoardPickerSheet(
                groups = catalog.groups,
                timelines = catalog.timelines,
                favorites = favorites,
                loading = catalog.loading,
                error = catalog.error,
                onRetry = { catalog.load() },
                currentForumId = nav.boardId,
                currentTimelineId = nav.timelineId,
                onPickForum = { board ->
                    showBoardPicker = false
                    val id = board.id.toLongOrNull()
                    if (id != null) {
                        nav.selectForum(id, board.displayName)
                        scope.launch { container.settings.setLastBoard(id, board.displayName) }
                    }
                },
                onPickTimeline = { tl ->
                    showBoardPicker = false
                    nav.selectTimeline(tl.id, tl.title)
                },
                onToggleFavorite = { fav ->
                    scope.launch { container.settings.toggleFavoriteBoard(fav) }
                },
                onDismiss = { showBoardPicker = false },
            )
        }

        sourcesTarget?.let { timeline ->
            val effective = BlockStore.effectiveBoards(boardScopes, timeline.id)
            // 勾选过程中不重载列表——每勾一下就重拉一页太浪费。
            // 改动过才在关掉弹窗时刷新一次，而且只刷**当前就是这条时间线**的那个列表。
            var changed by remember(timeline.id) { mutableStateOf(false) }
            BoardSourcesSheet(
                timelineName = timeline.name,
                candidates = buildBoardCandidates(
                    observed = sourceBoardIds[timeline.id.toString()].orEmpty(),
                    blocked = effective,
                    nameOf = { fid -> catalog.findBoardName(fid) },
                ),
                blockedIds = effective.map { it.id }.toSet(),
                inheritsDefault = !BlockStore.hasOwnScope(boardScopes, timeline.id),
                onToggle = { board, block ->
                    changed = true
                    scope.launch {
                        if (block) {
                            container.blocks.blockBoard(timeline.id, board.id, board.name)
                        } else {
                            container.blocks.unblockBoard(timeline.id, board.id)
                        }
                    }
                },
                onClearAll = {
                    changed = true
                    scope.launch { container.blocks.clearBoards(timeline.id) }
                },
                onDismiss = {
                    sourcesTarget = null
                    if (changed && currentTimeline?.id == timeline.id) threadListVm.refresh()
                },
            )
        }

        // 列表缩略图点开的大图：一套宿主，首页 / 订阅 / 时间线共用
        ImageViewerHost(state = imageViewer, onToast = toast)
        }
    }
}

/**
 * 「这条时间线有哪些来源版块」的候选清单。
 *
 * 站点**没有**对应接口，所以只能拼两处：
 * ① 这条时间线里已加载到的串中归纳出来的版块（`BlockStore.rememberSourceBoards`）；
 * ② 已经屏蔽掉的版块——哪怕当前一屏里没出现，也必须列出来，否则屏蔽了就取消不掉。
 */
private fun buildBoardCandidates(
    observed: List<Long>,
    blocked: List<BlockedBoard>,
    nameOf: (Long) -> String?,
): List<BlockedBoard> {
    if (observed.isEmpty() && blocked.isEmpty()) return emptyList()
    val blockedById = blocked.associateBy { it.id }
    val ids = LinkedHashSet<Long>()
    ids.addAll(observed)
    ids.addAll(blocked.map { it.id })
    return ids
        .map { id -> blockedById[id] ?: BlockedBoard(id = id, name = nameOf(id).orEmpty()) }
        .sortedWith(compareBy({ it.name.isBlank() }, { it.name }, { it.id }))
}

@Composable
private fun TabContent(
    tab: AppTab,
    container: AppContainer,
    nav: AppNavState,
    threadListVm: ThreadListViewModel,
    feedVm: FeedViewModel,
    twoPane: Boolean,
    homeListState: LazyListState,
    feedListState: LazyListState,
    historyListState: LazyListState,
    postsListState: LazyListState,
    /** 「订阅」页的数据快照：在 AppRoot 持续收集，进串离开组合也不丢（1.3.19 #8）。 */
    libraryData: LibraryDataState,
    onOpenThread: (Long, String, Long, String) -> Unit,
    onToast: (String) -> Unit,
    onNavigate: (Route) -> Unit,
    onPickBoard: () -> Unit,
    /** 订阅段按来源版块筛选时要把 fid 显示成名字。 */
    boardNameOf: (Long) -> String?,
    /** 时间线专属：条目上的来源版块标签、顶栏的「管理来源版块」入口。 */
    timelineBoardLabel: ((ThreadDto) -> String?)?,
    onManageSources: (() -> Unit)?,
    openGroupManage: Boolean,
    onGroupManageOpened: () -> Unit,
    onOpenGroupManage: () -> Unit,
) {
    var ruleForum by remember { mutableStateOf<String?>(null) }
    /** 列表卡片长按菜单里的写操作（屏蔽此串）要在这里发起。 */
    val scope = rememberCoroutineScope()

    when (tab) {
        AppTab.Home -> ThreadListScreen(
            title = nav.source.displayName,
            state = threadListVm.state,
            cdnBase = container.cdnBase,
            onRefresh = { threadListVm.refresh() },
            onLoadMore = { threadListVm.loadMore() },
            // 版规只属于普通版块；时间线是各版聚合，没有单一版规可看
            onOpenRule = if (nav.source is ListSource.Forum) {
                { ruleForum = nav.source.displayName }
            } else null,
            onOpenThread = { thread ->
                onOpenThread(
                    thread.id,
                    thread.displayTitle,
                    thread.fid ?: nav.boardId,
                    nav.source.displayName,
                )
            },
            onToast = onToast,
            onPickBoard = onPickBoard,
            boardLabelOf = timelineBoardLabel,
            onManageSources = onManageSources,
            // 时间线是各版最新回应的聚合，不能直接往里发串，所以只有普通版块给发串入口
            onCompose = (nav.source as? ListSource.Forum)?.let { forum ->
                { onNavigate(Route.PostThread(forum.fid, forum.name)) }
            },
            emptyTitle = "这个版块暂时没有新串",
            emptyHint = "可切换其他版块，或下拉刷新。",
            // 长按卡片的快捷操作（1.2.2a · 6.6）：在列表里就能屏蔽一串，
            // 不必先点进串再走「更多」菜单。屏蔽只写本机，不向服务端提交。
            onBlockThread = { thread ->
                scope.launch {
                    container.blocks.blockThread(
                        tid = thread.id,
                        title = thread.headlineTitle(),
                        preview = thread.content
                            ?.let { htmlToPlainText(it).replace(Regex("\\s+"), " ").trim().take(70) }
                            .orEmpty(),
                    )
                    threadListVm.dropThread(thread.id)
                    onToast("已屏蔽此串，列表里不会再出现")
                }
            },
            // 屏蔽饼干（1.2.2b）：屏蔽的是人，之后他发的串都不再出现
            onBlockCookie = { thread ->
                val hash = thread.userHash.orEmpty()
                scope.launch {
                    container.blocks.blockCookie(hash, thread.displayName)
                    threadListVm.dropByCookie(hash)
                    onToast("已屏蔽这块饼干，其发布的内容不再显示")
                }
            },
            modifier = Modifier.fillMaxSize(),
            listState = homeListState,
        )

        AppTab.Feed -> LibraryScreen(
            container = container,
            vm = feedVm,
            segment = nav.libraryTab,
            onSegmentChange = { nav.selectLibraryTab(it) },
            postsSubTab = nav.postsSubTab,
            onPostsSubTabChange = { nav.selectPostsSubTab(it) },
            boardNameOf = boardNameOf,
            onOpenThread = onOpenThread,
            onToast = onToast,
            // 视图状态 / 锚点由 LibraryScreen 自己从 nav 读取：这里不读它们的 State，
            // 搜索输入 / 锚点写回只重组列表页（或完全不重组），不会带动 TabContent / 整棵树。
            nav = nav,
            libraryData = libraryData,
            modifier = Modifier.fillMaxSize(),
            feedListState = feedListState,
            historyListState = historyListState,
            postsListState = postsListState,
            openGroupManage = openGroupManage,
            onGroupManageOpened = onGroupManageOpened,
        )

        AppTab.Me -> ProfileScreen(
            container = container,
            onNavigate = onNavigate,
            onOpenLibrary = { nav.openLibrary(it) },
            onToast = onToast,
            onOpenGroupManage = onOpenGroupManage,
            modifier = Modifier.fillMaxSize(),
        )
    }

    ruleForum?.let { name ->
        BoardRuleSheet(
            container = container,
            forumName = name,
            onOpenThread = onOpenThread,
            onDismiss = { ruleForum = null },
        )
    }
}

@Composable
private fun RouteHost(
    route: Route,
    container: AppContainer,
    nav: AppNavState,
    detailVm: ThreadDetailViewModel,
    cookieVm: CookieViewModel,
    threadListVm: ThreadListViewModel,
    compact: Boolean,
    onOpenThread: (Long, String, Long, String) -> Unit,
    onToast: (String) -> Unit,
    /** 屏蔽管理里要把「按时间线的名单」按名字显示出来。 */
    timelineNameOf: (Long) -> String?,
    /** 串详情里「查看本版版规」要知道 fid 对应哪个版块。 */
    boardNameOf: (Long) -> String?,
    /** 导入本地备份之后通知外壳：订阅列表要按可能变更的订阅 ID 重新拉取。 */
    onDataImported: () -> Unit,
) {
    when (route) {
        is Route.Thread -> key(route.tid) {
            // 串内的一次性界面状态（回应面板开关、失败错误、选饼干尝试）按串隔离：
            // 从 A 串切到 B 串时不能把 A 的失败弹窗 / 已确认饼干带过去。
            ThreadDetailScreen(
                container = container,
                vm = detailVm,
                route = route,
                onBack = { nav.pop() },
                onOpenThread = onOpenThread,
                onOpenEditor = { nav.push(it) },
                boardNameOf = boardNameOf,
                onToast = onToast,
                modifier = Modifier.fillMaxSize(),
            )
        }

        is Route.PostThread -> {
            val vm: EditorViewModel = viewModel(key = "editor-new-${route.forumId}") {
                EditorViewModel(container)
            }
            EditorScreen(
                vm = vm,
                mode = EditorMode.NewThread(route.forumId, route.forumName),
                compact = compact,
                onBack = { nav.pop() },
                onPosted = { tid ->
                    nav.pop()
                    threadListVm.refresh()
                    if (tid != null) {
                        nav.openThread(tid, "刚发的串", route.forumId, route.forumName)
                    }
                },
                onToast = onToast,
                modifier = Modifier.fillMaxSize(),
            )
        }

        is Route.Reply -> {
            // 把串号带进 VM：正文与名字直接读写共享草稿，和串内的回应面板是同一份
            val vm: EditorViewModel = viewModel(key = "editor-reply-${route.tid}") {
                EditorViewModel(container, replyDraftTid = route.tid)
            }
            LaunchedEffect(route) {
                route.quote?.let { vm.appendQuote(it.postId, it.author) }
            }
            EditorScreen(
                vm = vm,
                mode = EditorMode.Reply(route.tid, route.threadTitle, route.forumName),
                compact = compact,
                onBack = { nav.pop() },
                onPosted = {
                    nav.pop()
                    detailVm.refreshLatest()
                },
                onToast = onToast,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Route.Cookies -> SecondaryPage("饼干", onBack = { nav.pop() }) {
            CookiesScreen(
                vm = cookieVm,
                onToast = onToast,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Route.Settings -> SecondaryPage("设置", onBack = { nav.pop() }) {
            SettingsScreen(
                container = container,
                onNavigate = { nav.push(it) },
                onOpenLibrary = { nav.openLibrary(it) },
                onToast = onToast,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Route.Usage -> SecondaryPage("使用说明", onBack = { nav.pop() }) {
            UsageScreen(
                onOpenThread = onOpenThread,
                onOpenBackup = { nav.push(Route.Backup) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        Route.Agreements -> SecondaryPage("服务条款与隐私", onBack = { nav.pop() }) {
            AgreementsScreen(modifier = Modifier.fillMaxSize())
        }

        Route.Blocked -> BlockedScreen(
            container = container,
            timelineNameOf = timelineNameOf,
            onBack = { nav.pop() },
            onToast = onToast,
            modifier = Modifier.fillMaxSize(),
        )

        Route.LookupThread -> LookupThreadScreen(
            container = container,
            onOpenThread = onOpenThread,
            onBack = { nav.pop() },
            modifier = Modifier.fillMaxSize(),
        )

        Route.Backup -> SecondaryPage("数据备份与迁移", onBack = { nav.pop() }) {
            BackupScreen(
                container = container,
                onBack = { nav.pop() },
                onToast = onToast,
                onImported = onDataImported,
                modifier = Modifier.fillMaxSize(),
            )
        }

    }
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.Home -> Icons.Rounded.Forum
    AppTab.Feed -> Icons.Rounded.Bookmarks
    AppTab.Me -> Icons.Rounded.Person
}

/**
 * 给还没自带返回入口的二级页面套一个顶栏。
 *
 * 竖屏下底栏已经收起（见 AppRoot 的 bottomBar 判断），没有这个箭头就只剩
 * 系统返回手势一条路——那是隐性的，用户找不到会以为界面卡住。
 */
@Composable
private fun SecondaryPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BackHeader(title = title, onBack = onBack)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        content()
    }
}

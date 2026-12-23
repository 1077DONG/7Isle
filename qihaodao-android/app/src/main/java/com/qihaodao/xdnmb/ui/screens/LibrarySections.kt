package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.SubGroup
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.displayUserHashOrNull
import com.qihaodao.xdnmb.data.model.VisitedThread
import com.qihaodao.xdnmb.data.store.DEFAULT_GROUP_NAME
import com.qihaodao.xdnmb.data.store.DEFAULT_ORDER_KEY
import com.qihaodao.xdnmb.data.store.GroupCreate
import com.qihaodao.xdnmb.data.store.GroupOrderState
import com.qihaodao.xdnmb.data.store.SubGroupStore
import com.qihaodao.xdnmb.data.store.groupNameMatches
import com.qihaodao.xdnmb.data.store.reconcileGroupOrder
import com.qihaodao.xdnmb.data.store.unifiedGroupOrder
import com.qihaodao.xdnmb.ui.FeedListAnchor
import com.qihaodao.xdnmb.ui.FeedScrollTarget
import com.qihaodao.xdnmb.ui.LibraryTab
import com.qihaodao.xdnmb.ui.PostsTab
import com.qihaodao.xdnmb.ui.captureFeedAnchor
import com.qihaodao.xdnmb.ui.common.EmptyBox
import com.qihaodao.xdnmb.ui.common.ErrorBox
import com.qihaodao.xdnmb.ui.common.GuideHints
import com.qihaodao.xdnmb.ui.common.InlineLoading
import com.qihaodao.xdnmb.ui.common.LoadingBox
import com.qihaodao.xdnmb.ui.common.displayTime
import com.qihaodao.xdnmb.ui.common.generateQrImageBitmap
import com.qihaodao.xdnmb.ui.common.onDoubleTap
import com.qihaodao.xdnmb.ui.common.rememberCopyToClipboard
import com.qihaodao.xdnmb.ui.components.CookieChip
import com.qihaodao.xdnmb.ui.components.GuideHintCard
import com.qihaodao.xdnmb.ui.components.ThreadCard
import com.qihaodao.xdnmb.ui.components.rememberGuideHint
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import com.qihaodao.xdnmb.ui.feedRestoreTarget
import com.qihaodao.xdnmb.ui.theme.LocalAppColors
import com.qihaodao.xdnmb.ui.vm.FeedViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 「订阅」页。
 *
 * 这一页合了原先三处内容：订阅列表、浏览历史、我的发言。
 * 三者都是「我追的内容 + 我留下痕迹的内容」，合成一页后每一段都不至于太空。
 *
 * **分段序号与「我的发言」内部的二级分段都由 `AppNavState` 持有**，
 * 不是这里的 `remember`：进串详情时整页会离开组合，用 remember 的话
 * 回来会跳回订阅段（这正是第 3 条「自动跳顶」的同一类毛病）。
 * 同理，三个列表的滚动状态由调用方传入。
 */

@Composable
internal fun SingleChoiceSegmentedButtonRowScope.SegmentLabel(
    name: String,
    count: Int,
    selected: Boolean,
    index: Int,
    total: Int,
    value: LibraryTab,
    onChange: (LibraryTab) -> Unit,
) {
    SegmentedButton(
        selected = selected,
        onClick = { onChange(value) },
        shape = SegmentedButtonDefaults.itemShape(index = index, count = total),
    ) {
        // 名称与计数分开写：计数用小一号字压在名称右侧，既紧凑又能一眼区分。
        // 两段都必须单行——宁可挤一点也不允许把计数折到第二行。
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge,
            )
            if (count > 0) {
                Spacer(Modifier.width(5.dp))
                Text(
                    "$count",
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 订阅段
// ---------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedSegment(
    container: AppContainer,
    vm: FeedViewModel,
    items: List<ThreadDto>,
    /** 只有「没在检索、也没在按版块筛选」时才允许自动翻页。 */
    autoPage: Boolean,
    selecting: Boolean,
    selected: MutableList<Long>,
    seen: Map<Long, Int>,
    /** 列表基线：从没点开过的串靠它当比较基准（1.2.2a）。 */
    baseline: Map<Long, Int>,
    boardNameOf: (Long) -> String?,
    listState: LazyListState,
    onOpenThread: (ThreadDto) -> Unit,
    /** 统一复制入口，透传给列表卡片的长按菜单。 */
    onCopy: (String, String) -> Unit,
    /** 提示语通道：屏蔽饼干这类操作要回一句结果。 */
    onToast: (String) -> Unit,
    /** 长按某条订阅：弹出分类弹窗（1.3.1a，取代原先的复制菜单）。 */
    onLongPressThread: (ThreadDto) -> Unit,
    /** 列表被筛空时显示的第一行与第二行。 */
    emptyHint: Pair<String, String?>,
    /** 静音名单（1.3.9）：这些串不再显示「有新回应」角标。 */
    muted: Set<Long> = emptySet(),
    /** 订阅页提示的「再次遇到」代号：双栏列表常驻时由返回 / 关闭弹层推进。 */
    guideEpoch: Int = 0,
    /**
     * 读取返回位置锚点的 provider（路由之上持有，首条可见串 id + 偏移 + 上下相邻串；1.3.19 #8）。
     * 用 lambda 延迟到恢复效果启动时才读 AppNavState 的 State：锚点写回不会触发任何重组。
     */
    anchorProvider: () -> FeedListAnchor? = { null },
    /** 锚点回写：滚动停下 / 列表变化后由这里记下当前位置。 */
    onAnchorChange: (FeedListAnchor?) -> Unit = {},
) {
    val state = vm.state
    val scope = rememberCoroutineScope()
    // 上下文提示（#10）：真的进到订阅列表时给一条，按未看过的顺序轮换；总开关默认开，
    // 关闭后不再出现；键盘（页内搜索）弹出时不挑也不显示。
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val guideHintState by container.settings.guideHintStateFlow.collectAsStateWithLifecycle(null)
    val feedHint = rememberGuideHint(
        contextKey = "feed:$guideEpoch",
        triggers = if (items.isNotEmpty() && !imeVisible) {
            listOf(GuideHints.TRIGGER_FEED_RETURN, GuideHints.TRIGGER_FEED_CATEGORY_MANAGE)
        } else {
            emptyList()
        },
        state = guideHintState,
        suppressed = imeVisible,
        onSeen = { id -> scope.launch { container.settings.markGuideHintSeen(id) } },
    )
    // 只有「这一次会话里真的跑过并停下」才显示继续提示（1.3.10）：
    // 否则每次进订阅页都会看到一条早就不成立的「已停止」。
    var autoWasActive by remember { mutableStateOf(false) }
    var showResumeBanner by remember { mutableStateOf(false) }
    LaunchedEffect(vm.autoLoading) {
        if (vm.autoLoading) {
            autoWasActive = true
            showResumeBanner = false
        } else if (autoWasActive) {
            autoWasActive = false
            showResumeBanner = vm.autoStoppedEarly
        }
    }

    val hintDismissed by container.settings.feedFullLoadHintDismissedFlow
        .collectAsStateWithLifecycle(false)

    // 快到底部就预取下一页。检索或筛选时**不自动翻页**——
    // 那时列表被裁短了，「快到底」会一直成立，会不停去拉下一页。
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore, state.endReached, autoPage) {
        if (shouldLoadMore && !state.endReached && autoPage) vm.loadMore()
    }

    // 头部提示项数：与下面 LazyColumn 的 item 条件逐项对应。
    // 返回列表时用「头部项数 + 串下标」直接换算 lazy 下标，不依赖 layoutInfo.totalItemsCount：
    // 返回首帧的 layoutInfo 可能还是离开前的旧值（期间被刷新 / 筛选变了就会错位）。
    val hasHintBlock = !hintDismissed || vm.autoLoading || showResumeBanner
    val headerCount = if (!hasHintBlock) 0 else {
        var n = 1 // full-load-hint
        if (showResumeBanner && state.items.isNotEmpty()) n++
        if (vm.autoLoading) n++
        n
    }
    val latestHeaderCount by rememberUpdatedState(headerCount)
    val latestItems by rememberUpdatedState(items)

    /**
     * 返回列表时的位置恢复 + 平时持续记录锚点（1.3.19 #8）。
     *
     * 这个 composable 只在订阅段出现：单栏从串返回时它重新进入组合，效果随之重跑一次；
     * 双栏时左列表一直在组合里，不会重跑（位置本来就没丢，也不会把用户在两栏间滚过的位置拽回去）。
     *
     * 恢复顺序：原锚点串 → 离开时的下一条 → 上一条 → 顶部；列表为空时什么都不滚，正常显示空态。
     * 等布局之后**按此刻的列表重算**最终目标（[feedRestoreTarget] 纯函数）：若此时已变成
     * Top 就滚真正的 index 0，而不是「头部提示之后的第一条串」；Empty / 无 LazyColumn 不滚。
     * 解析全程纯本地，不为找锚点发任何网络请求。
     * 恢复完才开始监听写回：恢复前 layoutInfo 里是旧下标，不能当成用户当前位置记下来。
     * 之后滚动停下才写一次；取消订阅 / 屏蔽 / 刷新让列表变化时 layoutInfo 也会发射，
     * 锚点自然跟着新的首条可见串走，不会拿已被删掉的串去错位。
     */
    LaunchedEffect(listState) {
        val anchorOnEnter = anchorProvider()
        if (anchorOnEnter != null) {
            // 等列表真正挂上并按当次筛选结果完成布局；整份订阅为空 / 没有 LazyColumn 时不会满足。
            val ready = withTimeoutOrNull(2_000) {
                snapshotFlow {
                    listState.layoutInfo.totalItemsCount > 0 && vm.state.items.isNotEmpty()
                }.first { it }
            }
            if (ready == true) {
                // 等待期间列表可能又变了（刷新 / 筛选 / 基线变化）：按**此刻**的列表重算并分派。
                val target = feedRestoreTarget(
                    anchor = anchorOnEnter,
                    currentThreadIds = latestItems.map { it.id },
                    headerCount = latestHeaderCount,
                    listExists = vm.state.items.isNotEmpty(),
                )
                when (target) {
                    FeedScrollTarget.None -> Unit
                    is FeedScrollTarget.ToItem ->
                        runCatching { listState.scrollToItem(target.lazyIndex, target.offsetPx) }
                }
            }
        }

        var pendingTid: Long? = null
        var pendingOffset = 0
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val firstThread = visible.firstOrNull { it.key is Long }
            // 只有锚点串就是屏幕上最上面那一项时，firstVisibleItemScrollOffset 才是它自己的偏移；
            // 上面还压着提示条时记 0（与串内阅读位置同一口径，见 ThreadDetailScreen）。
            val offset = if (firstThread != null && visible.firstOrNull()?.key == firstThread.key) {
                listState.firstVisibleItemScrollOffset
            } else {
                0
            }
            Triple(firstThread?.key as? Long, offset, listState.isScrollInProgress)
        }.collect { (tid, offset, scrolling) ->
            if (tid != null) {
                pendingTid = tid
                pendingOffset = offset
            }
            if (!scrolling) {
                captureFeedAnchor(latestItems.map { it.id }, pendingTid, pendingOffset)
                    ?.let(onAnchorChange)
            }
        }
    }

    when {
        state.showInitialLoading -> LoadingBox()

        state.error != null && state.items.isEmpty() ->
            ErrorBox(state.error, onRetry = { vm.refresh() })

        state.items.isEmpty() -> EmptyBox(
            "尚未订阅任何串",
            "在串详情页点右上角的书签图标即可订阅。\n订阅关系保存在服务端的「订阅 ID」上，与饼干无关。",
        )

        else -> Column(Modifier.fillMaxSize()) {
            // 内联提示条放在列表上方（不写进 LazyColumn 的头部项），头部项数与位置恢复不受影响。
            feedHint.topic?.let { topic ->
                GuideHintCard(topic = topic, onDismiss = { feedHint.dismiss() })
            }
            PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { vm.refresh() },
            modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                // 订阅改为本地增量刷新后，从其他客户端迁入的用户第一次需要
                // 自己滑到底完成一次全量加载，这里常驻提示，可手动关闭。
                if (!hintDismissed || vm.autoLoading || showResumeBanner) {
                    // 停下来时留一条可继续的提示（1.3.9b）：不是常驻按钮，只是这一次的收尾
                    if (showResumeBanner && vm.state.items.isNotEmpty()) {
                        item(key = "autoLoad-resume") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "已停止：目前 ${vm.state.items.size} 条订阅",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { vm.startAutoLoadAll() }) {
                                    Text("继续加载", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = { vm.autoStoppedEarly = false }) {
                                    Text("忽略", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    if (vm.autoLoading) {
                        // 自动全量加载的进度（1.3.9）：让用户知道正在逐个翻页，并且随时能停
                        item(key = "autoLoad-banner") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "正在慢慢加载全部订阅 · 已 ${vm.state.items.size} 条（第 ${vm.autoLoadedPages} 页）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { vm.stopAutoLoadAll() }) {
                                    Text("停止", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    item(key = "full-load-hint") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "若您的订阅不完整（例如刚迁入订阅 ID），请持续滑到底，" +
                                    "完成一次全量加载。之后刷新只做增量更新。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    scope.launch { container.settings.dismissFeedFullLoadHint() }
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "关闭提示",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }

                if (items.isEmpty()) {
                    item(key = "no-match") {
                        EmptyBox(emptyHint.first, emptyHint.second)
                    }
                }
                items(items, key = { it.id }) { thread ->
                    // 只有**滚动到可见**的条目才去问「有没有新回应」。
                    // 订阅接口不返回回应数，一进页面就把整页订阅挨个问一遍对小站太粗暴；
                    // 这个 LaunchedEffect 只在条目进入组合（≈进入可见区域）时触发。
                    //
                    // 键里带上 `countEpoch`：刷新 / 重新走进订阅页会把世代 +1，
                    // 此刻屏幕上的条目于是各自重问一次——只更新看得见的这几条，
                    // 其余几百个订阅一个请求都不发。
                    LaunchedEffect(thread.id, vm.countEpoch) { vm.ensureReplyCount(thread.id) }
                    // 回应数一到位就把这一串的「列表基线」记下来（只第一次写）。
                    // 键里带 replyCount：数从 null 变成具体值时会再跑一次，
                    // 正好是建基线需要的时机。建完这次 fresh 算出来是 0，不显示标记；
                    // 下次再看到这一串，比的就是它了。
                    LaunchedEffect(thread.id, thread.replyCount) { vm.ensureBaseline(thread) }
                    // 比较基准：优先用「我自己读进这一串时看到多少」（主动、更准），
                    // 没有才退回「我第一次在列表里见到它时多少」（被动基线）。
                    // 两者都没有就不显示标记——以前是「只有第 1 页／只有点开过的串」才有标记，
                    // 现在换成「凡是被展示过的串都有基准」（1.2.2a）。
                    // 静音的串算 0：不显示角标，也不参与「有更新」的视觉提示
                val fresh = if (muted.contains(thread.id)) 0 else freshCountOf(thread, seen, baseline)
                    FeedRow(
                        thread = thread,
                        container = container,
                        boardLabel = boardNameOf(thread.fid ?: 0L),
                        newReplyCount = fresh,
                        mutedNotice = muted.contains(thread.id),
                        selecting = selecting,
                        checked = thread.id in selected,
                        onCopy = onCopy,
                        // 订阅页的长按改由分类弹窗接管（1.3.1a）：
                        // 「复制 / 取消订阅 / 屏蔽此饼干」都搬进了那个弹窗，
                        // 否则长按只能二选一，做不到「长按选分类」。
                        onLongPress = if (selecting) null else ({ onLongPressThread(thread) }),
                        onClick = {
                            if (selecting) toggle(selected, thread.id) else onOpenThread(thread)
                        },
                    )
                    HorizontalDivider(
                        Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }

                item(key = "footer") {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            state.loadingMore -> InlineLoading()
                            // 检索 / 筛选时列表是裁过的，说「已到最后一页」会误导
                            !autoPage -> Unit
                            state.endReached -> Text(
                                "已到最后一页",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.padding(vertical = 14.dp),
                            )
                            else -> TextButton(onClick = { vm.loadMore() }) { Text("载入更多") }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * 订阅段的身份条（1.2.1b）。
 *
 * 为什么要有它：订阅列表与版块列表都是「一串 ThreadCard + 顶上一行字」，
 * 老用户从版块页切到订阅页，光看内容常常反应不过来自己在哪一页。
 * 这里给订阅段一条带底色的横幅——书签图标 + 「订阅」+ 现有条数 + 刷新，
 * 版块页那一行是**纯文字标题栏**，两种头部形态差别明确、又不用改动列表本身。
 */
@Composable
internal fun FeedBanner(
    count: Int,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    /** 打开订阅 ID 对话框（1.3.1a：原先单独一条 ID 条收进这里）。 */
    onManageId: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Bookmark,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "订阅",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "共 $count 个串",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (refreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(10.dp))
        }
        // 订阅 ID 的入口。原先它自己占一整行（含复制与「管理」），
        // 但那是「偶尔看一眼」的信息，把它收进身份条后腾出一行给分类（1.3.1a）。
        TextButton(
            onClick = onManageId,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            ),
        ) {
            Text("ID", style = MaterialTheme.typography.labelMedium)
        }
        TextButton(
            onClick = onRefresh,
            colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("刷新", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * 「这一串有多少条新回应」——列表上的徽章与「仅看有更新」筛选共用同一套算法（1.2.2a）。
 *
 * 比较基准优先取 `seen`（我**读进**这一串时它有多少条），没有才退回 `baseline`
 * （我第一次**在列表里看到**它时有多少条）；两者都没有就返回 0（不显示标记）。
 * 这样从没点开过的串、以及第 2 页以后的串，也都能算出「有没有新回应」。
 */
internal fun freshCountOf(
    thread: ThreadDto,
    seen: Map<Long, Int>,
    baseline: Map<Long, Int>,
): Int {
    val base = seen[thread.id] ?: baseline[thread.id] ?: return 0
    return ((thread.replyCount ?: 0) - base).coerceAtLeast(0)
}

/** 订阅条目：多选时左侧多一个勾选框。 */
@Composable
internal fun FeedRow(
    thread: ThreadDto,
    container: AppContainer,
    boardLabel: String?,
    newReplyCount: Int,
    /** 静音了新回应（1.3.9b）：只保留一个轻标记，让人知道是自己关的。 */
    mutedNotice: Boolean = false,
    selecting: Boolean,
    checked: Boolean,
    onCopy: (String, String) -> Unit,
    onClick: () -> Unit,
    /** 长按接管：订阅行改为弹「移动到分类」弹窗（1.3.1a），不再弹复制菜单。 */
    onLongPress: (() -> Unit)? = null,
    extraActions: List<Pair<String, () -> Unit>> = emptyList(),
) {
    // 有新回应的一行，左侧那道强调色竖条用的颜色
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        if (selecting) {
            Checkbox(checked = checked, onCheckedChange = { onClick() })
        }
        ThreadCard(
            thread = thread,
            cdnBase = container.cdnBase,
            onClick = onClick,
            onCopy = onCopy,
            boardLabel = boardLabel,
            newReplyCount = newReplyCount,
            extraActions = extraActions,
            longPressEnabled = !selecting,
            onLongPress = onLongPress,
            modifier = Modifier
                .weight(1f)
                // 有新回应的一行在左侧画一道竖条：既是「这串有更新」的位置提示，
                // 也让订阅页的列表与版块页一眼可辨（1.2.1b）。
                .then(
                    if (newReplyCount > 0 && !mutedNotice) {
                        Modifier.drawBehind {
                            drawRect(color = accent, size = Size(3.dp.toPx(), size.height))
                        }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

// ---------------------------------------------------------------------------------
// 发言段
// ---------------------------------------------------------------------------------

@Composable
internal fun PostsSegment(
    items: List<LocalPostRecord>,
    subTab: PostsTab,
    onSubTabChange: (PostsTab) -> Unit,
    outgoingCount: Int,
    replyCount: Int,
    filtered: Boolean,
    selecting: Boolean,
    selected: MutableList<Long>,
    listState: LazyListState,
    /** 按饼干筛（1.3.17b）：cookieOptions = (userHash, 显示名)；null 表示不筛。 */
    cookieOptions: List<Pair<String, String>> = emptyList(),
    filterCookie: String? = null,
    onCookieFilter: (String?) -> Unit = {},
    onOpen: (LocalPostRecord) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        // 与「设置 → 主题」那个二选一保持一致：撑满一行。
        // 以前不给宽度 modifier，这一行只按内容取固有宽度，窄屏下两个按钮挤在最左边、
        // 右侧空出一大片，看起来像没排好（1.2.2a 窄屏实测）。
        SingleChoiceSegmentedButtonRow(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            SegmentedButton(
                selected = subTab == PostsTab.Threads,
                onClick = { onSubTabChange(PostsTab.Threads) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            ) {
                Text(
                    if (outgoingCount > 0) "发串 $outgoingCount" else "发串",
                    maxLines = 1,
                    softWrap = false,
                )
            }
            SegmentedButton(
                selected = subTab == PostsTab.Replies,
                onClick = { onSubTabChange(PostsTab.Replies) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            ) {
                Text(
                    if (replyCount > 0) "回应 $replyCount" else "回应",
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        // 按饼干筛（1.3.17b）：只有存在两个以上饼干时才有意义，否则不占地方。
        // 有选中筛选时即使只剩一个饼干也要显示，否则没有取消入口（1.3.17c）
        if (cookieOptions.size > 1 || filterCookie != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = filterCookie == null,
                    onClick = { onCookieFilter(null) },
                    label = { Text("全部", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Checklist, null, Modifier.size(14.dp))
                    },
                )
                cookieOptions.forEach { (hash, label) ->
                    FilterChip(
                        selected = filterCookie == hash,
                        onClick = { onCookieFilter(if (filterCookie == hash) null else hash) },
                        label = {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }


        if (items.isEmpty()) {
            EmptyBox(
                when {
                    filtered -> "没有符合条件的发言记录"
                    subTab == PostsTab.Replies -> "暂无回应记录"
                    else -> "暂无发串记录"
                },
                if (filtered) "可更换关键词，或取消饼干筛选后再看。" else "自己发布的新串与回应将记录于此，仅保存在本机。",
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                items(items, key = { "${it.id}-${it.timestamp}" }) { item ->
                    MyPostRow(
                        item = item,
                        selecting = selecting,
                        checked = item.timestamp in selected,
                        onClick = {
                            if (selecting) toggle(selected, item.timestamp) else onOpen(item)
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
}

// ---------------------------------------------------------------------------------
// 订阅 ID
// ---------------------------------------------------------------------------------

/**
 * 订阅 ID 一行条。
 * 订阅是服务端按这个 ID 存的，所以必须让用户随时看得见、抄得走。
 */
// ---------------------------------------------------------------------------------
// 订阅分类（1.3.1a）
// ---------------------------------------------------------------------------------

/**
 * 分类筛选的两个特殊值。分类 id 是 12 位随机串，不会与它们撞上。
 * [GROUP_DEFAULT] 取空串：它对应的正是存储层「这条串没有 tie」这个状态。
 */
internal const val GROUP_ALL = "*"
internal const val GROUP_DEFAULT = ""

/** 虚拟分类「静音」（1.3.9）：只看被静音了新回应提示的串，不参与真实归类。 */
internal const val GROUP_MUTED = "\u0001muted"

/**
 * 当前分类筛选是否仍有效（1.3.11 抽成纯函数，便于单测）。
 *
 * 三个系统值（全部 / 默认分类 / 静音）永远有效；自建分类则要真实存在。
 * 之前这里漏了「静音」，导致点它就被判成"分类已解散"、弹回「全部」。
 */
internal fun groupFilterAlive(filter: String, groupIds: Collection<String>): Boolean =
    filter == GROUP_ALL || filter == GROUP_DEFAULT || filter == GROUP_MUTED ||
        groupIds.contains(filter)

/**
 * 分类条：最左「全部」，接着「默认分类」与各个自建分类，末尾「管理分类」。
 *
 * 顺序 1.3.3 调整（用户要求）：**「全部」放最前**，然后才是各分类（含默认分类）。
 * 以前「默认分类」打头、「全部」压尾，想不分类地看全部得先划到最右。
 *
 * 条目多时右侧有展开按钮（[CollapsibleFilterBar]），展开成多行，省得来回划。
 */
@Composable
internal fun FeedGroupBar(
    groups: List<SubGroup>,
    selected: String,
    counts: Map<String, Int>,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    /** 分类多时的索引入口（1.3.6e）：为 null 时不显示。 */
    onOpenIndex: (() -> Unit)? = null,
    /** 分类条末端的「新建」快捷入口（1.3.7c）：为 null 时不显示。 */
    onCreateGroup: (() -> Unit)? = null,
    /** 「默认分类」在自建分类之间的位置（1.3.8）：0 = 最前，等于 groups.size = 最后。 */
    defaultIndex: Int = 0,
    /** 静音名单条数（1.3.9）：大于 0 时末端多一个虚拟分类「静音」。 */
    mutedCount: Int = 0,
) {
    CollapsibleFilterBar(
        expanded = expanded,
        itemCount = groups.size + 5,
        onToggleExpand = onToggleExpand,
    ) {
        // 「分类」把原来的「索引」和「管理分类」合成一个入口（1.3.7b）：
        // 打开的面板里既能搜索分类、也能进管理，不必记两个按钮。
        // 位置按反馈：排在「全部」「默认分类」之后、其它分类之前（1.3.8d 修正——
        // 默认分类参与排序后，这颗胶囊要跟着它走，固定在它右边）。
        GroupChip(
            label = "全部",
            count = counts[GROUP_ALL] ?: 0,
            selected = selected == GROUP_ALL,
            leadingIcon = Icons.Rounded.Checklist,
        ) { onSelect(GROUP_ALL) }
        val safeDefaultIndex = defaultIndex.coerceIn(0, groups.size)
        var indexChipDrawn = false
        @Composable
        fun drawIndexChip() {
            if (indexChipDrawn) return
            indexChipDrawn = true
            AssistChip(
                onClick = onOpenIndex ?: onManage,
                label = { Text("分类", style = MaterialTheme.typography.labelMedium) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
        // 「默认分类」也参与排序（1.3.8）：按保存的位置插进自建分类之间，
        // 但它不可改名、不可解散——长按或索引面板里的管理对它只是看顺序。
        groups.forEachIndexed { index, group ->
            if (index == safeDefaultIndex) {
                GroupChip(
                    label = "默认分类",
                    leadingIcon = Icons.Rounded.Bookmark,
                    count = counts[GROUP_DEFAULT] ?: 0,
                    selected = selected == GROUP_DEFAULT,
                    onLongClick = onManage,
                ) { onSelect(GROUP_DEFAULT) }
                drawIndexChip()
            }
            GroupChip(
                label = group.name,
                count = counts[group.id] ?: 0,
                selected = selected == group.id,
                onLongClick = onManage,
            ) { onSelect(group.id) }
        }
        if (safeDefaultIndex >= groups.size) {
            GroupChip(
                label = "默认分类",
                    leadingIcon = Icons.Rounded.Bookmark,
                count = counts[GROUP_DEFAULT] ?: 0,
                selected = selected == GROUP_DEFAULT,
                onLongClick = onManage,
            ) { onSelect(GROUP_DEFAULT) }
            drawIndexChip()
        }
        // 虚拟分类「静音」（1.3.9）：只在有静音项时出现，点它只看那些串，便于集中恢复
        if (mutedCount > 0) {
            GroupChip(
                label = "静音",
                leadingIcon = Icons.Rounded.Block,
                count = mutedCount,
                selected = selected == GROUP_MUTED,
                onLongClick = onManage,
            ) { onSelect(GROUP_MUTED) }
        }        // 分类条末端放一个「新建」：新建分类是高频动作，不该只藏在管理面板里（1.3.7c）
        if (onCreateGroup != null) {
            AssistChip(
                onClick = onCreateGroup,
                label = { Text("新建", style = MaterialTheme.typography.labelMedium) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    leadingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

/**
 * 分类索引面板（1.3.6e）。
 *
 * 分类上限从 40 提到 100 之后，横滑条就彻底不好用了：一屏看不到几个，
 * 划到手指酸也未必找得到。这里给一个**全量面板**：
 * 顶部能搜名字，每一行显示该分类下的条数，点一下即筛选。
 * 只读取已有的分类与计数，不新增任何存储。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupIndexSheet(
    groups: List<SubGroup>,
    defaultIndex: Int,
    selected: String,
    counts: Map<String, Int>,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val keyword = query.trim()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "分类索引",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                // 管理入口固定在标题行右侧（1.3.8）：此前只在面板最底部，用户找不到改名/解散。
                TextButton(onClick = onManage) { Text("管理") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("搜索分类名", style = MaterialTheme.typography.bodySmall) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    // 面板里一次能看十几行，比横滑条的一行强得多
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                IndexRow("全部", counts[GROUP_ALL] ?: 0, selected == GROUP_ALL) {
                    onSelect(GROUP_ALL)
                }
                // 与主分类条 / 管理弹层共用统一顺序；默认分类不再被固定画在最前。
                // 「全部」仍是系统入口，留在首位；搜索只过滤分类，不改变顺序。
                unifiedGroupOrder(groups, defaultIndex).forEach { key ->
                    if (key == DEFAULT_ORDER_KEY) {
                        IndexRow(
                            "默认分类",
                            counts[GROUP_DEFAULT] ?: 0,
                            selected == GROUP_DEFAULT,
                            onManage = onManage,
                        ) { onSelect(GROUP_DEFAULT) }
                    } else {
                        groups.firstOrNull { it.id == key }
                            ?.takeIf { groupNameMatches(it.name, keyword) }
                            ?.let { group ->
                                IndexRow(
                                    group.name,
                                    counts[group.id] ?: 0,
                                    selected == group.id,
                                    onManage = onManage,
                                ) { onSelect(group.id) }
                            }
                    }
                }
                if (groups.isNotEmpty() &&
                    keyword.isNotEmpty() &&
                    groups.none { groupNameMatches(it.name, keyword) }
                ) {
                    Text(
                        "没有匹配的分类",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            HorizontalDivider()
            TextButton(onClick = onManage, modifier = Modifier.fillMaxWidth()) {
                Text("管理分类")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** 索引面板里的一行：名字 + 条数 + 选中勾。 */
@Composable
private fun IndexRow(
    label: String,
    count: Int,
    selected: Boolean,
    onManage: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        if (onManage != null) {
            // 行尾「管理」：点进去就是这个分类的改名/解散/排序（1.3.8）
            TextButton(onClick = onManage) {
                Text("管理", style = MaterialTheme.typography.labelSmall)
            }
        }
        if (selected) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * 可横滑的筛选条，条目多时能展开成多行（1.3.3）。
 *
 * 收起时保持原样：一行横滑。右侧给一个展开按钮，点开换成 [FlowRow] 一次看全，
 * 再点收起。条目不超过 [EXPAND_THRESHOLD] 个时不给按钮——三两个标签一行放得下，
 * 多一个箭头只是噪音。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CollapsibleFilterBar(
    expanded: Boolean,
    itemCount: Int,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        // 展开后整块最高 180dp，箭头若居中会漂在右边缘中间，离它要控制的标签很远；
        // 顶对齐就始终贴着第一行（1.3.3c）
        verticalAlignment = if (expanded) Alignment.Top else Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (expanded) {
                // 展开态给一个高度上限：分类特别多时不至于把下面的列表挤没，
                // 超过的部分在条内纵向滚动（180dp 大约四行）
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) { content() }
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { content() }
            }
        }
        if (itemCount > EXPAND_THRESHOLD) {
            // 触摸区 40dp：原来 30dp 小于常用的 48dp 触控下限，标签多的时候容易点空（1.3.3c）。
            // 图标本身还是 18dp，不抢标签的视觉重量。
            IconButton(onClick = onToggleExpand, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起" else "展开",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** 筛选条超过这个条目数才给展开按钮。 */
internal const val EXPAND_THRESHOLD = 4

/** 一个分类字段。条数只在该分类有条目时显示——空格子标个 0 只是噪音。 */
@Composable
internal fun GroupChip(
    label: String,
    count: Int,
    selected: Boolean,
    onLongClick: (() -> Unit)? = null,
    /** 系统内建分类/功能用图标标出来，避免被当成用户自建的分类（1.3.11）。 */
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    // 长按分类名 = 直接进管理（1.3.8）：管理入口此前藏在面板第二层，用户找不到改名/删除。
    val longPressModifier = if (onLongClick == null) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val lp = awaitLongPressOrCancellation(down.id)
            if (lp != null) {
                lp.consume()
                onLongClick()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                }
            }
        }
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = longPressModifier,
        leadingIcon = if (leadingIcon == null) null else {
            {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
        },
        label = {
            Text(
                text = if (count > 0) "$label $count" else label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        },
    )
}

/** 弹窗里的一行操作。左对齐、整行可点，比一堆 TextButton 居中排列好扫。 */
@Composable
internal fun SheetAction(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * 长按订阅行、或多选后点「归类」打开的弹窗。
 *
 * 为什么把复制与取消订阅也搬进来：订阅行的长按原先弹的是复制菜单，
 * 现在被分类接管。若只留分类，用户就失去了「长按复制」这条路——
 * 把它们并进同一个弹窗，长按仍然是「对这条串能做的所有事」。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SubscriptionGroupSheet(
    threads: List<ThreadDto>,
    groups: List<SubGroup>,
    defaultIndex: Int,
    /** 单条时的当前分类；多条（或未归类）为 null。 */
    currentGroupId: String?,
    onDismiss: () -> Unit,
    /** 选中某个已有分类；null = 默认分类。 */
    onPick: (String?) -> Unit,
    onCreateAndPick: (String) -> Unit,
    onCopy: (String, String) -> Unit,
    /** 这条（或这批）是否已静音新回应（1.3.9）。 */
    muted: Boolean = false,
    /** 静音开关；null 表示不提供。 */
    onToggleMute: (() -> Unit)? = null,
    onUnsubscribe: () -> Unit,
    /** 为空表示不提供（多条时 / 这条串没有饼干）。 */
    onBlockCookie: (() -> Unit)?,
) {
    var newName by remember { mutableStateOf("") }
    val single = threads.singleOrNull()

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = if (single != null) "移动到分类" else "把 ${threads.size} 项移动到分类",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (single != null) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = htmlToPlainText(single.content).ifBlank { single.displayTitle },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(12.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 多选时不标当前分类：那批串本来就可能分属不同分类，
                // 标亮一个会让人以为它们都在这儿。
                val mark = single != null
                // 归类选择也按主列表的统一顺序展示（默认分类可在任意槽位）。
                unifiedGroupOrder(groups, defaultIndex).forEach { key ->
                    if (key == DEFAULT_ORDER_KEY) {
                        GroupChip("默认分类", 0, mark && currentGroupId == null) { onPick(null) }
                    } else {
                        groups.firstOrNull { it.id == key }?.let { group ->
                            GroupChip(group.name, 0, mark && currentGroupId == group.id) {
                                onPick(group.id)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(SubGroupStore.MAX_NAME_LENGTH) },
                    placeholder = { Text("新建分类名", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = { onCreateAndPick(newName) },
                    enabled = newName.isNotBlank(),
                ) { Text("新建并归入") }
            }

            if (single != null) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SheetAction("复制串号") { onCopy("${single.id}", "串号") }
                SheetAction("复制链接") {
                    onCopy("https://www.nmbxd1.com/t/${single.id}", "链接")
                }
                SheetAction("复制正文") {
                    onCopy(htmlToPlainText(single.content), "正文")
                }
                if (onToggleMute != null) {
                    SheetAction(if (muted) "恢复新回应提示" else "不再提示新回应", onToggleMute)
                }
                SheetAction("取消订阅", onUnsubscribe)
                if (onBlockCookie != null) SheetAction("屏蔽饼干", onBlockCookie)
            }

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    }
}

/**
 * 分类管理（1.3.20）：搜索、拖动排序、上下移、新建、改名、解散。
 *
 * 结构是「固定头（标题 / 搜索）+ 可滚列表 + 固定底（新建 / 关闭）」：
 * 列表用 [LazyColumn] 且不放进整块 `verticalScroll`，所以 100 个分类时搜索框与底部按钮不会被
 * 列表带走；外层 `imePadding()` + `decorFitsSystemWindows = false` 让键盘弹出时卡片整体缩在
 * 键盘上方。默认分类与自建分类在**同一条统一顺序**里（[unifiedGroupOrder]），拖动、箭头、
 * 删除后的位置修正都走存储层的同一套纯函数，一次 edit 原子写回两个键。
 *
 * 拖动只改界面上的草稿顺序：按住左侧把手上下拖，浮起的行跟随手指、目标槽位高亮；
 * 松手才把最终顺序交给 `reorder` 写一次盘（不逐格写）。拖动期间搜索、箭头、改名、解散全部禁用；
 * 搜索词非空时禁用拖动与箭头（改名、解散仍可用）。
 */
@Composable
internal fun GroupManageDialog(
    container: AppContainer,
    groups: List<SubGroup>,
    counts: Map<String, Int>,
    initialDefaultIndex: Int = 0,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val dragState = remember { GroupManageDragState() }
    var newName by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editingText by remember { mutableStateOf("") }
    var confirmId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    // 松手后的乐观顺序：等落盘的 orderFlow 追上再撤掉，避免松手瞬间闪回旧顺序。
    var overrideKeys by remember { mutableStateOf<List<String>?>(null) }

    // 管理弹层自己的顺序来源：groups 与 defaultIndex 来自同一次读取，不会出现两键不同步的中间帧。
    // 初次组合用调用方已拿到的 groups + defaultIndex 兜底，随后由 DataStore 的当前值接管。
    // 初始值必须带上真实的默认分类位置，否则先按 0 画一帧、真实顺序到达时 LazyColumn 会把
    // 默认分类行锚定在新位置，导致刚打开就滚到中间（实测复现过）。
    val order by container.subGroups.orderFlow.collectAsStateWithLifecycle(
        initialValue = GroupOrderState(groups, initialDefaultIndex.coerceIn(0, groups.size)),
    )
    val persistedKeys = remember(order.groups, order.defaultIndex) {
        unifiedGroupOrder(order.groups, order.defaultIndex)
    }
    // 落盘后的顺序与松手的草稿一致（或等待超时）就撤掉乐观草稿，回到真实数据。
    LaunchedEffect(persistedKeys, overrideKeys) {
        val pending = overrideKeys ?: return@LaunchedEffect
        if (pending == persistedKeys) {
            overrideKeys = null
        } else {
            delay(1200L)
            if (overrideKeys == pending && persistedKeys != pending) overrideKeys = null
        }
    }
    val keyword = query.trim()
    val searching = keyword.isNotEmpty()
    // 搜索 / 清除搜索后从结果顶部开始看：LazyColumn 会锚定旧首项，不重置的话排在前面的匹配项会被挡在视口外。
    LaunchedEffect(keyword) {
        listState.scrollToItem(0)
    }
    val displayedKeys = remember(persistedKeys, overrideKeys) {
        reconcileGroupOrder(overrideKeys ?: persistedKeys, order.groups, order.defaultIndex)
    }
    val rows = remember(displayedKeys, order.groups) {
        displayedKeys.mapNotNull { key ->
            if (key == DEFAULT_ORDER_KEY) {
                ManageGroupRow(key = key, name = DEFAULT_GROUP_NAME, group = null, isDefault = true)
            } else {
                order.groups.firstOrNull { it.id == key }?.let { group ->
                    ManageGroupRow(key = key, name = group.name, group = group, isDefault = false)
                }
            }
        }
    }
    // 搜索对「默认分类」一视同仁：名字命中就留下；这样无结果时能给出干净的空态。
    val visibleRows = remember(rows, searching, query) {
        if (!searching) rows else rows.filter { groupNameMatches(it.name, query) }
    }
    val emptySearch = searching && visibleRows.isEmpty()
    val mutedNow by container.subGroups.mutedFlow.collectAsStateWithLifecycle(emptySet())

    val dragging = dragState.draggingKey != null
    val canStartDrag = !searching && editingId == null && confirmId == null && visibleRows.size > 1
    val sortingEnabled = !searching && !dragging
    val rowHeightPx = with(density) { GROUP_ROW_HEIGHT.toPx() }
    val handleInsetPx = with(density) { ((GROUP_ROW_HEIGHT - GROUP_HANDLE_SIZE) / 2).toPx() }

    // 把当前数据交给拖动控制器（普通字段，不是快照状态，重组时刷新即可）。
    dragState.keys = visibleRows.map { it.key }
    dragState.listState = listState
    dragState.rowHeightPx = rowHeightPx
    dragState.handleInsetPx = handleInsetPx
    dragState.startAllowed = canStartDrag
    dragState.onReorder = { nextOrder, movedKey, movedTo ->
        overrideKeys = nextOrder
        scope.launch {
            val result = runCatching { container.subGroups.reorder(nextOrder) }
            if (result.isFailure && overrideKeys == nextOrder) {
                overrideKeys = null
                onToast("调整顺序失败，请重试")
            }
            // 等新顺序布局完成：LazyColumn 会锚定原来的首项，往上拖到视口上方时被拖行会被顶出视口，
            // 这时把它滚回可见区，避免松手后「人不见了」。
            withFrameNanos { }
            withFrameNanos { }
            val movedItemKey = "group-row:$movedKey"
            if (visibleRows.isNotEmpty() &&
                listState.layoutInfo.visibleItemsInfo.none { it.key == movedItemKey }
            ) {
                listState.scrollToItem(movedTo.coerceIn(0, visibleRows.lastIndex))
            }
        }
    }

    // 拖到列表上下边缘时自动滚动；滚动后再按手指位置重算落点。每帧只滚一点，不写盘。
    LaunchedEffect(dragState.draggingKey) {
        if (dragState.draggingKey == null) return@LaunchedEffect
        val edge = with(density) { 56.dp.toPx() }
        val maxStep = with(density) { 14.dp.toPx() }
        while (isActive && dragState.draggingKey != null) {
            val height = dragState.viewportHeightPx
            val y = dragState.pointerY
            val step = when {
                height <= 0f -> 0f
                y < edge -> -(((edge - y) / edge).coerceIn(0.25f, 1f) * maxStep)
                y > height - edge -> (((y - (height - edge)) / edge).coerceIn(0.25f, 1f) * maxStep)
                else -> 0f
            }
            if (step != 0f && listState.scrollBy(step) != 0f) dragState.updateTarget()
            delay(16L)
        }
    }

    val requestDismiss = {
        if (dragState.draggingKey == null) onDismiss()
    }

    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            val imeVisible = WindowInsets.ime.getBottom(density) > 0
            // 卡片最高 90% 可用高度（含键盘让位后的高度），上限 700dp；
            // 列表用 weight(1f, fill = false)，分类少时卡片自动收短，分类多时停在高度上限内滚动。
            val cardMaxHeight = minOf(700.dp, maxHeight * 0.9f)

            // 键盘弹出会压短列表：正在改名的那一行要自动滚回可见区域，否则输入框会被滚出视口。
            LaunchedEffect(editingId, imeVisible, visibleRows) {
                val id = editingId ?: return@LaunchedEffect
                val index = visibleRows.indexOfFirst { it.key == id }
                if (index >= 0) listState.animateScrollToItem(index)
            }

            Column(Modifier.fillMaxSize()) {
                // 遮罩是卡片的兄弟节点（上下两块，与卡片不重叠），不是父容器：
                // 不吞卡片内的手势，拖动把手与按钮才不会时灵时不灵（硬约束 1.3.4b）。
                GroupManageScrim(Modifier.weight(1f), requestDismiss)
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier
                            // 宽度钳制写在 fillMaxWidth 之前，否则在平板上会被父宽钉满（硬约束 1.3.4b）
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .heightIn(max = cardMaxHeight),
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
                        ) {
                            // ---------------- 固定头：标题、说明、搜索（不随列表滚动）
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "管理分类",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "自建 ${order.groups.size}/${SubGroupStore.MAX_GROUPS}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                            if (!imeVisible) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "按住左侧把手拖动，或用箭头微调顺序；搜索时暂停排序。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = query,
                                onValueChange = {
                                    query = it
                                    // 搜索会重排行集合：结束行内编辑 / 解散确认，免得确认行被过滤后还锁着拖动
                                    editingId = null
                                    confirmId = null
                                },
                                enabled = !dragging,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                placeholder = { Text("搜索分类名", style = MaterialTheme.typography.bodySmall) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                trailingIcon = if (query.isNotEmpty()) {
                                    {
                                        IconButton(
                                            onClick = { query = "" },
                                            enabled = !dragging,
                                            modifier = Modifier.size(40.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Clear,
                                                contentDescription = "清除搜索",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (searching && !emptySearch && !imeVisible) {
                                Text(
                                    "找到 ${visibleRows.size} 个分类；搜索时暂停拖动与箭头排序，改名和解散仍可用。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            if (mutedNow.isNotEmpty() && !imeVisible) {
                                // 静音名单的集中恢复入口（1.3.11）：不必回分类条也能清掉
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "静音新回应 ${mutedNow.size} 条",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GroupTextAction("全部恢复", enabled = !dragging) {
                                        scope.launch {
                                            container.subGroups.setMuted(emptyList())
                                            onToast("已恢复全部静音")
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))

                            // ---------------- 可滚列表（固定高度上限内自己滚，绝不整块 verticalScroll）
                            Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { dragState.viewportHeightPx = it.height.toFloat() },
                                ) {
                                    itemsIndexed(
                                        visibleRows,
                                        key = { _, row -> "group-row:${row.key}" },
                                    ) { index, row ->
                                        val group = row.group
                                        when {
                                            group != null && confirmId == row.key -> GroupConfirmRow(
                                                name = row.name,
                                                count = counts[group.id] ?: 0,
                                                onConfirm = {
                                                    scope.launch {
                                                        container.subGroups.delete(group.id)
                                                        onToast("已解散「${row.name}」")
                                                    }
                                                    confirmId = null
                                                },
                                                onCancel = { confirmId = null },
                                            )

                                            group != null && editingId == row.key -> GroupRenameRow(
                                                value = editingText,
                                                onValueChange = {
                                                    editingText = it.take(SubGroupStore.MAX_NAME_LENGTH)
                                                },
                                                onSave = {
                                                    val target = group
                                                    scope.launch {
                                                        val ok = container.subGroups.rename(target.id, editingText)
                                                        onToast(if (ok) "已改名" else "改名失败：名字为空、重复或与保留名冲突")
                                                    }
                                                    editingId = null
                                                },
                                                onCancel = { editingId = null },
                                            )

                                            else -> {
                                                val isSource = dragging && dragState.draggingKey == row.key
                                                val handleEnabled = canStartDrag && (!dragging || isSource)
                                                GroupManageRow(
                                                    name = row.name,
                                                    count = if (group != null) counts[group.id] ?: 0 else 0,
                                                    isDefault = row.isDefault,
                                                    moveUpEnabled = sortingEnabled && index > 0,
                                                    moveDownEnabled = sortingEnabled && index < visibleRows.lastIndex,
                                                    actionsEnabled = !dragging,
                                                    sortingEnabled = sortingEnabled,
                                                    handleEnabled = handleEnabled,
                                                    isDragSource = isSource,
                                                    isDropTarget = dragging && dragState.targetIndex == index &&
                                                        dragState.draggingKey != row.key,
                                                    onMoveUp = {
                                                        scope.launch { container.subGroups.moveStep(row.key, up = true) }
                                                    },
                                                    onMoveDown = {
                                                        scope.launch { container.subGroups.moveStep(row.key, up = false) }
                                                    },
                                                    onRename = row.group?.let { target ->
                                                        {
                                                            editingId = row.key
                                                            editingText = target.name
                                                            confirmId = null
                                                        }
                                                    },
                                                    onDelete = row.group?.let {
                                                        {
                                                            confirmId = row.key
                                                            editingId = null
                                                        }
                                                    },
                                                    handleHint = when {
                                                        editingId != null || confirmId != null ->
                                                            "结束改名或确认后再拖动排序"
                                                        visibleRows.size <= 1 -> "只有一个分类，无需拖动排序"
                                                        else -> "按住拖动「${row.name}」排序"
                                                    },
                                                    handleModifier = Modifier.pointerInput(row.key) {
                                                        detectDragGestures(
                                                            onDragStart = { offset ->
                                                                dragState.start(row.key, offset.y)
                                                                if (dragState.draggingKey != null) {
                                                                    haptics.performHapticFeedback(
                                                                        HapticFeedbackType.LongPress,
                                                                    )
                                                                }
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                dragState.drag(dragAmount.y)
                                                            },
                                                            onDragEnd = { dragState.end() },
                                                            onDragCancel = { dragState.cancel() },
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    if (!searching && order.groups.isEmpty()) {
                                        item(key = "group-empty-hint") {
                                            Text(
                                                "还没有自建分类。在下方新建，之后长按任意订阅即可归类。",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.padding(vertical = 10.dp),
                                            )
                                        }
                                    }
                                    if (emptySearch) {
                                        item(key = "group-no-result") {
                                            Column(
                                                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                Text(
                                                    "没有匹配的分类",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    "换个关键词试试，或清除搜索查看全部分类。",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.outline,
                                                )
                                                TextButton(onClick = { query = "" }) { Text("清除搜索") }
                                            }
                                        }
                                    }
                                }

                                // 浮起的拖动行：跟随手指，原行淡出；目标槽位由列表里的行背景高亮。
                                GroupManageDragGhost(dragState, visibleRows, counts, rowHeightPx)
                            }

                            // ---------------- 固定底：新建 / 关闭（不随列表滚动）
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            Row(
                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = newName,
                                    onValueChange = { newName = it.take(SubGroupStore.MAX_NAME_LENGTH) },
                                    placeholder = { Text("新分类名", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    enabled = !dragging,
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                TextButton(
                                    onClick = {
                                        val name = newName
                                        scope.launch {
                                            when (val result = container.subGroups.create(name)) {
                                                is GroupCreate.Ok -> {
                                                    onToast("已新建「${result.group.name}」")
                                                    newName = ""
                                                    // 搜索中新建后清空关键词，保证新分类立刻可见
                                                    query = ""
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
                                    enabled = newName.isNotBlank() && !dragging,
                                ) { Text("新建") }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = requestDismiss, enabled = !dragging) { Text("关闭") }
                            }
                        }
                    }
                }
                GroupManageScrim(Modifier.weight(1f), requestDismiss)
            }
        }
    }
}

/** 管理弹层里每一行要显示的内容：默认分类的 [group] 为 null。 */
private data class ManageGroupRow(
    val key: String,
    val name: String,
    val group: SubGroup?,
    val isDefault: Boolean,
)

/** 管理弹层里一行分类的固定高度（dp）：拖动时按它把手指位置换算成落点槽位。 */
private val GROUP_ROW_HEIGHT = 48.dp

/** 拖动把手的触控区尺寸（dp）。 */
private val GROUP_HANDLE_SIZE = 40.dp

/** 管理弹层上下两块不重叠的遮罩：只当卡片的兄弟节点，不当父容器（硬约束 1.3.4b）。 */
@Composable
private fun GroupManageScrim(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            // 与其它弹层同一档较轻遮罩，减少可点击卡片与背景之间的突兀色差。
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
    )
}

/**
 * 管理分类弹层的拖动状态（1.3.20）。
 *
 * 拖动时**不改**列表数据（避免 LazyColumn 首项按 key 锚定导致滚动跳动），只记录手指在列表
 * 视口里的 Y 与落点槽位；松手时一次性把最终顺序交给 [onReorder]，由存储层一次 edit 写回两键。
 * 拖动期间没有改名 / 解散行、搜索也被禁用，所有行等高，因此落点槽位 = 内容 Y ÷ 行高。
 */
private class GroupManageDragState {
    /** 当前显示的统一 key（默认分类用 DEFAULT_ORDER_KEY）；由 composable 每次重组时刷新。 */
    var keys: List<String> = emptyList()
    var listState: LazyListState? = null
    var rowHeightPx: Float = 0f
    var handleInsetPx: Float = 0f
    var viewportHeightPx: Float = 0f
    var startAllowed: Boolean = false
    var onReorder: ((List<String>, String, Int) -> Unit)? = null

    var draggingKey by mutableStateOf<String?>(null)
        private set
    var targetIndex by mutableStateOf(-1)
        private set
    var pointerY by mutableStateOf(0f)
        private set
    var grabOffsetY by mutableStateOf(0f)
        private set

    fun start(key: String, handleOffsetY: Float) {
        if (!startAllowed || draggingKey != null) return
        val list = listState ?: return
        val rowH = rowHeightPx
        if (rowH <= 0f) return
        val index = keys.indexOf(key)
        if (index !in keys.indices) return
        val rowTop = (index - list.firstVisibleItemIndex) * rowH - list.firstVisibleItemScrollOffset
        pointerY = rowTop + handleInsetPx + handleOffsetY
        grabOffsetY = handleInsetPx + handleOffsetY
        targetIndex = index
        draggingKey = key
    }

    fun drag(deltaY: Float) {
        if (draggingKey == null) return
        pointerY += deltaY
        updateTarget()
    }

    /** 按手指在视口里的 Y 重算落点槽位（自动滚动后也要调用）。 */
    fun updateTarget() {
        val list = listState ?: return
        val rowH = rowHeightPx
        if (rowH <= 0f || keys.isEmpty()) return
        // 拖动期间行等高且列表里没有别的子项：内容坐标 = 视口坐标 + 已滚动距离。
        val scrolled = list.firstVisibleItemIndex * rowH + list.firstVisibleItemScrollOffset
        targetIndex = floor((pointerY + scrolled) / rowH).toInt().coerceIn(0, keys.lastIndex)
    }

    fun end() {
        val key = draggingKey ?: return
        val target = targetIndex
        val base = keys
        val from = base.indexOf(key)
        reset()
        if (from < 0 || target !in base.indices || target == from) return
        val next = base.toMutableList()
        next.add(target, next.removeAt(from))
        onReorder?.invoke(next, key, target)
    }

    fun cancel() = reset()

    private fun reset() {
        draggingKey = null
        targetIndex = -1
        pointerY = 0f
        grabOffsetY = 0f
    }
}

/**
 * 浮起的拖动行（只在拖动时存在）。
 *
 * 单独拆出来，是为了让 `pointerY` 这种每帧变化的状态只重组这个覆盖层，
 * 不带着头部、列表与底部一起重组（接近 100 个分类时尤其重要）。
 */
@Composable
private fun BoxScope.GroupManageDragGhost(
    dragState: GroupManageDragState,
    rows: List<ManageGroupRow>,
    counts: Map<String, Int>,
    rowHeightPx: Float,
) {
    val sourceKey = dragState.draggingKey ?: return
    val ghost = rows.firstOrNull { it.key == sourceKey } ?: return
    val maxTop = (dragState.viewportHeightPx - rowHeightPx).coerceAtLeast(0f)
    val topPx = (dragState.pointerY - dragState.grabOffsetY).coerceIn(0f, maxTop)
    Box(Modifier.matchParentSize()) {
        GroupManageRow(
            name = ghost.name,
            count = ghost.group?.let { counts[it.id] } ?: 0,
            isDefault = ghost.isDefault,
            moveUpEnabled = false,
            moveDownEnabled = false,
            actionsEnabled = false,
            sortingEnabled = false,
            handleEnabled = false,
            isDragSource = false,
            isDropTarget = false,
            onMoveUp = {},
            onMoveDown = {},
            onRename = null,
            onDelete = null,
            handleModifier = Modifier,
            handleHint = "",
            modifier = Modifier
                .offset { IntOffset(0, topPx.roundToInt()) }
                .zIndex(1f),
            ghost = true,
        )
    }
}

/**
 * 管理弹层里的一行（1.3.20）：拖动把手 + 名字 + 数量 + 上下箭头 + 改名 / 解散。
 *
 * 行高固定为 [GROUP_ROW_HEIGHT]，拖动时才能用「手指在列表视口里的 Y ÷ 行高」直接算落点槽位。
 * 拖动期间所有动作、箭头都禁用；被拖动行在原位淡出，由浮起的同一行跟随手指。
 * 上下箭头保留原有视觉方向（[GroupMoveButton]），同时是读屏用户可用的精确移动替代。
 */
@Composable
private fun GroupManageRow(
    name: String,
    count: Int,
    isDefault: Boolean,
    moveUpEnabled: Boolean,
    moveDownEnabled: Boolean,
    actionsEnabled: Boolean,
    sortingEnabled: Boolean,
    handleEnabled: Boolean,
    isDragSource: Boolean,
    isDropTarget: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    handleModifier: Modifier,
    handleHint: String,
    modifier: Modifier = Modifier,
    ghost: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    val background = when {
        ghost || isDragSource -> MaterialTheme.colorScheme.surfaceVariant
        isDropTarget -> MaterialTheme.colorScheme.secondaryContainer
        else -> Color.Transparent
    }
    val handleDescription = when {
        ghost -> null
        isDragSource -> "正在拖动排序"
        !actionsEnabled -> "正在拖动其它分类"
        !sortingEnabled -> "搜索时不能拖动排序"
        !handleEnabled -> handleHint
        else -> "按住拖动「$name」排序"
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(GROUP_ROW_HEIGHT)
            .then(if (ghost) Modifier.shadow(6.dp, shape) else Modifier)
            .clip(shape)
            .background(background)
            .alpha(if (isDragSource) 0.35f else 1f)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(GROUP_HANDLE_SIZE)
                .clip(RoundedCornerShape(8.dp))
                .then(if (ghost) Modifier else handleModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = handleDescription,
                modifier = Modifier.size(22.dp),
                tint = when {
                    ghost -> MaterialTheme.colorScheme.primary
                    handleEnabled || isDragSource -> MaterialTheme.colorScheme.onSurfaceVariant
                    // 禁用图标用 token 里的 disabledInk（五套各自 ≥3:1），不再靠 outline 降透明度。
                    else -> LocalAppColors.current.disabledInk
                },
            )
        }
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isDefault) {
            Text(
                text = "不可解散",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            GroupMoveButton(up = true, enabled = moveUpEnabled, onClick = onMoveUp)
            GroupMoveButton(up = false, enabled = moveDownEnabled, onClick = onMoveDown)
            Spacer(Modifier.width(70.dp))
        } else {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
            )
            Spacer(Modifier.width(2.dp))
            GroupMoveButton(up = true, enabled = moveUpEnabled, onClick = onMoveUp)
            GroupMoveButton(up = false, enabled = moveDownEnabled, onClick = onMoveDown)
            Spacer(Modifier.width(2.dp))
            GroupTextAction("改名", enabled = actionsEnabled, onClick = onRename ?: {})
            GroupTextAction("解散", enabled = actionsEnabled, onClick = onDelete ?: {})
        }
    }
}

/** 解散二次确认行：写清「串回到默认分类、订阅本身不受影响」。 */
@Composable
private fun GroupConfirmRow(
    name: String,
    count: Int,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            "解散「$name」？其中的 $count 个串会回到默认分类，订阅本身不受影响。",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onConfirm) { Text("解散") }
            TextButton(onClick = onCancel) { Text("取消") }
        }
    }
}

/** 行内改名：自动聚焦输入框；取消不会改任何数据。 */
@Composable
private fun GroupRenameRow(
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
        )
        TextButton(onClick = onSave) { Text("保存") }
        TextButton(onClick = onCancel) { Text("取消") }
    }
}
/**
 * 分类行上的上移 / 下移按钮（1.3.4）。
 *
 * 到边界时**置灰而不是隐藏**：藏起来会让同行后面的「改名／解散」左右跳动。
 * 尺寸 36dp：这一行要同时放下名字、数量、两个箭头与两个动作，
 * 48dp 的标准触控区在 360dp 窄屏上放不下，36dp 是实测能点准又塞得进的折中。
 */
@Composable
internal fun GroupMoveButton(up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(36.dp)) {
        Icon(
            imageVector = if (up) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (up) "上移" else "下移",
            modifier = Modifier.size(20.dp),
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                LocalAppColors.current.disabledInk
            },
        )
    }
}

/**
 * 分类行上的文字按钮。
 *
 * 不用 `TextButton` 是因为它有 58dp 的最小宽度，加上两个箭头之后，
 * 360dp 窄屏的一行就塞不下了（名字会被挤成两三个字加省略号）。
 */
@Composable
internal fun GroupTextAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (enabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        },
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
    )
}

@Composable
internal fun SubscriptionIdDialog(
    currentId: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
    onReset: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var showQr by remember { mutableStateOf(false) }
    var qr by remember(currentId) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(currentId, showQr) {
        if (showQr) qr = generateQrImageBitmap(currentId.ifBlank { "none" })
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("订阅 ID", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "订阅关系保存在服务端的此 ID 下，与饼干无关——更换饼干不会影响订阅。" +
                    "该 ID 仅保存在本机。重装或更换设备后，需重新填入方能恢复订阅，建议立即备份。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            Text("当前 ID", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currentId.ifBlank { "（尚未生成）" },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { clipboard.setText(AnnotatedString(currentId)) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "复制", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { showQr = !showQr }) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = "二维码", modifier = Modifier.size(18.dp))
                }
            }

            if (showQr) {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    qr?.let {
                        androidx.compose.foundation.Image(
                            bitmap = it,
                            contentDescription = "订阅 ID 二维码",
                            modifier = Modifier.size(190.dp).clip(RoundedCornerShape(8.dp)),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "在另一台设备扫描此二维码，或直接填入上方字符串，即可恢复订阅。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("填入已有的 ID 恢复订阅", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("粘贴此前备份的订阅 ID") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onApply(input) }, enabled = input.isNotBlank()) {
                    Text("恢复订阅")
                }
                TextButton(onClick = { input = "" }, enabled = input.isNotBlank()) {
                    Text("清除输入")
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))
            Text(
                "生成新 ID 后，当前订阅将不再显示（数据仍在服务端，填回旧 ID 即可恢复）。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onReset) { Text("生成新的订阅 ID") }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 历史 / 发言的行
// ---------------------------------------------------------------------------------

@Composable
internal fun VisitedRow(
    item: VisitedThread,
    selecting: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
) {
    // 岛上大多没有标题，用正文摘要当主文案才认得出是哪个串
    val heading = item.preview.ifBlank { item.title }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) Checkbox(checked = checked, onCheckedChange = { onClick() })
        Column(Modifier.weight(1f).padding(start = if (selecting) 0.dp else 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
            Text(
                text = heading.ifBlank { "（这条没有正文）" },
                style = MaterialTheme.typography.bodyLarge,
                color = if (heading.isBlank()) MaterialTheme.colorScheme.outline
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildString {
                    append("No.${item.tid}")
                    if (item.forumName.isNotBlank()) append(" · ${item.forumName}")
                    append(" · 回应 ${item.replyCount}")
                    append(" · 已读至第 ${item.lastPage} 页")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
internal fun MyPostRow(
    item: LocalPostRecord,
    selecting: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.Top,
    ) {
        if (selecting) Checkbox(checked = checked, onCheckedChange = { onClick() })
        Column(
            Modifier.weight(1f).padding(
                start = if (selecting) 0.dp else 14.dp,
                end = 14.dp,
                top = 12.dp,
                bottom = 12.dp,
            ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (item.resto == 0L) "发串" else "回应",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(6.dp))
                // 只显示 7 位身份编号（1.3.0b）。旧记录里可能存着原始饼干值，
                // 这里再过滤一次 —— 不必为历史数据做迁移，显示层挡住就行。
                CookieChip(item.userHash.displayUserHashOrNull())
                Spacer(Modifier.width(6.dp))
                Text(
                    text = item.forumName.ifBlank { "No.${item.tid}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // 占据剩余宽度，把时间稳稳挤到右边（1.3.0b）：
                    // 版块名很长时原先会把时间顶出可视区。
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = displayTime(item.time),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (item.content.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "→ 前往串 No.${if (item.resto != 0L) item.resto else item.id}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// ---------------------------------------------------------------------------------
// 小工具
// ---------------------------------------------------------------------------------

/** 多选时的选中切换。 */
internal fun toggle(list: MutableList<Long>, key: Long) {
    if (!list.remove(key)) list.add(key)
}

/** 在本段内做一次不区分大小写的包含匹配。字段全为空即视为命中。 */
internal fun matches(query: String, vararg fields: String?): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return fields.any { field ->
        when {
            field.isNullOrBlank() -> false
            field.contains(q, ignoreCase = true) -> true
            else -> htmlToPlainText(field).contains(q, ignoreCase = true)
        }
    }
}

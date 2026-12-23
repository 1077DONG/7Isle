package com.qihaodao.xdnmb.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.ui.common.EmptyBox
import com.qihaodao.xdnmb.ui.common.ErrorBox
import com.qihaodao.xdnmb.ui.common.InlineLoading
import com.qihaodao.xdnmb.ui.common.LoadingBox
import com.qihaodao.xdnmb.ui.common.onDoubleTap
import com.qihaodao.xdnmb.ui.common.rememberCopyToClipboard
import com.qihaodao.xdnmb.ui.components.ThreadCard
import com.qihaodao.xdnmb.ui.vm.ThreadListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 串列表：无限下滑。
 * 不做页码——版块的帖子是无止境的，页码对用户没有意义。
 * 串详情里仍然保留翻页，那边是按页组织的、还要支持跳到第 N 页。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadListScreen(
    title: String,
    state: ThreadListState,
    cdnBase: String?,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenThread: (ThreadDto) -> Unit,
    /** 复制提示要走应用统一的提示通道，所以这里也要一份。 */
    onToast: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    /**
     * 滚动状态由**调用方持有**。
     *
     * 以前这个 `rememberLazyListState()` 写在这里，而进串详情时整个 TabContent
     * 会离开组合、状态被丢掉，回来就从头开始了——也就是「回主页自动跳顶」。
     * 提到 AppRoot（路由之上）持有即可保住位置。
     */
    listState: LazyListState = rememberLazyListState(),
    onPickBoard: (() -> Unit)? = null,
    /** 只有普通版块能发新串；时间线和订阅列表不给这个入口 */
    onCompose: (() -> Unit)? = null,
    /**
     * 时间线里给每条串标出来源版块。为 null 时不标（版块页只有单一来源，标了是废话）。
     */
    boardLabelOf: ((ThreadDto) -> String?)? = null,
    /**
     * 「管理本时间线的来源版块」入口。只有时间线给，为 null 时不显示。
     */
    onManageSources: (() -> Unit)? = null,
    /**
     * 版规入口，只有普通版块给。
     *
     * 需求第 10 条：版规与刷新**排在同一列**，刷新为主要操作（带文字的按钮），
     * 版规为次要（灰调图标，不带文字，也不占整行高度）。
     */
    onOpenRule: (() -> Unit)? = null,
    emptyTitle: String = "这里还没有串",
    emptyHint: String? = null,
    /**
     * 长按卡片的快捷操作（1.2.2a · 6.6）。
     *
     * 为 null 时不给这一项。屏蔽写成回调而不是在这里直接读写仓库：
     * 本页不知道自己属于版块还是时间线，也不该顺手把 toast 通道再拿一份。
     */
    onBlockThread: ((ThreadDto) -> Unit)? = null,
    /**
     * 长按卡片「屏蔽此饼干」（1.2.2b）。
     *
     * 与屏蔽此串的区别：屏蔽的是**发这条串的人**，之后他发的任何串都不再出现。
     * 写成回调而不是在这里直接读写仓库，理由同 [onBlockThread]。
     */
    onBlockCookie: ((ThreadDto) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    /** 长按卡片菜单里的复制：口径统一走这一处 */
    val copy = rememberCopyToClipboard(onToast)

    // 这里以前是「loadedPages 变成 1 就滚到顶」，本意是首屏加载后回顶，
    // 但刷新同样会把 loadedPages 重置成 1 —— 于是一点刷新就被弹回顶上。
    // 现在改成由调用方在**切换版块 / 时间线**时显式回顶，刷新不再动位置。

    // 快到底部就预取下一页
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore, state.endReached) {
        if (shouldLoadMore && !state.endReached) onLoadMore()
    }

    val showBackToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 6 }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // 标题栏
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 4.dp)
                    // 双击标题行空白处 = 回到顶部并刷新（1.2.2a）。
                    // 只认空白处的双击，版块名/版规/刷新这些按钮照旧。
                    .onDoubleTap {
                        refreshAndScrollTop(scope, listState, onRefresh)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onPickBoard != null) {
                    Row(
                        Modifier
                            .weight(1f, fill = false)
                            .clickableRow(onPickBoard)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            Icons.Rounded.ExpandMore,
                            contentDescription = "切换版块",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (onOpenRule != null) {
                    // 次要操作：灰调图标、不写文字，视觉权重明显低于右边的「刷新」
                    IconButton(onClick = onOpenRule, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.MenuBook,
                            contentDescription = "版规",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                if (onManageSources != null) {
                    IconButton(onClick = onManageSources) {
                        Icon(
                            Icons.Rounded.FilterAlt,
                            contentDescription = "管理来源版块",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // 1.3.5b/1.3.6（用户要求）：点「刷新」时回到顶部再拉取。
                //
                // 只对版块/时间线这类列表页生效；串内刷新不动位置，避免看串看到一半被弹走。
                // 顺序必须是**先刷新、等列表重新有内容再滚**：刷新的第一步会把 items 清空，
                // LazyColumn 随之离场，此时 animateScrollToItem(0) 滚不动；
                // 等数据回来时 LazyColumn 又把旧下标还原回去 —— 这就是用户看到的「刷新不回顶」。
                TextButton(onClick = { refreshAndScrollTop(scope, listState, onRefresh) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("刷新")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                state.showInitialLoading -> LoadingBox()

                state.error != null && state.items.isEmpty() ->
                    ErrorBox(state.error, onRetry = onRefresh)

                state.items.isEmpty() -> EmptyBox(emptyTitle, emptyHint)

                else -> PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listState,
                        // 悬浮按钮浮在列表上，会盖住最后几张卡片（2026-10-28 走查）：
                        // 「发串」56dp + 「回到顶部」40dp + 间距 10dp + 外边距 18dp ≈ 124dp，
                        // 留 132dp 兜住两者都在的情形。这一项只影响滚到底时的观感，
                        // 不够的话最后一条就要被挡住半行。
                        contentPadding = PaddingValues(bottom = if (onCompose != null) 132.dp else 24.dp),
                    ) {
                        items(state.items, key = { it.id }) { thread ->
                            ThreadCard(
                                thread = thread,
                                cdnBase = cdnBase,
                                onClick = { onOpenThread(thread) },
                                onCopy = copy,
                                boardLabel = boardLabelOf?.invoke(thread),
                                extraActions = buildList {
                                    if (onBlockThread != null) add("屏蔽此串" to { onBlockThread(thread) })
                                    // 没有 userHash 的内容（真匿名）没有可屏蔽的身份，不给这一项
                                    if (onBlockCookie != null && !thread.userHash.isNullOrBlank()) {
                                        add("屏蔽此饼干" to { onBlockCookie(thread) })
                                    }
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
                                    state.endReached -> Row(
                                        Modifier.padding(vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            "已到最后一页",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                    else -> TextButton(onClick = onLoadMore) { Text("载入更多") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 看串是这个 App 的主线，所以发串入口就放在这里；
        // 回到顶部是辅助操作，缩成小按钮并排在它上面。
        Column(
            Modifier.align(Alignment.BottomEnd).padding(18.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedVisibility(visible = showBackToTop, enter = fadeIn(), exit = fadeOut()) {
                SmallFloatingActionButton(
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "回到顶部")
                }
            }
            if (onCompose != null) {
                ExtendedFloatingActionButton(
                    onClick = onCompose,
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    text = { Text("发串") },
                )
            }
        }
    }
}

/**
 * 「刷新并回到顶部」（1.3.6）。
 *
 * 顺序有讲究：刷新的第一步会清空 `items`，LazyColumn 随即离场，此时 `animateScrollToItem(0)`
 * 是空转；等数据回来，LazyColumn 又把刷新前的下标还原回去 —— 用户看到的就是「刷新不回顶」。
 * 所以：先发起刷新，**等列表重新有内容**再滚回第 0 项。
 */
private fun refreshAndScrollTop(
    scope: CoroutineScope,
    listState: LazyListState,
    onRefresh: () -> Unit,
) {
    onRefresh()
    scope.launch {
        // 加超时：刷新失败时列表会一直是空，这个协程否则会一直挂着等人喂数据
        val ready = withTimeoutOrNull(REFRESH_SCROLL_TIMEOUT_MS) {
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
        } ?: return@launch
        if (ready > 0) listState.animateScrollToItem(0)
    }
}

/** 等列表重新有内容的上限：超时就不回顶了，总比挂一个协程强。 */
private const val REFRESH_SCROLL_TIMEOUT_MS = 10_000L
private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

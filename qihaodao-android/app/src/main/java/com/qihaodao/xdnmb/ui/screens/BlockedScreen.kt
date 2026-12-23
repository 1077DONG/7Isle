package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.BlockedBoard
import com.qihaodao.xdnmb.data.model.BlockedCookie
import com.qihaodao.xdnmb.data.model.BlockedThread
import com.qihaodao.xdnmb.data.store.BlockStore
import com.qihaodao.xdnmb.ui.common.AppCard
import kotlinx.coroutines.launch

/**
 * 屏蔽管理。
 *
 * 两种屏蔽的**作用范围不一样**，界面上也要分开摆：
 *
 * - **按来源版块隐藏**：只有**时间线**有这个功能。时间线是多个版块的合成流，
 *   用户可以决定哪些版块的内容不出现在**这条**时间线上，因此名单**按时间线分别保存**。
 *   没有单独设置过的时间线共用一份「默认名单」。
 *   版块页是单一版块，不受这一项影响。
 * - **屏蔽单串**：贯穿所有列表。
 *
 * 屏蔽全部只作用在本机：被屏蔽的内容不会出现在列表里，但不会向服务端提交任何东西——
 * 是「我不想看」，不是「让它消失」。
 */
@Composable
fun BlockedScreen(
    container: AppContainer,
    timelineNameOf: (Long) -> String?,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val scopes by container.blocks.blockedBoardsFlow
        .collectAsStateWithLifecycle(emptyMap<String, List<BlockedBoard>>())
    val threads by container.blocks.blockedThreadsFlow.collectAsStateWithLifecycle(emptyList())
    val cookies by container.blocks.blockedCookiesFlow.collectAsStateWithLifecycle(emptyList())

    val defaultBoards = BlockStore.defaultBoards(scopes)
    val ownTimelineIds = remember(scopes, timelineNameOf) {
        scopes.keys
            .filter { it != BlockStore.DEFAULT_SCOPE }
            .mapNotNull { it.toLongOrNull() }
            .sortedBy { timelineNameOf(it).orEmpty() }
    }
    val boardTotal = scopes.values.flatten().map { it.id }.toSet().size

    var confirm by remember { mutableStateOf<Confirm?>(null) }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "屏蔽管理",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("关闭") }
        }

        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
            // ------------------------------------------------ 时间线的来源版块
            item {
                SectionLabel("时间线：来源版块（$boardTotal）")
                Spacer(Modifier.height(4.dp))
                Text(
                    "时间线由多个版块汇聚而成，名单按时间线分别保存——在一条时间线上隐藏某个版块，" +
                        "不影响其他时间线，也不影响版块页本身。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
            }

            item {
                ScopeCard(
                    title = "默认名单",
                    subtitle = "适用于未单独设置过的时间线",
                    boards = defaultBoards,
                    onUnblock = { board ->
                        scope.launch {
                            container.blocks.unblockBoard(null, board.id)
                            onToast("已在默认名单中解除对「${board.name}」的屏蔽")
                        }
                    },
                    onClearAll = { confirm = Confirm.ClearDefault },
                    onResetDefault = null,
                )
            }

            items(ownTimelineIds, key = { "tl-$it" }) { id ->
                val name = timelineNameOf(id).orEmpty()
                ScopeCard(
                    title = name.ifBlank { "时间线 $id" },
                    subtitle = "仅在这条时间线上生效",
                    boards = BlockStore.effectiveBoards(scopes, id),
                    onUnblock = { board ->
                        scope.launch {
                            container.blocks.unblockBoard(id, board.id)
                            onToast("已解除对「${board.name}」的屏蔽")
                        }
                    },
                    onClearAll = { confirm = Confirm.ClearScope(id, name.ifBlank { "时间线 $id" }) },
                    onResetDefault = { confirm = Confirm.ResetScope(id, name.ifBlank { "时间线 $id" }) },
                )
            }

            if (ownTimelineIds.isEmpty() && defaultBoards.isEmpty()) {
                item {
                    HintRow("还没有按来源版块屏蔽任何内容")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "入口在时间线页顶部的筛子图标里：「管理本时间线的来源版块」。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }

            // ------------------------------------------------ 串
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionLabel("已屏蔽的串（${threads.size}）")
                    Spacer(Modifier.weight(1f))
                    if (threads.isNotEmpty()) {
                        TextButton(onClick = { confirm = Confirm.ClearThreads }) { Text("全部解除") }
                    }
                }
                Text(
                    "单条串的屏蔽贯穿所有列表，与时间线无关。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
            if (threads.isEmpty()) {
                item { HintRow("还没有屏蔽任何串") }
            } else {
                items(threads, key = { "t-${it.tid}" }) { thread ->
                    BlockedThreadRow(
                        thread = thread,
                        onUnblock = {
                            scope.launch {
                                container.blocks.unblockThread(thread.tid)
                                onToast("已解除对 No.${thread.tid} 的屏蔽")
                            }
                        },
                    )
                }
            }

            // ------------------------------------------------ 饼干
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionLabel("已屏蔽的饼干（${cookies.size}）")
                    Spacer(Modifier.weight(1f))
                    if (cookies.isNotEmpty()) {
                        TextButton(onClick = { confirm = Confirm.ClearCookies }) { Text("全部解除") }
                    }
                }
                Text(
                    "屏蔽的是这块饼干代表的人：由它发布的串不再出现在列表里，它发的回应也不再显示。" +
                        "「我的发言」与「浏览历史」不受影响。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
            if (cookies.isEmpty()) {
                item { HintRow("还没有屏蔽任何饼干") }
            } else {
                items(cookies, key = { "c-${it.userHash}" }) { cookie ->
                    BlockedCookieRow(
                        cookie = cookie,
                        onUnblock = {
                            scope.launch {
                                container.blocks.unblockCookie(cookie.userHash)
                                onToast("已解除对「${cookie.name.ifBlank { "这块饼干" }}」的屏蔽")
                            }
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(40.dp)) }
        }
    }

    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(action.title()) },
            text = { Text(action.message()) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (action) {
                            Confirm.ClearDefault -> {
                                container.blocks.clearBoards(null)
                                onToast("默认名单已全部解除")
                            }
                            is Confirm.ClearScope -> {
                                container.blocks.clearBoards(action.id)
                                onToast("「${action.name}」的来源版块已全部解除")
                            }
                            is Confirm.ResetScope -> {
                                container.blocks.resetBoardsToDefault(action.id)
                                onToast("「${action.name}」已改回使用默认名单")
                            }
                            Confirm.ClearThreads -> {
                                container.blocks.clearThreads()
                                onToast("已全部解除")
                            }
                            Confirm.ClearCookies -> {
                                container.blocks.clearCookies()
                                onToast("已全部解除")
                            }
                        }
                    }
                    confirm = null
                }) { Text(if (action is Confirm.ResetScope) "改用默认" else "解除") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text("取消") }
            },
        )
    }
}

private sealed interface Confirm {
    object ClearDefault : Confirm
    data class ClearScope(val id: Long, val name: String) : Confirm
    data class ResetScope(val id: Long, val name: String) : Confirm
    object ClearThreads : Confirm
    object ClearCookies : Confirm
}

private fun Confirm.title(): String = when (this) {
    Confirm.ClearDefault -> "清空默认名单"
    is Confirm.ClearScope -> "清空「$name」的来源版块名单"
    is Confirm.ResetScope -> "「$name」改用默认名单"
    Confirm.ClearThreads -> "解除全部串屏蔽"
    Confirm.ClearCookies -> "解除全部饼干屏蔽"
}

private fun Confirm.message(): String = when (this) {
    Confirm.ClearDefault -> "清空后，未单独设置过的时间线将不再隐藏任何来源版块。"
    is Confirm.ClearScope -> "清空后，这条时间线将不再隐藏任何来源版块；其他时间线不受影响。"
    is Confirm.ResetScope -> "这条时间线的单独设置会被丢弃，改回沿用默认名单。"
    Confirm.ClearThreads -> "解除后，这些串会重新出现在列表里。"
    Confirm.ClearCookies -> "解除后，之前隐藏的饼干发布的内容会重新出现在列表里。"
}

/**
 * 一份版块名单卡片。「默认名单」与「某条时间线的专属名单」结构相同，
 * 只有能不能「改用默认」的区别。
 */
@Composable
private fun ScopeCard(
    title: String,
    subtitle: String,
    boards: List<BlockedBoard>,
    onUnblock: (BlockedBoard) -> Unit,
    onClearAll: () -> Unit,
    onResetDefault: (() -> Unit)?,
) {
    AppCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (boards.isEmpty()) "$subtitle · 当前没有隐藏任何版块" else subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (boards.isNotEmpty()) {
                    TextButton(onClick = onClearAll) { Text("全部解除") }
                }
                if (onResetDefault != null) {
                    TextButton(onClick = onResetDefault) { Text("改用默认") }
                }
            }

            boards.forEach { board ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        board.name.ifBlank { "版块 ${board.id}" },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = { onUnblock(board) }) { Text("解除") }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun HintRow(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/**
 * 一条被屏蔽的饼干（1.2.2b）。
 *
 * 只显示名字与掩码后的饼干码：完整口令没必要在屏蔽页再铺一遍。
 */
@Composable
private fun BlockedCookieRow(cookie: BlockedCookie, onUnblock: () -> Unit) {
    AppCard(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    cookie.name.ifBlank { "未命名饼干" },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = maskCookie(cookie.userHash),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onUnblock) { Text("解除") }
        }
    }
}

private fun maskCookie(value: String): String =
    if (value.length <= 18) value else value.take(12) + "…" + value.takeLast(4)

@Composable
private fun BlockedThreadRow(thread: BlockedThread, onUnblock: () -> Unit) {
    AppCard(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    thread.title.ifBlank { "No.${thread.tid}" },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (thread.preview.isNotBlank()) {
                        "No.${thread.tid} · ${thread.preview}"
                    } else {
                        "No.${thread.tid}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onUnblock) { Text("解除") }
        }
    }
}

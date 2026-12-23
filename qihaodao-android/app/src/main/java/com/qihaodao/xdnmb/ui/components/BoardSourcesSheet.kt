package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.data.model.BlockedBoard

/**
 * 「管理本时间线的来源版块」。
 *
 * 这里回答的是用户提出的那个问题：某条时间线是多个版块的合成流，
 * 而他想自己决定**哪些版块的帖子不要出现在这条时间线上**。
 * 所以名单归属于时间线，不在版块页上做这件事。
 *
 * 一个站点限制必须写在界面上：站点**没有**「某条时间线包含哪些版块」的接口，
 * 候选清单只能从已加载到的串里归纳（见 `BlockStore.rememberSourceBoards`），
 * 再加上已屏蔽但当前没出现的版块——否则屏蔽了就没法取消。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardSourcesSheet(
    timelineName: String,
    candidates: List<BlockedBoard>,
    blockedIds: Set<Long>,
    /** 这条时间线尚未单独设置过，正在沿用默认名单。 */
    inheritsDefault: Boolean,
    onToggle: (BlockedBoard, Boolean) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Text(
                "「$timelineName」的来源版块",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "时间线由多个版块汇聚而成。在此勾选的版块，其内容将不再出现在这条时间线上；" +
                    "名单按时间线分别保存，不影响其他时间线，也不影响版块页本身。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (inheritsDefault && blockedIds.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "当前沿用默认名单。在此处作出改动后，这条时间线将启用自己的一份名单。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (candidates.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("还没有可选的来源版块", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "站点没有「某条时间线包含哪些版块」的接口，候选只能从已加载到的串里归纳。" +
                                "先浏览一会儿这条时间线，出现过的版块会自动收录到这里。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 400.dp)) {
                    items(candidates, key = { it.id }) { board ->
                        val blocked = board.id in blockedIds
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(board, !blocked) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = blocked,
                                onCheckedChange = { onToggle(board, it) },
                            )
                            Spacer(Modifier.width(4.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    board.name.ifBlank { "版块 ${board.id}" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "No.${board.id}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClearAll, enabled = blockedIds.isNotEmpty()) {
                    Text("全部解除")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("完成") }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

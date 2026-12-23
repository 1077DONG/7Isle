package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.data.model.FavoriteBoard
import com.qihaodao.xdnmb.data.model.ForumBoard
import com.qihaodao.xdnmb.data.model.ForumGroup
import com.qihaodao.xdnmb.data.model.TimelineDto
import com.qihaodao.xdnmb.ui.common.LoadingBox

/**
 * 版块选择器。
 *
 * 版块有几十个，所以做了三件事让「找到常去的版」变快：
 * 1. 收藏的版块置顶，可一键收藏/取消
 * 2. 分组可折叠，默认只展开收藏所在的分组
 * 3. 不显示「串数」——那个数字对选版块没有帮助，只是噪音
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BoardPickerSheet(
    groups: List<ForumGroup>,
    timelines: List<TimelineDto>,
    favorites: List<FavoriteBoard>,
    loading: Boolean,
    /** 拉列表失败的原因（1.3.8）：为 null 表示没失败。 */
    error: String? = null,
    /** 失败后的重试（1.3.8）：板块列表拉不到时不再只能大退重进。 */
    onRetry: (() -> Unit)? = null,
    currentForumId: Long?,
    currentTimelineId: Long?,
    onPickForum: (ForumBoard) -> Unit,
    onPickTimeline: (TimelineDto) -> Unit,
    onToggleFavorite: (FavoriteBoard) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }

    // 默认展开「有收藏版块」的分组，其余折叠，避免一屏塞几十行
    val initialExpanded = remember(groups, favorites) {
        val containing = groups
            .filter { g -> g.forums.any { it.id.toLongOrNull() in favoriteIds } }
            .map { it.id }
        (if (containing.isEmpty()) groups.take(1).map { it.id } else containing).toSet()
    }
    var expandedGroups by rememberSaveable { mutableStateOf(initialExpanded) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                "选择版块",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))

            // 失败态（1.3.8）：断网时以前只剩收藏、且没有任何提示与重试，只能退出重进
            if (!loading && error != null && groups.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    Text(
                        "板块列表没有加载出来，可能是网络或服务器暂时没有响应。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "已收藏的版块仍然可以正常使用。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    if (onRetry != null) {
                        TextButton(onClick = onRetry) { Text("重试") }
                    }
                }
            }
            if (loading && groups.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(220.dp)) { LoadingBox() }
                return@Column
            }

            LazyColumn(Modifier.fillMaxWidth()) {
                if (favorites.isNotEmpty()) {
                    item(key = "fav") {
                        GroupTitle("常访问的版块")
                        FlowRow(
                            Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            favorites.forEach { fav ->
                                BoardChip(
                                    text = fav.name,
                                    selected = currentTimelineId == null && currentForumId == fav.id,
                                    onClick = {
                                        onPickForum(
                                            ForumBoard(id = fav.id.toString(), name = fav.name)
                                        )
                                    },
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                if (timelines.isNotEmpty()) {
                    item(key = "timeline") {
                        GroupTitle("时间线")
                        FlowRow(
                            Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            timelines.forEach { tl ->
                                BoardChip(
                                    text = tl.title,
                                    selected = currentTimelineId == tl.id,
                                    onClick = { onPickTimeline(tl) },
                                )
                            }
                        }
                    }
                }

                groups.forEach { group ->
                    val expanded = group.id in expandedGroups
                    item(key = "g-${group.id}") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedGroups = if (expanded) {
                                        expandedGroups - group.id
                                    } else {
                                        expandedGroups + group.id
                                    }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                group.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess
                                else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }

                    if (expanded) {
                        val boards = group.forums.filter { it.id != "-1" }
                        items(boards, key = { "b-${group.id}-${it.id}" }) { board ->
                            val id = board.id.toLongOrNull() ?: return@items
                            val isFav = id in favoriteIds
                            val isCurrent = currentTimelineId == null && currentForumId == id
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { onPickForum(board) }
                                    .padding(start = 10.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = board.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold
                                    else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = {
                                    onToggleFavorite(FavoriteBoard(id, board.displayName))
                                }) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star
                                        else Icons.Rounded.StarBorder,
                                        contentDescription = if (isFav) "取消收藏" else "收藏此版块",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (isFav) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(28.dp)) }
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧小竖条，让分组的起止一眼看得出来
        Box(
            Modifier
                .size(width = 3.dp, height = 14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun BoardChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

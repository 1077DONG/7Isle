package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.net.ForumRule
import com.qihaodao.xdnmb.ui.common.openInBrowser
import com.qihaodao.xdnmb.ui.content.LinkAction
import com.qihaodao.xdnmb.ui.content.parsePostContent
import com.qihaodao.xdnmb.ui.theme.LocalAppColors

/**
 * 版块里那个「版规」入口，做得很轻，不跟主操作抢位置。
 */
@Composable
fun BoardRuleEntry(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
            Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("版规", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * 版规弹窗。
 *
 * 版规不在 Api 里，是版块网页上 `h-forum-header` 那一段，所以进来现取一次；
 * 取不到时给出总版规串号作为兜底，不让用户空手而归。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardRuleSheet(
    container: AppContainer,
    forumName: String,
    onOpenThread: (Long, String, Long, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var rule by remember(forumName) { mutableStateOf<ForumRule?>(null) }
    var loading by remember(forumName) { mutableStateOf(true) }

    LaunchedEffect(forumName) {
        rule = container.api.getForumRule(forumName)
        loading = false
    }

    val html = rule?.html
    val needsCookie = rule?.needsCookie == true

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                "「$forumName」的版规",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
        }

        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 460.dp)
                .padding(horizontal = 16.dp),
        ) {
            when {
                loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "正在读取版规…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }

                html.isNullOrBlank() -> Column {
                    Text(
                        if (needsCookie) {
                            "这个版块需要先领取饼干才能查看，当前用的饼干没有访问权限。" +
                                "可以在「我的 → 饼干管理」换一块有权限的饼干再打开。"
                        } else {
                            "没能取到本版版规，可能本版没有单独写，也可能站点暂时不通。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "无论如何，全岛总版规对所有版块都适用：",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = {
                        onDismiss()
                        onOpenThread(50000001L, "【全岛总版规】", 0L, "")
                    }) { Text("打开全岛总版规（No.50000001）") }
                }

                else -> {
                    // 取一个局部值再判空：上面两个分支已经排除 null/blank，
                    // 但用 !! 会让"以后调整分支顺序"变成崩溃
                    val body = html.orEmpty()
                    val appColors = LocalAppColors.current
                    val parsed = remember(body, appColors.link, appColors.quote) {
                        parsePostContent(body, linkColor = appColors.link, quoteColor = appColors.quote)
                    }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        RichText(
                            parsed = parsed,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            onAction = { action ->
                                when (action) {
                                    // 版规里若有 >>No.xxxx，指向的是总版规串里的某楼，
                                    // 这个弹窗没有串上下文，解析不了，索性不响应
                                    is LinkAction.Ref -> Unit
                                    is LinkAction.OpenThread ->
                                        onOpenThread(action.tid, "", 0L, "")
                                    // 裸号码同理：没有串上下文可判定，按串号打开试试
                                    is LinkAction.OpenPostNo ->
                                        onOpenThread(action.no, "", 0L, "")
                                    is LinkAction.OpenUrl -> openInBrowser(context, action.url)
                                }
                            },
                        )
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = {
                            onDismiss()
                            onOpenThread(50000001L, "【全岛总版规】", 0L, "")
                        }) { Text("全岛总版规（No.50000001）") }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

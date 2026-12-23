package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_BODY
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_CONTINUE
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_COPY
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_DISCARD
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_KEEP
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_TITLE

/**
 * 回应退出确认（下一版本 #7.3）：**短回应面板与带图 / 长文回复共用这一个弹窗**。
 *
 * 四个动作与长回复既有语义一致：继续写 / 复制内容（复制后留在编辑器）/
 * 收起（保留草稿并退出）/ 不保留（丢弃正文草稿并退出）。
 * 文案取自同一组常量，避免两个入口各写各的又走偏。
 *
 * 放到独立文件而不是 ReplySheet.kt 里，是为了让 EditorScreen 也能直接用；
 * 弹窗在各自的界面层内弹出（不依赖外层 Snackbar），短回应在 ModalBottomSheet 上也看得见。
 */
@Composable
fun ReplyExitDialog(
    onDismissRequest: () -> Unit,
    /** 继续写：留在编辑器，仅关闭弹窗。 */
    onContinue: () -> Unit,
    /** 复制内容：由调用方写剪贴板并提示；**不**关闭编辑器、不改草稿。 */
    onCopy: () -> Unit,
    /** 收起：保留草稿与引用撤销状态，关闭编辑器 / 回应面板。 */
    onKeepDraft: () -> Unit,
    /** 不保留：清空正文与引用撤销状态后关闭编辑器 / 回应面板。 */
    onDiscard: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(REPLY_EXIT_TITLE) },
        text = {
            Text(
                text = REPLY_EXIT_BODY,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onContinue) { Text(REPLY_EXIT_CONTINUE) }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCopy) { Text(REPLY_EXIT_COPY) }
                TextButton(onClick = onKeepDraft) { Text(REPLY_EXIT_KEEP) }
                TextButton(onClick = onDiscard) { Text(REPLY_EXIT_DISCARD) }
            }
        },
    )
}

package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.ui.common.Report

/**
 * 举报弹窗（1.3.2）。
 *
 * 岛上没有举报接口：提交等于在「值班室」发一个新主题，正文是**被举报楼层的引用**
 * 加一段理由。所以这里要把这件事说清楚——用户按下的不是一个本地开关，
 * 而是以他自己的饼干公开留下一帖。
 *
 * 理由可以留空（用户要求「没有原因也还可以接受」）。
 */
@Composable
fun ReportDialog(
    /** 被举报的楼层号，只用于展示与正文里的引用。 */
    postId: Long,
    /**
     * 被举报内容的开头几个字。
     *
     * 举报是一次**不可撤销的公开**留帖，弹窗里得让人看清报的是哪一楼，
     * 否则误触之后只能再去值班室认错。取不到正文时传 null。
     */
    preview: String? = null,
    /** 提交中：按钮禁用，避免重复提交（每次提交都是一个真实主题）。 */
    busy: Boolean,
    /** 提交失败的原因（服务端原文优先）。 */
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var reason by remember(postId) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("举报 No.$postId") },
        text = {
            Column {
                Text(
                    "提交后会在「${Report.BOARD_NAME}」版块发布一个新主题，" +
                        "正文引用被举报的楼层并附上理由，由管理员查看处理。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                if (!preview.isNullOrBlank()) {
                    Text(
                        "被举报内容：$preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = reason,
                    // 超长一律截断，而不是「拒绝这次输入」——粘贴一大段时后者会让输入框毫无反应
                    onValueChange = { reason = it.take(Report.MAX_REASON_CHARS) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("举报理由（可留空）") },
                    placeholder = { Text("例如：与本版主题无关、人身攻击") },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !busy,
                )
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(reason) },
                enabled = !busy,
            ) {
                Text(if (busy) "正在提交…" else "提交举报")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") }
        },
    )
}

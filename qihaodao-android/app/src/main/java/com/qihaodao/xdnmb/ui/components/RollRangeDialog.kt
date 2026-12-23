package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.ui.content.IslandText

/**
 * 骰子自定范围的对话框。
 *
 * 发新串页与回应面板共用这一份（1.3.4 合并）：原先两边各有一份**逐字相同**的私有实现，
 * 1.3.1 起一直是这样，改一处必然会漏另一处。
 *
 * 数域：**允许负数与 0**（用户 2026-10-27 需求），且**不限大小**（1.3.4b）。
 * 服务端的标记格式是 `[最小,最大]`，客户端只负责把范围写对，投掷仍然交给服务端。
 * 原先有一道 `±1000000` 的自我限制，用户实测服务端接受更大的数，于是整道拿掉。
 */
@Composable
fun RollRangeDialog(
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit,
) {
    var minText by remember { mutableStateOf("1") }
    var maxText by remember { mutableStateOf("100") }
    val min = minText.toLongOrNull()
    val max = maxText.toLongOrNull()
    val valid = min != null && max != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("骰子（自定范围）") },
        text = {
            Column {
                Text(
                    "填好上下限后，正文里会写入 [最小,最大]。发出后由服务端投掷，" +
                        "结果会补在范围前面。允许负数与 0，不限大小。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = IslandText.sanitizeRollInput(it) },
                        label = { Text("最小") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = IslandText.sanitizeRollInput(it) },
                        label = { Text("最大") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                Spacer(Modifier.height(6.dp))
                // 只有「填了东西但解析不出来」才提示：空着或只填一个负号属于没写完，
                // 按钮本来就是灰的，不必报错。
                if ((minText.isNotBlank() && min == null) || (maxText.isNotBlank() && max == null)) {
                    Text(
                        "请填整数（可为负数），不超过 18 位数字。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(min ?: 1L, max ?: 100L) }) { Text("掷") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

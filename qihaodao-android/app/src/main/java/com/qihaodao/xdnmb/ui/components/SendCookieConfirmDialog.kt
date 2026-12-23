package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.data.model.CookieProfile
import com.qihaodao.xdnmb.ui.common.SendCookieAsk

/**
 * 发送前确认用哪块饼干（#2）。
 *
 * 这是「发送前询问」的**唯一**弹层：点选项只是选中（不会像旧选择器那样点一下就关闭并发出去），
 * 必须再按「用这块发送」才真正发送；「取消」、返回键、点外部都只是取消，不发请求、
 * 不动草稿与「上次发帖使用」。
 *
 * 短回应本身是 `ModalBottomSheet`，旧实现再往里套一层 `ModalBottomSheet` 容易被裁剪、
 * 返回键层级也乱；这里改用独立 `AlertDialog`（同一界面层，盖在面板之上），
 * 与短回应面板里已有的错误弹窗 / 退出确认同一套做法。
 *
 * 选项只展示饼干名：不在发送确认弹层里暴露备注或任何形式的饼干值。
 */
@Composable
fun SendCookieConfirmDialog(
    ask: SendCookieAsk,
    /** 正在按当前列表重新解析 / 已进入发送：防重复点击。 */
    busy: Boolean,
    onSelect: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val selected = ask.cookies.firstOrNull { it.id == ask.selectedId }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("发送前选择饼干") },
        text = {
            Column {
                Text(
                    "只影响这一次发送，不会改变浏览时使用的饼干。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Column(
                    // 饼干最多几块，但大字号 / 矮屏仍可能放不下：给个上限并在内部滚动，避免被裁。
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (ask.cookies.isEmpty()) {
                        Text(
                            "还没有可用的饼干。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        ask.cookies.forEach { cookie ->
                            CookieChoiceRow(
                                cookie = cookie,
                                selected = cookie.id == ask.selectedId,
                                enabled = !busy,
                                onClick = { onSelect(cookie.id) },
                            )
                        }
                    }
                }
                ask.notice?.let { notice ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                // 选中的那块必须仍在当前列表里；失效时清掉选择并提示，绝不能照发旧引用。
                enabled = selected != null && !busy,
            ) { Text(if (busy) "发送中…" else "用这块发送") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") }
        },
    )
}

@Composable
private fun CookieChoiceRow(
    cookie: CookieProfile,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val background =
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Cookie,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = cookie.name.ifBlank { "未命名饼干" },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.Check,
                contentDescription = "已选",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

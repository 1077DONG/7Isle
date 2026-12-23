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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.net.NmbException
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.PostNoTarget
import com.qihaodao.xdnmb.ui.common.resolvePostNo
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import kotlinx.coroutines.launch

/**
 * 按串号打开。
 *
 * 岛上的帖号（No.xxxxx）全局唯一，但**不一定是个串**——回应也有自己的号码。
 * 分辨方式与判定入口见 [resolvePostNo]；本页只负责「输入 → 判定 → 呈现」。
 */
@Composable
fun LookupThreadScreen(
    container: AppContainer,
    onOpenThread: (tid: Long, title: String, forumId: Long, forumName: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    /** 查到的是「某串里的一条回应」（而不是串首）时，把那条回应摆在这里 */
    var foundReply by remember { mutableStateOf<PostDto?>(null) }
    /** 剪贴板里读到了号码 —— 只是告知，不替用户按下「打开」 */
    var fromClipboard by remember { mutableStateOf(false) }

    /**
     * 从剪贴板里抠一个号码填进来（6.4）。
     *
     * 拿到串号最常见的方式就是复制别人的分享内容，让用户再手动敲一遍没道理。
     * 只在输入框为空时填，且**不自动发起查询**：填进来只是省一步粘贴，
     * 打开与否仍由用户决定。Android 12 起应用不在前台时读不到剪贴板，
     * 读失败就静默略过，不进这个功能也照常能用。
     */
    LaunchedEffect(Unit) {
        if (input.isNotBlank()) return@LaunchedEffect
        val raw = runCatching { clipboard.getText()?.text }.getOrNull().orEmpty()
        val tid = extractTrailingNumber(raw) ?: return@LaunchedEffect
        input = tid.toString()
        fromClipboard = true
    }

    fun lookup() {
        val tid = extractTrailingNumber(input)
        if (tid == null) {
            message = "请输入串号，例如 52752005"
            return
        }
        if (busy) return
        busy = true
        message = null
        foundReply = null
        scope.launch {
            try {
                when (val target = container.api.resolvePostNo(tid)) {
                    is PostNoTarget.Thread -> {
                        val ref = target.post
                        val title = ref.title?.takeIf { it.isNotBlank() } ?: "No.$tid"
                        onOpenThread(tid, title, ref.fid ?: 0L, "")
                    }
                    is PostNoTarget.Reply -> foundReply = target.post
                    PostNoTarget.NotFound -> message = "未找到 No.$tid，可能已被删除"
                }
            } catch (t: Throwable) {
                message = (t as? NmbException)?.userMessage ?: "查询失败，请稍后重试"
            } finally {
                busy = false
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "按串号打开",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onBack) { Text("关闭") }
        }

        Column(Modifier.padding(horizontal = 14.dp)) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "输入帖号即可查询。串首会直接打开；若该号码是某串里的一条回应，" +
                            "则展示它的内容。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            fromClipboard = false
                        },
                        label = { Text("串号") },
                        placeholder = { Text("例如 50000001") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    if (fromClipboard) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "已从剪贴板读入该号码，可直接打开。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    message?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { lookup() },
                        enabled = !busy && input.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        } else {
                            androidx.compose.material3.Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("打开")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            foundReply?.let { reply ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "No.${reply.id} 是一条回应",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "该号码是某串里的一条回应，不是帖子本身，无法作为帖子打开；" +
                                "以下为它的内容。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            htmlToPlainText(reply.content.orEmpty()).ifBlank { "（这条没有正文）" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            Text(
                "提示：全岛总版规为 No.50000001，X岛使用指南为 No.50577215。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/**
 * 从用户输入里抠出号码。
 *
 * 用户常常直接粘贴一整段分享内容（可能带 `No.` 前缀、带链接、还带标题），
 * 与其要求他手动删干净，不如取**最后一个**较长的数字段——分享文案的惯例是
 * 号码放最后。取不到就返回 null，由界面提示格式。
 */
private fun extractTrailingNumber(raw: String): Long? =
    Regex("(\\d{3,})").findAll(raw.trim()).map { it.groupValues[1] }.lastOrNull()?.toLongOrNull()

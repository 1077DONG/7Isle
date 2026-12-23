package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_COPIED_TOAST
import com.qihaodao.xdnmb.ui.common.QuoteUndo
import com.qihaodao.xdnmb.ui.common.ReplyExitAction
import com.qihaodao.xdnmb.ui.common.ReplyExitResult
import com.qihaodao.xdnmb.ui.common.insertAtCursor
import com.qihaodao.xdnmb.ui.common.replyExitNeedsConfirm
import com.qihaodao.xdnmb.ui.common.stillValid
import com.qihaodao.xdnmb.ui.content.IslandText
import kotlinx.coroutines.launch

/**
 * 回应面板。平时收起来，点「回应」按钮才出来，让串本身占满屏幕。
 *
 * 颜文字与骰子均取自网页版回复表单的官方清单，没有自行添加。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplySheet(
    threadTitle: String,
    text: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    /** 标题。网页版回复表单本来就有这一栏（1.2.1b），与名字一样默认收起。 */
    title: String,
    onTitleChange: (String) -> Unit,
    sending: Boolean,
    /**
     * 上一次发送失败的原因（含服务端原文）。就地显示、不自动消失，
     * 直到下一次点「发布」——toast 一闪而过，用户常常看不到失败原因。
     */
    sendError: String?,
    /** 「发送前选择饼干」关闭时显示旧的内联选择；开启时不传、由确认弹层统一选择。 */
    cookieLabel: String? = null,
    onOpenCookiePicker: (() -> Unit)? = null,
    /** 用户关闭错误弹窗：同步清掉按 tid 共享的错误文字（失败待重试仍保留）。 */
    onErrorDismissed: (() -> Unit)? = null,
    onSend: () -> Unit,
    /**
     * 错误弹窗里的「重试」：沿用这次已经确认的饼干，不再重新询问（#2）。
     * 失败未解决时主动再按「发布」也走同一条沿用路径；只有内容已改才会重新按设置决定。
     */
    onRetrySend: () -> Unit = onSend,
    onOpenFullEditor: () -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
    /**
     * 当前有效的引用撤销状态（下一版本 #7.2）。null，或正文已被改过（[stillValid] 为 false）
     * 时不显示撤销条；短回应与长文编辑器共用同一份草稿状态，切换入口不丢。
     */
    quoteUndo: QuoteUndo?,
    onUndoQuote: () -> Unit,
    /**
     * 退出确认动作（#7.3）：由调用方套用共享的纯状态模型并返回结果
     * （短回应与带图 / 长文回复走同一个 `ReplyDraftStore.applyReplyExit`）。
     * 界面只照结果关闭 / 复制 / 退出，草稿的清空已在状态层完成。
     */
    onReplyExit: (ReplyExitAction) -> ReplyExitResult,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var showRangeDialog by remember { mutableStateOf(false) }
    var showKaomoji by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    /**
     * 发送失败也弹一次窗（1.2.2b）。
     *
     * 面板里那行红字保留，但它随键盘上移、有时落到屏幕外，用户容易以为没点上。
     * 弹窗只负责「打断一次」，关掉之后仍能对着红字逐字核对服务端原文。
     */
    var errorDialog by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sendError) {
        if (!sendError.isNullOrBlank()) errorDialog = sendError
    }
    // 岛上以匿名为主，填名字不是主要功能（需求第 17 条）：平常收起，需要时才展开
    var nameExpanded by remember { mutableStateOf(false) }
    // 标题同理：绝大多数回应不写标题，但站点支持（网页版回复表单就有），
    // 所以给入口而不占版面（1.2.1b）。
    var titleExpanded by remember { mutableStateOf(false) }

    /**
     * 插到**光标处**，而不是一律追加到末尾；插完光标跟到内容后面。
     * [cursorBack] 用于防剧透，把光标留在 `[h]` 与 `[/h]` 中间。
     */
    fun insert(fragment: String, cursorBack: Int = 0) {
        onTextChange(text.insertAtCursor(fragment, cursorBack))
    }

    /**
     * 面板收起前拦一下（用户要求这个入口也要弹）。
     *
     * 内容是存草稿的，所以文案不能说「会丢失」——只说已经存下来了，
     * 同时给一个「复制内容」让用户能带走。点「继续写」要把面板放回来，
     * 因为下滑手势已经把它藏起来了。
     */
    fun tryDismiss() {
        // 空正文退出不弹；发送中不拦（与长回复编辑器同一套规则，见 replyExitNeedsConfirm）
        if (replyExitNeedsConfirm(text.text, hasImage = false, submitting = sending)) {
            showExitDialog = true
            scope.launch { sheetState.show() }
        } else {
            onDismiss()
        }
    }

    /**
     * 执行退出确认里的四动作之一（#7.3）：继续写 / 复制内容（留下）/ 收起 / 不保留。
     * 结果完全由 [onReplyExit]（共享纯状态模型）给出，这里只负责剪贴板、提示与界面关闭。
     */
    fun applyExit(action: ReplyExitAction) {
        val result = onReplyExit(action)
        showExitDialog = result.dialogOpen
        result.copiedText?.let { copied ->
            clipboard.setText(AnnotatedString(copied))
            onToast(REPLY_EXIT_COPIED_TOAST)
        }
        if (result.closeEditor) onDismiss()
    }

    ModalBottomSheet(onDismissRequest = ::tryDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = threadTitle.ifBlank { "回应" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "草稿：本次运行内保留",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text("输入回应内容…") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 8,
                textStyle = MaterialTheme.typography.bodyMedium,
                shape = RoundedCornerShape(12.dp),
            )

            // 引用撤销条（下一版本 #7.2）：放在回应面板内部，不用外层 Snackbar
            // （ModalBottomSheet 会把它盖住）。只在刚插入引用且正文尚未被改动时出现；
            // 任何输入、删除、粘贴、再次引用都会让旧快照失效，这里随即隐藏。
            val undo = quoteUndo
            if (!sending && undo != null && undo.stillValid(text)) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "已插入引用 No.${undo.quotedId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    TextButton(
                        onClick = onUndoQuote,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) { Text("撤销", style = MaterialTheme.typography.labelMedium) }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedChip(
                    text = "颜文字",
                    icon = { Icon16(Icons.Rounded.EmojiEmotions) },
                    onClick = { showKaomoji = true },
                )
                OutlinedChip(
                    text = "骰子",
                    icon = { Icon16(Icons.Rounded.Casino) },
                    onClick = { insert(IslandText.DEFAULT_ROLL) },
                )
                OutlinedChip(text = "骰子（自定范围）", onClick = { showRangeDialog = true })
                IslandText.RICH.forEach { rich ->
                    OutlinedChip(
                        text = rich.label,
                        onClick = { insert(rich.text, rich.cursorBack) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            // 名字不是主要功能：默认收起，草稿里已有名字或用户主动展开时才显示输入框
            if (nameExpanded || name.isNotBlank()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = { Text("名字（选填）") },
                    trailingIcon = {
                        IconButton(onClick = {
                            onNameChange("")
                            nameExpanded = false
                        }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "清除名字",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    shape = RoundedCornerShape(10.dp),
                )
            } else {
                TextButton(
                    onClick = { nameExpanded = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Icon16(Icons.Rounded.PersonOutline)
                    Spacer(Modifier.width(4.dp))
                    Text("填写名字", style = MaterialTheme.typography.labelMedium)
                }
            }

            // 标题：与名字同样处理，默认收起（1.2.1b）
            if (titleExpanded || title.isNotBlank()) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    placeholder = { Text("标题（选填）") },
                    trailingIcon = {
                        IconButton(onClick = {
                            onTitleChange("")
                            titleExpanded = false
                        }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "清除标题",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    shape = RoundedCornerShape(10.dp),
                )
            } else {
                TextButton(
                    onClick = { titleExpanded = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Icon16(Icons.Rounded.Title)
                    Spacer(Modifier.width(4.dp))
                    Text("填写标题", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(Modifier.height(10.dp))

            // 1.3.21：关闭「发送前选择饼干」时恢复旧的「用 xxx 发出 / 更换」入口；
            // 开启时由确认弹层统一选择，这里不显示。
            if (!cookieLabel.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "用 $cookieLabel 发出",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (onOpenCookiePicker != null) {
                        TextButton(
                            onClick = onOpenCookiePicker,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text("更换", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            // 发送失败的原因就地钉住（用户第 6 条）：尤其是服务端的拒绝原文——
            // 审核、间隔过短这类只有服务端知道，客户端原样转述并说明来源。
            sendError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(8.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenFullEditor) {
                    Icon16(Icons.Rounded.AddPhotoAlternate)
                    Spacer(Modifier.width(4.dp))
                    Text("带图 / 长文")
                }
                Spacer(Modifier.weight(1f))
                if (text.text.isNotBlank()) {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(text.text))
                        },
                        // 给下限：否则「复制」会被压到只剩两个字宽
                        modifier = Modifier.widthIn(min = 56.dp),
                    ) { Text("复制") }
                }
                Button(
                    enabled = !sending && text.text.isNotBlank(),
                    onClick = onSend,
                    // **不参与压缩**（用户截图里的竖条就是它被压成 0 宽的结果）。
                    // 图标 + 「发布」在 320dp 宽下也需要 80dp 上下，给下限兜住。
                    modifier = Modifier.widthIn(min = 84.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    if (sending) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon16(Icons.Rounded.Send)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("发布", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showRangeDialog) {
        RollRangeDialog(
            onDismiss = { showRangeDialog = false },
            onConfirm = { min, max ->
                insert(IslandText.roll(min, max))
                showRangeDialog = false
            },
        )
    }

    if (showKaomoji) {
        KaomojiPicker(
            onPick = {
                insert(it)
                showKaomoji = false
            },
            onDismiss = { showKaomoji = false },
        )
    }

    if (errorDialog != null) {
        AlertDialog(
            onDismissRequest = {
                errorDialog = null
                onErrorDismissed?.invoke()
            },
            title = { Text("回应未发出") },
            text = {
                Text(
                    text = errorDialog.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    errorDialog = null
                    onRetrySend()
                }) { Text("重试") }
            },
            dismissButton = {
                TextButton(onClick = {
                    errorDialog = null
                    onErrorDismissed?.invoke()
                }) { Text("关闭") }
            },
        )
    }

    if (showExitDialog) {
        // 退出确认与长回复编辑器共用同一套四动作语义与文案（#7.3）：
        // 继续写 / 复制内容（复制后留下）/ 收起（保留草稿退出）/ 不保留（丢弃正文退出）。
        ReplyExitDialog(
            onDismissRequest = { showExitDialog = false },
            onContinue = { applyExit(ReplyExitAction.ContinueEditing) },
            onCopy = { applyExit(ReplyExitAction.CopyContent) },
            onKeepDraft = { applyExit(ReplyExitAction.KeepDraft) },
            onDiscard = { applyExit(ReplyExitAction.DiscardDraft) },
        )
    }
}

/** 高级骰子：网页版下拉里的 [n,m]。 */
@Composable
private fun OutlinedChip(
    text: String,
    onClick: () -> Unit,
    icon: (@Composable () -> Unit)? = null,
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.height(34.dp),
    ) {
        icon?.invoke()
        Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun Icon16(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    androidx.compose.material3.Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
}

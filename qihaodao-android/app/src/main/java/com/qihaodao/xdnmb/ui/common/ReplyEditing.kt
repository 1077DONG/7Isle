package com.qihaodao.xdnmb.ui.common

import androidx.compose.ui.text.input.TextFieldValue

/**
 * 一次「引用插入」的撤销快照（下一版本 #7.2）。
 *
 * 只记录**插入前的完整 [TextFieldValue]** 与插入后的正文：
 *  - 撤销时把正文、光标、选区（以及输入法的组合输入区）一并还原，就像没点过引用；
 *  - 这是「撤销这次引用插入」，不是通用文本撤销；
 *  - 只要插入后正文被改过，旧快照就必须立即失效，绝不能用它覆盖用户后来写的字。
 *
 * 纯数据 + 纯函数，状态由 [com.qihaodao.xdnmb.data.store.ReplyDraftStore] 持有，
 * 短回应面板与带图 / 长文编辑器读写的是同一份，所以切换入口不会丢撤销，也不会各存一份。
 */
data class QuoteUndo(
    /** 插入前的完整正文快照（正文 + 光标 / 选区）。 */
    val snapshot: TextFieldValue,
    /** 插入后的正文；用来判断「插入之后正文是否还被改过」。 */
    val insertedText: String,
    /** 这次引用的是哪一楼，用于在界面上显示「已插入引用 No.xxxx」。 */
    val quotedId: Long,
)

/**
 * 在光标 / 选区处插入 `>>No.<id>\n` 并生成撤销快照。
 *
 * 插入动作本身保持原样（[insertAtCursor]，有选区时替换选区，非行首补空格），
 * 快照必须在插入**之前**取，撤销才能逐字回到原来的正文与光标 / 选区。
 */
fun quoteWithUndo(current: TextFieldValue, postId: Long): Pair<TextFieldValue, QuoteUndo> {
    val inserted = current.insertAtCursor(">>No.$postId\n")
    return inserted to QuoteUndo(
        snapshot = current,
        insertedText = inserted.text,
        quotedId = postId,
    )
}

/**
 * 撤销是否仍然有效：只有正文仍是「刚插入完」的样子时才有效。
 *
 * 只比较正文，不比较光标：用户插入后只是点了点 / 移了光标，没有改正文，
 * 这时撤销仍应把光标和选区恢复成插入前的样子。正文一旦变化（输入、删除、粘贴……）
 * 就不再相等，旧快照立即作废。
 */
fun QuoteUndo?.stillValid(current: TextFieldValue): Boolean {
    val undo = this ?: return false
    return current.text == undo.insertedText
}

/**
 * 正文发生一次变化后，旧的撤销快照该保留还是丢弃。
 *
 *  - 正文没变（只是光标 / 选区移动）：保留；
 *  - 正文仍等于插入后的正文：保留（防御性分支）；
 *  - 其余任何正文变化：立即丢弃。此后即使用户再删改回同样的字，也不会复活旧快照。
 */
fun QuoteUndo?.afterBodyChange(old: TextFieldValue, new: TextFieldValue): QuoteUndo? {
    val undo = this ?: return null
    return when {
        new.text == old.text -> undo
        new.text == undo.insertedText -> undo
        else -> null
    }
}

/** 撤销：仍然有效时返回插入前的完整 TextFieldValue，否则返回 null。 */
fun QuoteUndo?.restoreIfStillValid(current: TextFieldValue): TextFieldValue? {
    val undo = this ?: return null
    return if (current.text == undo.insertedText) undo.snapshot else null
}

// ---------------------------------------------------------------------------------
// 回应退出确认（短回应面板与带图 / 长文编辑器共用同一套语义，#7.3）
// ---------------------------------------------------------------------------------

/** 退出确认的四个动作：继续写 / 复制内容 / 收起（保留草稿）/ 不保留。 */
enum class ReplyExitAction {
    /** 继续写：关掉弹窗，留在编辑器。 */
    ContinueEditing,

    /** 复制内容：复制当前正文到剪贴板，关掉弹窗，**留在编辑器**，草稿不动。 */
    CopyContent,

    /** 收起：保留草稿与撤销快照，关闭编辑器 / 回应面板。 */
    KeepDraft,

    /** 不保留：清空正文与撤销快照后退出；名字 / 标题等偏好保留（与长回复既有行为一致）。 */
    DiscardDraft,
}

/** 退出确认只关心「正文 + 引用撤销」这两项草稿内容。 */
data class ReplyDraftTextState(
    val text: TextFieldValue = TextFieldValue(""),
    val quoteUndo: QuoteUndo? = null,
)

/** 一次退出动作的结果，UI 照着它做即可；纯函数，方便单测覆盖四个动作。 */
data class ReplyExitResult(
    /** 是否关闭编辑器 / 回应面板。 */
    val closeEditor: Boolean,
    /** 确认弹窗是否还留着（四个动作都会关掉弹窗；dismiss 弹窗也等同继续写）。 */
    val dialogOpen: Boolean,
    /** 需要写入剪贴板的文字；null 表示这次动作不复制。 */
    val copiedText: String?,
    /** 动作执行后的正文与撤销状态。 */
    val state: ReplyDraftTextState,
)

/**
 * 退出前要不要弹确认：空正文且没有图不弹；发送中不拦（与长回复既有规则一致）。
 * 短回应面板没有选图入口，传 hasImage = false。
 */
fun replyExitNeedsConfirm(
    text: String,
    hasImage: Boolean = false,
    submitting: Boolean = false,
): Boolean = !submitting && (text.isNotBlank() || hasImage)

/** 执行退出确认里的四个动作之一（纯状态转移）。 */
fun replyExitResult(action: ReplyExitAction, state: ReplyDraftTextState): ReplyExitResult = when (action) {
    ReplyExitAction.ContinueEditing -> ReplyExitResult(
        closeEditor = false,
        dialogOpen = false,
        copiedText = null,
        state = state,
    )
    ReplyExitAction.CopyContent -> ReplyExitResult(
        closeEditor = false,
        dialogOpen = false,
        copiedText = state.text.text,
        state = state,
    )
    ReplyExitAction.KeepDraft -> ReplyExitResult(
        closeEditor = true,
        dialogOpen = false,
        copiedText = null,
        state = state,
    )
    ReplyExitAction.DiscardDraft -> ReplyExitResult(
        closeEditor = true,
        dialogOpen = false,
        copiedText = null,
        state = ReplyDraftTextState(),
    )
}

// 短回应与带图 / 长文回复共用同一份文案：两个入口的口径必须一致。
const val REPLY_EXIT_TITLE = "回应还没发出"
const val REPLY_EXIT_BODY =
    "草稿只在本次运行内保留，应用被系统关闭后不再恢复；已选的图片也不随草稿保存。" +
        "如需留存，请先复制一份，或直接发出。"
const val REPLY_EXIT_CONTINUE = "继续写"
const val REPLY_EXIT_COPY = "复制内容"
const val REPLY_EXIT_KEEP = "收起"
const val REPLY_EXIT_DISCARD = "不保留"
const val REPLY_EXIT_COPIED_TOAST = "已复制内容"

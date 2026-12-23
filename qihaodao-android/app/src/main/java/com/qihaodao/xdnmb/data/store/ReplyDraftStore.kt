package com.qihaodao.xdnmb.data.store

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.text.input.TextFieldValue
import com.qihaodao.xdnmb.ui.common.QuoteUndo
import com.qihaodao.xdnmb.ui.common.ReplyDraftTextState
import com.qihaodao.xdnmb.ui.common.ReplyExitAction
import com.qihaodao.xdnmb.ui.common.ReplyExitResult
import com.qihaodao.xdnmb.ui.common.afterBodyChange
import com.qihaodao.xdnmb.ui.common.quoteWithUndo
import com.qihaodao.xdnmb.ui.common.replyExitResult
import com.qihaodao.xdnmb.ui.common.restoreIfStillValid
import com.qihaodao.xdnmb.ui.common.stillValid

/**
 * 一条回复草稿。
 *
 * 内容用 [TextFieldValue] 而不是 `String`，因为要记住**光标位置**——
 * 否则在回应面板里写一半、切到「带图 / 长文」再切回来，光标就没了。
 */
data class ReplyDraft(
    val text: TextFieldValue = TextFieldValue(""),
    val name: String = "",
    /**
     * 标题（1.2.1b）。
     *
     * 网页版回复表单本来就有这一栏，客户端此前没有，现补上。
     * 岛上绝大多数回应不写标题，所以两个入口都把它收起来、需要时才展开。
     */
    val title: String = "",
    /**
     * 最近一次「引用插入」的撤销快照（下一版本 #7.2）。
     *
     * 放在共享草稿里而不是各界面自己的 `remember` 里：短回应面板与带图 / 长文编辑器
     * 读写同一份草稿，撤销状态也跟着走，切换入口既不会丢也不会重复。
     * 任何改正文的操作都会经 [ReplyDraftStore.setText] 立即让它失效 / 隐藏。
     */
    val quoteUndo: QuoteUndo? = null,
) {
    val isBlank: Boolean get() = text.text.isBlank()
}

/**
 * 回复草稿仓库：按串号存，**普通回应面板与「带图 / 长文」编辑器共用同一份**。
 *
 * 用户的原话是「现在打一半点进另一个就丢」。两个入口各自持有自己的状态，
 * 谁也看不见谁，所以必须提到共同的上层来。放在 [com.qihaodao.xdnmb.AppContainer] 里，
 * 顺带还解决了旋转屏幕、系统回收等场景下的保留问题。
 *
 * 用 Compose 的可观察 Map：两个界面读写的是同一份状态，天然同步。
 * 刻意**不落盘**——草稿留在内存里就够了，退出应用即丢弃，不给用户留下莫名内容。
 */
class ReplyDraftStore {

    private val drafts = mutableStateMapOf<Long, ReplyDraft>()

    fun get(tid: Long): ReplyDraft = drafts[tid] ?: ReplyDraft()

    fun update(tid: Long, block: (ReplyDraft) -> ReplyDraft) {
        drafts[tid] = block(get(tid))
    }

    /**
     * 写入正文。**唯一**的正文写入口：所有改正文的操作（输入、删除、粘贴、快捷插入、
     * 清空、撤销……）都走这里，于是旧引用撤销快照在这里统一失效——
     * 只有光标 / 选区移动（正文没变）才保留，正文一变旧快照立刻丢弃。
     */
    fun setText(tid: Long, text: TextFieldValue) = update(tid) { draft ->
        draft.copy(
            text = text,
            quoteUndo = draft.quoteUndo.afterBodyChange(draft.text, text),
        )
    }

    /**
     * 在光标 / 选区处插入引用并保存插入前的完整正文快照。
     *
     * 每次引用都重新取快照：连续引用时撤销只回到**这次**引用之前（其中可以包含上一次引用），
     * 绝不会用更早的旧快照覆盖后来写的内容。
     */
    fun insertQuote(tid: Long, postId: Long): QuoteUndo {
        val (inserted, undo) = quoteWithUndo(get(tid).text, postId)
        update(tid) { it.copy(text = inserted, quoteUndo = undo) }
        return undo
    }

    /**
     * 当前仍有效的引用撤销状态；正文已被改过时返回 null。
     * 只读（会在组合期间被读取），失效快照的清理交给 [setText] / [undoQuote]。
     */
    fun quoteUndo(tid: Long): QuoteUndo? {
        val draft = get(tid)
        return draft.quoteUndo?.takeIf { it.stillValid(draft.text) }
    }

    /**
     * 撤销这次引用插入：逐字恢复插入前的正文与光标 / 选区，并清掉快照。
     * 快照已失效（正文后来被改过）时不做任何覆盖，返回 false。
     */
    fun undoQuote(tid: Long): Boolean {
        val draft = get(tid)
        val snapshot = draft.quoteUndo.restoreIfStillValid(draft.text) ?: run {
            if (draft.quoteUndo != null) update(tid) { it.copy(quoteUndo = null) }
            return false
        }
        update(tid) { it.copy(text = snapshot, quoteUndo = null) }
        return true
    }

    /**
     * 执行回应退出确认里的动作（短回应与带图 / 长文回复共用同一套语义）。
     * 只有「不保留」会改草稿：清空正文与撤销快照；名字 / 标题等偏好不动。
     */
    fun applyReplyExit(tid: Long, action: ReplyExitAction): ReplyExitResult {
        val draft = get(tid)
        val result = replyExitResult(action, ReplyDraftTextState(draft.text, draft.quoteUndo))
        if (action == ReplyExitAction.DiscardDraft) {
            update(tid) { it.copy(text = result.state.text, quoteUndo = result.state.quoteUndo) }
        }
        return result
    }

    fun setName(tid: Long, name: String) = update(tid) { it.copy(name = name) }

    fun setTitle(tid: Long, title: String) = update(tid) { it.copy(title = title) }

    /** 发送成功后清掉这条草稿。 */
    fun clear(tid: Long) {
        drafts.remove(tid)
    }
}

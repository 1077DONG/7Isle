package com.qihaodao.xdnmb.data.store

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qihaodao.xdnmb.data.net.ImagePayload
import com.qihaodao.xdnmb.ui.common.SendCookieSession

/**
 * 一次回复发送当时实际提交的表单内容。
 *
 * 短回应与带图 / 长文编辑器读的是同一份草稿，但带图编辑器另有图片等字段；
 * 用这份快照判断「现在要发的还是不是上一次失败的那份内容」。
 */
data class ReplySendPayload(
    val text: String,
    val title: String,
    val name: String,
    val image: ImagePayload?,
)

/**
 * 1.3.23 审核 P2-8：回复首次打开长编辑器时会把空白名字自动回填为默认名字；
 * 短回应失败快照里记录的还是回退值「无名氏」。自动回填不是用户编辑，同一次失败尝试的
 * payload 名字要同步成实际将提交的默认名字，既不清掉已确认饼干，也不让重试时误判内容已改。
 */
fun ReplySendPayload.withAutoFilledName(defaultName: String): ReplySendPayload =
    if (name == "无名氏" && defaultName.isNotBlank()) copy(name = defaultName) else this

/**
 * 一个串的回复发送尝试状态（只在本次运行内有效，不落盘）。
 *
 * 必须按 tid 存在 AppContainer，而不是各入口自己的 remember / ViewModel：
 * 短回应面板与带图 / 长文编辑器是两个不同的组合与 ViewModel，却必须把
 * 「刚失败了，下次继续用这块已确认的饼干」当成同一件事。
 */
class ReplySendEntry {
    var session: SendCookieSession by mutableStateOf(SendCookieSession())
    var error: String? by mutableStateOf(null)
    var failedPayload: ReplySendPayload? by mutableStateOf(null)

    /**
     * 发送前核对：若「失败待重试」的内容已经被任一入口改过，就整份作废。
     * 返回 true 表示确实作了废（调用方通常还会收起旧错误框）。
     */
    fun invalidateStaleFailure(currentPayload: ReplySendPayload): Boolean {
        if (!session.failedAttempt || failedPayload == currentPayload) return false
        session = session.clearAttempt()
        failedPayload = null
        error = null
        return true
    }
}

/** 按串号持有的回复发送尝试状态；与 ReplyDraftStore 一样只活在内存里。 */
class ReplySendStore {
    private val entries = mutableStateMapOf<Long, ReplySendEntry>()

    fun forThread(tid: Long): ReplySendEntry =
        entries.getOrPut(tid) { ReplySendEntry() }
}

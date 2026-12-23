package com.qihaodao.xdnmb.ui.common

import com.qihaodao.xdnmb.data.model.ForumBoard
import com.qihaodao.xdnmb.data.model.ForumGroup
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.net.NmbBusinessException
import com.qihaodao.xdnmb.data.net.PostResult

/**
 * 举报（1.3.2）。
 *
 * 岛上的举报没有专门接口，走的是**普通发串**：在「值班室」版块发一个新主题，
 * 正文里用 `>>No.xxxx` 引用被举报的楼层，再写上理由，等管理员看到处理。
 *
 * 因此有三件事必须守住：
 * 1. 版块要按名字现找，不能写死编号——版块编号会变，写死之后某天会发到别的版去；
 * 2. 这是普通发串，所以**绝不能**顺手写进「我的发言」：举报不需要在那份记录里留痕；
 * 3. 正文只有引用与理由，不带其他内容，免得管理员看到一堆无关文字。
 */
object Report {

    /** 举报版块的显示名（2026-10-23 只读核对：组「管理」下的「值班室」）。 */
    const val BOARD_NAME = "值班室"

    /** 理由的字符上限。站长那边是纯文本，太长没人看。 */
    const val MAX_REASON_CHARS = 500

    /**
     * 举报正文：第一行引用被举报的楼层，空一行再写理由。
     *
     * 理由可以留空（用户明确说「没有原因也还可以接受」）：只留引用，
     * 管理员看到引用本身就明白举报的是哪一楼。
     */
    fun content(postId: Long, reason: String): String {
        val body = reason.trim().take(MAX_REASON_CHARS)
        return buildString {
            append(">>No.").append(postId)
            if (body.isNotEmpty()) {
                append("\n\n举报理由：").append(body)
            }
        }
    }

    /**
     * 举报主题的标题：**留空**。
     *
     * 用户明确要求标题不写「举报」（2026-10-23）。正文首行已经引用被举报楼层，
     * 管理员从正文就能定位，标题上不必再挂这两个字；岛上本就有大量无标题的串。
     */
    fun title(): String = ""

    /**
     * 在版块表里找「值班室」。
     *
     * 先精确匹配显示名，再退回包含匹配（版块偶尔带全角括号或后缀）。
     * 找不到就返回 null，由调用方提示——**不要**退回任何硬编码编号。
     */
    fun findBoard(groups: List<ForumGroup>): ForumBoard? {
        val boards = groups.asSequence().flatMap { it.forums.asSequence() }
        return boards.firstOrNull { it.displayName.trim() == BOARD_NAME }
            ?: boards.firstOrNull { BOARD_NAME in it.displayName }
    }
}

/**
 * 提交举报：定位版块 → 发一个新主题。
 *
 * [name] 用本机默认作者名，空则「无名氏」；[cookieHeader] 传 null 表示用当前发帖饼干。
 * 抛出的异常由界面原样转述服务端文案。
 *
 * 注意：这里直接调 [NmbApi.postThread]，**不经过编辑器与 ViewModel**，
 * 因此不会在「我的发言」里留下记录（用户明确要求举报不进发言记录）。
 */
suspend fun NmbApi.submitReport(
    postId: Long,
    reason: String,
    name: String,
    cookieHeader: String? = null,
): PostResult {
    val board = Report.findBoard(getForumList())
        ?: throw NmbBusinessException("未能定位「${Report.BOARD_NAME}」版块，请稍后重试")
    val fid = board.id.toLongOrNull()
        ?: throw NmbBusinessException("「${Report.BOARD_NAME}」版块编号异常，请稍后重试")
    return postThread(
        forumId = fid,
        name = name.ifBlank { "无名氏" },
        email = "",
        title = Report.title(),
        content = Report.content(postId, reason),
        useWatermark = false,
        image = null,
        cookieHeader = cookieHeader,
    )
}

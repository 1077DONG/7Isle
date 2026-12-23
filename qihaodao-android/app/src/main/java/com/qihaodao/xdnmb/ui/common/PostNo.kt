package com.qihaodao.xdnmb.ui.common

import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.net.NmbApi

/**
 * 一个号码（No.xxxxx）解析出来到底是什么。
 *
 * 岛上「按串号打开」与「正文里点号码」原本各写了一套判定，能力不对等：
 * 前者会分辨串首 / 回应，后者直接把号码当串号去开，号码其实是某串里的一条回应时
 * 就会撞上「该串不存在」。1.2.2a 起两处都走同一个入口（[resolvePostNo]），
 * 判定结果相同，只是呈现方式由各自界面决定。
 */
sealed interface PostNoTarget {
    /** 是某个串的串首，可以直接进串。 */
    data class Thread(val post: PostDto) : PostNoTarget

    /** 是某串里的一条回应：不能作为帖子打开，只能看它的内容。 */
    data class Reply(val post: PostDto) : PostNoTarget

    /** 查无此号（可能已被删除）。 */
    data object NotFound : PostNoTarget
}

/**
 * 号码统一判定入口。
 *
 * 号码本身不携带「我是串还是楼」的信息（接口里没有 `resto`），
 * 只能拿它去开串试一次：开得出来就是串首，回「该串不存在」就是一条回应。
 * 业务性错误（例如需要饼干才能看的个人帖）照实抛出，由调用方提示用户，
 * 不伪装成「这是一条回应」。
 */
suspend fun NmbApi.resolvePostNo(no: Long): PostNoTarget = when (val kind = getRefKind(no)) {
    is NmbApi.RefKind.ThreadHead -> PostNoTarget.Thread(kind.post)
    is NmbApi.RefKind.Reply -> PostNoTarget.Reply(kind.post)
    NmbApi.RefKind.NotFound -> PostNoTarget.NotFound
}

package com.qihaodao.xdnmb.ui.common

/**
 * 「我的发言」按饼干筛选（1.3.18 定稿）。
 *
 * 这里说的「饼干」是指**站点对外的身份编号**（`LocalPostRecord.userHash`，如 `WWSS6Al`），
 * 不是饼干管理里那条原始饼干值（虚构示例：`%D0%D1…`）。两者不可互换：
 * 原始值用于发送请求与导出，身份编号用于区分「这条发言是谁发的」。
 *
 * 编号只做首尾空白裁剪，**不改大小写**——大小写不同就是不同的编号，
 * 用户明确要求按原样比较。
 */
object CookieFilter {

    /** 仅裁剪空白。大小写保留原样。 */
    fun key(siteUserHash: String): String = siteUserHash.trim()

    /** filter 为 null 表示不筛；否则要求身份编号完全一致（大小写敏感）。 */
    fun matches(siteUserHash: String, filter: String?): Boolean =
        filter == null || key(siteUserHash) == filter
}

package com.qihaodao.xdnmb.ui.common

import java.util.Calendar

/**
 * 站点给的时间是「2026-09-27(日)00:11:27」这一种形态。
 * 只认这一种；认不出的一律原样返回，不做猜测（比如将来站点改成相对时间）。
 */
private val SITE_TIME = Regex("""^(\d{4})-(\d{2})-(\d{2})(.*)$""")

internal fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

/**
 * 本地当前时间，写成站点那一种形态：`2026-10-19(日)12:00:00`。
 *
 * 用途（1.3.0a）：「我的发言」在**发出去的那一刻**就先记一条，
 * 不等服务端回查。回查常常失败，而记录不能因此丢；
 * 这条本地时间同时充当同内容重复发送时的去重键（见 `HistoryStore.recordMyPost`）。
 *
 * 用固定格式而不是 locale 默认格式：岛上时间是 24 小时制、星期在括号里，
 * 跟随系统语言会变出「上午/下午」。
 */
fun localNowText(): String {
    val cal = Calendar.getInstance()
    val week = "日一二三四五六"[cal.get(Calendar.DAY_OF_WEEK) - 1]
    return buildString {
        append(String.format("%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)))
        append("($week)")
        append(String.format("%02d:%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), cal.get(Calendar.SECOND)))
    }
}

/**
 * 列表与详情里显示的时间文案。
 *
 * **今年的内容省掉年份**：时间线上绝大多数都是今年的，年年都把它带着，
 * 反而把真正有用的月日时分淹没了。往年的仍然显示到年，免得把旧串看成最近的事。
 *
 * `2026-09-27(日)00:11:27` → `09-27(日)00:11:27`
 * `2025-02-23(日)16:32:47` → 原样（往年）
 *
 * [currentYear] 只是为了可测；正式调用走默认值。
 */
fun displayTime(raw: String?, currentYear: Int = currentYear()): String {
    val value = raw.orEmpty()
    if (value.isBlank()) return value
    val match = SITE_TIME.find(value) ?: return value
    val year = match.groupValues[1].toIntOrNull() ?: return value
    if (year != currentYear) return value
    // 去掉「2026-」这五个字符，留下「09-27(日)00:11:27」
    return value.substring(5)
}

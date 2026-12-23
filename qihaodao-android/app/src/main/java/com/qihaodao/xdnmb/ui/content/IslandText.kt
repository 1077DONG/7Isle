package com.qihaodao.xdnmb.ui.content

/**
 * 岛内官方快捷输入。
 *
 * 颜文字清单 1.3.4 起搬到 [KaomojiCatalog]（要分组、要简称、要收藏，需要结构），
 * **这里不再保留第二份**：两份清单迟早会各改一半。本文件只剩两样：
 * 可拼合的单字符与装饰件，以及骰子、防剧透这类**标记**的写法。
 *
 * 唯一剔除的是 [F5] / [订阅] / [举报]：那三个在网页版是功能按钮，
 * 点击会触发操作，不是往正文里插入的文本。
 */
object IslandText {

    /** 单字符与装饰件，可自行拼合。 */
    val SYMBOLS: List<String> = listOf(
        "҉",
        "ᑭ",
        "ᑫ",
        "σ",
        "ᓀ",
        "☆",
        "*",
        "☎",
        "¿",
        "　",
        "/̵͇̿̿/’̿’̿ ̿ ̿̿ ̿̿ ̿̿",
        "接☆龙☆大☆成☆功",
        "┃電柱┃",
        "ฅ",
        "旦",
        "乚",
    )

    /**
     * 需要插入**原文标记**的项（由渲染端解释，不是纯文本颜文字）。
     * 「齐齐蛤尔」与「大嘘」本身就是颜文字、已在上面清单里，故不在此重复列出。
     */
    val RICH: List<RichInsert> = listOf(
        RichInsert("防剧透", "[h] [/h]", cursorBack = 4),
    )

    /** 默认骰子：交给服务端投掷，范围 1-100。 */
    const val DEFAULT_ROLL = "[1,100]"

    /**
     * 输入框里最多允许几位数字（不含负号）。
     *
     * 只是防「粘贴一整段数字」把输入框撑爆，**不是业务上限**：服务端对范围没有限制
     * （用户 2026-10-27 实测 `[-1000000000,100000000000]` 可用），所以这里放到
     * Long 能表示的 18 位，实际使用时等于没有限制。
     */
    private const val ROLL_MAX_DIGITS = 18

    /**
     * 过滤骰子范围的输入：只保留数字，允许一个**前导负号**（1.3.4）。
     *
     * 原先直接 `filter { it.isDigit() }`，负号会被吃掉，于是「-3 到 3」根本输不进去；
     * 而需求明确要求支持负数与 0。
     *
     * 只认**行首**的负号：`-` 在中间说明是粘贴了别的东西，滤掉比猜更安全。
     */
    fun sanitizeRollInput(raw: String): String {
        val negative = raw.trimStart().startsWith("-")
        val digits = raw.filter { it.isDigit() }.take(ROLL_MAX_DIGITS)
        return if (negative) "-$digits" else digits
    }

    /**
     * 自定范围的骰子。
     *
     * **服务端自己会投掷**——发出去的正文里只要写成 `[最小值,最大值]`，
     * 服务端就会把结果补在前面返回，例如发 `[1,100]` 会变成
     * `<b>75</b><small>[1,100]</small>`。所以客户端只插入标记，不本地摇号。
     *
     * 1.3.4 起允许负数与 0（`[-3,3]`、`[0,9]`）；1.3.4b 起**不再限制大小**，
     * 上下限原样写进正文（`Long` 足以覆盖服务端能接受的范围）。
     */
    fun roll(min: Long, max: Long): String = "[${minOf(min, max)},${maxOf(min, max)}]"

    /** 防剧透黑条的匹配，网页版同款正则。 */
    val HIDDEN_REGEX: Regex = Regex("""\[h\](.*?)\[/h\]""", RegexOption.DOT_MATCHES_ALL)
}

data class RichInsert(
    val label: String,
    val text: String,
    /** 插入后光标回退的字符数（例如 [h] [/h] 希望光标停在中括号之间） */
    val cursorBack: Int = 0,
)

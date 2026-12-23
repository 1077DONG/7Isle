package com.qihaodao.xdnmb.ui.content

/**
 * 颜文字目录（1.3.4）。
 *
 * ## 来源
 *
 * | 来源 | 用途 |
 * |---|---|
 * | 站点 `h.desktop.js` 的 `emotList` | 主体。原有 130 条，本轮补齐漏掉的 14 条 |
 * | 站点串页 `richEmotList` | 「大嘘」原文与其简称 |
 * | 开源项目 `jinglen/emoticons-picker`（MIT） | 按嘴型分组的方法 |
 *
 * **没有一条是凭空写的**：清单之外的颜文字一律不加（用户要求）。
 * 蓝岛那份是闭源客户端、无公开仓库，未采用；萌娘百科只取俗称，不取内容。
 *
 * ## 分组只用于排序
 *
 * [KaomojiGroup] 决定面板里的先后顺序，**界面不显示任何分组标题**
 * （用户 2026-10-28：「不要有分类标签，排序就行」）。
 *
 * ## 去重
 *
 * 归一化（[KaomojiCatalog.normalize]）之后相同的只留第一条；
 * 「只差一个撇号朝向」的近似重复也只留一个。归一化同时是**收藏的身份键**，
 * 所以条目换了写法也不会丢收藏。
 */
enum class KaomojiGroup { DODGE, PUNCH, EPSILON, OMEGA, DE, FORALL, DASH, OTHER }

/** 一条颜文字。[customId] 非空表示用户自建（可删），否则是内置。 */
data class KaomojiItem(
    val text: String,
    val group: KaomojiGroup = KaomojiGroup.OTHER,
    /** 简称。为空时由 [KaomojiCatalog.shortLabel] 自动截断。 */
    val label: String? = null,
    val customId: String? = null,
) {
    /** 归一化后的身份键：收藏、判重都用它。 */
    val key: String get() = KaomojiCatalog.normalize(text)

    val isCustom: Boolean get() = customId != null

    /** 格子里显示的文字。插入的永远是 [text] 原文。 */
    val display: String get() = label ?: KaomojiCatalog.shortLabel(text)
}

object KaomojiCatalog {

    /** 格子里最多显示几个字符，超出按 [shortLabel] 截断。 */
    const val MAX_DISPLAY = 13

    /**
     * 归一化：去掉一切空白（含全角空格与不换行空格）、全角括号归半角。
     *
     * 站点清单里 `(´ρ`)` 与 `( ´ρ`)` 只差一个空格，照原样比会被当成两条。
     */
    fun normalize(raw: String): String = buildString(raw.length) {
        raw.forEach { c ->
            when {
                c == '（' -> append('(')
                c == '）' -> append(')')
                c.isWhitespace() || c == '\u3000' || c == '\u00a0' -> Unit
                else -> append(c)
            }
        }
    }

    /**
     * 格子里的显示文字。
     *
     * 多行条目取**第一个有内容的行**，并去掉行首的缩进空格 —— 只影响显示，
     * 插入时用的仍是原文。1.3.4f 之前直接取 `substringBefore('\n')`：ASCII 画类颜文字
     * 的第一行往往只有一串全角空格，格子里看着就像空的（用户 2026-10-28 反馈）。
     *
     * 超过 [MAX_DISPLAY] 的截断加省略号。不做纯省略号硬截的原因是：
     * 一排 `( ﾟ∀…` 长得一模一样，等于没显示。
     */
    fun shortLabel(text: String): String {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }
            ?.trimStart()
            ?: return "…"
        return if (firstLine.length <= MAX_DISPLAY) {
            firstLine
        } else {
            firstLine.take(MAX_DISPLAY - 1) + "…"
        }
    }


    /**
     * 内置清单，**按显示顺序**排列（组内保持站点清单原有顺序）。
     * 共 141 条；界面不显示这些分组标题，注释只给维护者看。
     */
    val BUILT_IN: List<KaomojiItem> = listOf(
        // ---- 躲：以竖线打头，半个身子躲起来（10）
        KaomojiItem("(|||^ヮ^)", KaomojiGroup.DODGE),
        KaomojiItem("(|||ˇヮˇ)", KaomojiGroup.DODGE),
        KaomojiItem("(|||ﾟдﾟ)", KaomojiGroup.DODGE),
        KaomojiItem("|∀ﾟ", KaomojiGroup.DODGE),
        KaomojiItem("|ω・´)", KaomojiGroup.DODGE),
        KaomojiItem("|-`)", KaomojiGroup.DODGE),
        KaomojiItem("|д`)", KaomojiGroup.DODGE),
        KaomojiItem("|ー`)", KaomojiGroup.DODGE),
        KaomojiItem("|∀`)", KaomojiGroup.DODGE),
        KaomojiItem("|дﾟ)", KaomojiGroup.DODGE),
        // ---- 拳：带 ⊂彡☆ 或 ☆ミ，锤人的（5）
        KaomojiItem("⊂彡☆))д`)", KaomojiGroup.PUNCH),
        KaomojiItem("⊂彡☆))∀`)", KaomojiGroup.PUNCH),
        KaomojiItem("(´∀((☆ミつ", KaomojiGroup.PUNCH),
        KaomojiItem("(　^ω^)⊂彡☆))д`)", KaomojiGroup.PUNCH),
        KaomojiItem("( `д´)⊂彡☆))xдx)", KaomojiGroup.PUNCH),
        // ---- ε：嘴巴是 ε（3）
        KaomojiItem("(`ε´ )", KaomojiGroup.EPSILON),
        KaomojiItem("ヾ(´ε`ヾ)", KaomojiGroup.EPSILON),
        KaomojiItem("(`ε´ (つ*⊂)", KaomojiGroup.EPSILON),
        // ---- ω：嘴巴是 ω（24）
        KaomojiItem("( ›´ω`‹ )", KaomojiGroup.OMEGA),
        KaomojiItem("(<ゝω・)☆", KaomojiGroup.OMEGA),
        KaomojiItem("(=ﾟωﾟ)=", KaomojiGroup.OMEGA),
        KaomojiItem("(　↺ω↺)", KaomojiGroup.OMEGA),
        KaomojiItem("⊂( ﾟωﾟ)つ", KaomojiGroup.OMEGA),
        KaomojiItem("ฅ(^ω^ฅ)", KaomojiGroup.OMEGA),
        KaomojiItem("( *・ω・)✄╰ひ╯", KaomojiGroup.OMEGA),
        KaomojiItem("(*´ω`*)", KaomojiGroup.OMEGA),
        KaomojiItem("(　^ω^)", KaomojiGroup.OMEGA),
        KaomojiItem("(  ˇωˇ)", KaomojiGroup.OMEGA),
        KaomojiItem("(　ˇωˇ )◕∀◕｡)^ω^)", KaomojiGroup.OMEGA),
        KaomojiItem("( ^ω^)╮=͟͟͞͞ д) ﾟдﾟ )", KaomojiGroup.OMEGA),
        KaomojiItem("(ベ ˇωˇ)べ", KaomojiGroup.OMEGA),
        KaomojiItem("乚 (^ω^ ﾐэ)Э好钩我咬", KaomojiGroup.OMEGA),
        KaomojiItem("(ˇωˇ ﾐэ)Э三三三三　乚", KaomojiGroup.OMEGA),
        KaomojiItem("(´・ω)", KaomojiGroup.OMEGA),
        KaomojiItem("(　^ω^)/̵͇̿̿/’̿’̿ ̿ ̿̿ ̿̿ ̿̿＜(砰!)", KaomojiGroup.OMEGA),
        KaomojiItem("( ﾟωﾟ)", KaomojiGroup.OMEGA),
        KaomojiItem("(oﾟωﾟo)", KaomojiGroup.OMEGA),
        KaomojiItem("ヾ(´ωﾟ｀)", KaomojiGroup.OMEGA),
        KaomojiItem("(・ω・)", KaomojiGroup.OMEGA),
        KaomojiItem("(｀･ω･)", KaomojiGroup.OMEGA),
        KaomojiItem("(`・ω・´)", KaomojiGroup.OMEGA),
        KaomojiItem("(´・ω・`)", KaomojiGroup.OMEGA),
        // ---- д：嘴巴是 д / Д，惊讶与痛（31）
        KaomojiItem("(>д<)", KaomojiGroup.DE),
        KaomojiItem("(つд⊂)", KaomojiGroup.DE),
        KaomojiItem("_(´ﾟДﾟ`ゝ∠)_", KaomojiGroup.DE),
        KaomojiItem("(*´д`)", KaomojiGroup.DE),
        KaomojiItem("(σﾟдﾟ)σ", KaomojiGroup.DE),
        KaomojiItem("( `д´)σ", KaomojiGroup.DE),
        KaomojiItem("( ｣ﾟДﾟ)｣＜", KaomojiGroup.DE),
        KaomojiItem("(っ˘Д˘)ノ<", KaomojiGroup.DE),
        KaomojiItem("(´ﾟДﾟ`)", KaomojiGroup.DE),
        KaomojiItem("(╬ﾟдﾟ)", KaomojiGroup.DE),
        KaomojiItem("Σ(ﾟдﾟ)", KaomojiGroup.DE),
        KaomojiItem("/(;ﾟдﾟ)", KaomojiGroup.DE),
        KaomojiItem("(　д ) ﾟ ﾟ", KaomojiGroup.DE),
        KaomojiItem("(ﾟДﾟ≡ﾟДﾟ)", KaomojiGroup.DE),
        KaomojiItem("( ☉д⊙)", KaomojiGroup.DE),
        KaomojiItem("ﾟ(つд`ﾟ)", KaomojiGroup.DE),
        KaomojiItem("･ﾟ(ﾉд`ﾟ)", KaomojiGroup.DE),
        KaomojiItem("(((ﾟдﾟ)))", KaomojiGroup.DE),
        KaomojiItem("Σ( ﾟдﾟ)´ﾟДﾟ) ﾟдﾟ)))", KaomojiGroup.DE),
        KaomojiItem("( ;´д`)", KaomojiGroup.DE),
        KaomojiItem("( ´д`)", KaomojiGroup.DE),
        KaomojiItem("( ;`д´; )", KaomojiGroup.DE),
        KaomojiItem("( TдT)", KaomojiGroup.DE),
        KaomojiItem("( ﾉд`ﾟ);´д`) ´_ゝ`)", KaomojiGroup.DE),
        KaomojiItem("( `д´)", KaomojiGroup.DE),
        KaomojiItem(" `ー´) `д´) `д´)", KaomojiGroup.DE),
        KaomojiItem("( ᑭ`д´)ᓀ))д´)ᑫ", KaomojiGroup.DE),
        KaomojiItem("ᑭ`д´)ᓀ ∑ᑭ(`ヮ´ )ᑫ", KaomojiGroup.DE),
        KaomojiItem("( ﾟдﾟ)", KaomojiGroup.DE),
        KaomojiItem("( ;ﾟдﾟ)", KaomojiGroup.DE),
        KaomojiItem("( -д-)", KaomojiGroup.DE),
        // ---- ∀：嘴巴是 ∀（22）
        KaomojiItem("( ﾟ∀ﾟ)", KaomojiGroup.FORALL),
        KaomojiItem("(・∀・)", KaomojiGroup.FORALL),
        KaomojiItem("ﾟ∀ﾟ)ノ", KaomojiGroup.FORALL),
        KaomojiItem("(〃∀〃)", KaomojiGroup.FORALL),
        KaomojiItem("ᕕ( ﾟ∀。)ᕗ", KaomojiGroup.FORALL),
        KaomojiItem("(*ﾟ∀ﾟ*)", KaomojiGroup.FORALL),
        KaomojiItem("(*´∀`)", KaomojiGroup.FORALL),
        KaomojiItem("( ﾟ∀。)7", KaomojiGroup.FORALL),
        KaomojiItem("･ﾟ( ﾟ∀。) ﾟ。", KaomojiGroup.FORALL),
        KaomojiItem("\\( ﾟ∀。)/", KaomojiGroup.FORALL),
        KaomojiItem("( ﾟ∀。)∀。)∀。)", KaomojiGroup.FORALL),
        KaomojiItem("(｡◕∀◕｡)", KaomojiGroup.FORALL),
        KaomojiItem("(σﾟ∀ﾟ)σ", KaomojiGroup.FORALL),
        KaomojiItem("σ`∀´)", KaomojiGroup.FORALL),
        KaomojiItem("ﾟ∀ﾟ)σ", KaomojiGroup.FORALL),
        KaomojiItem("(`ヮ´ )σ`∀´) ﾟ∀ﾟ)σ", KaomojiGroup.FORALL, label = "齐齐蛤尔"),
        KaomojiItem("( ´∀`)", KaomojiGroup.FORALL),
        KaomojiItem("(ノﾟ∀ﾟ)ノ", KaomojiGroup.FORALL),
        KaomojiItem("( へ ﾟ∀ﾟ)べ", KaomojiGroup.FORALL),
        KaomojiItem("( ﾟ∀。ﾐэ)Э三三三三　乚", KaomojiGroup.FORALL),
        KaomojiItem("( ﾟ∀。)", KaomojiGroup.FORALL),
        KaomojiItem("(ゝ∀･)", KaomojiGroup.FORALL),
        // ---- ー / _：一字嘴、下划线嘴（9）
        KaomojiItem("(*ﾟーﾟ)", KaomojiGroup.DASH),
        KaomojiItem("(・_ゝ・)", KaomojiGroup.DASH),
        KaomojiItem("( ´_ゝ`)", KaomojiGroup.DASH),
        KaomojiItem("(´_っ`)", KaomojiGroup.DASH),
        KaomojiItem("(`_っ´)", KaomojiGroup.DASH),
        KaomojiItem("( ´ー`)", KaomojiGroup.DASH),
        KaomojiItem("(`ー´)", KaomojiGroup.DASH),
        KaomojiItem("¯\\_(ツ)_/¯", KaomojiGroup.DASH),
        KaomojiItem("(・ー・)", KaomojiGroup.DASH),
        // ---- 其他（37）
        KaomojiItem("吁~~~~　　rnm，退钱！\n 　　　/　　　/ \n(　ﾟ 3ﾟ) `ー´) `д´) `д´)", KaomojiGroup.OTHER, label = "大嘘"),
        KaomojiItem("(　ﾟ 3ﾟ)", KaomojiGroup.OTHER),
        KaomojiItem("(＾o＾)ﾉ", KaomojiGroup.OTHER),
        KaomojiItem("ﾟÅﾟ)", KaomojiGroup.OTHER),
        KaomojiItem("₍₍(ง`ᝫ´ )ว⁾", KaomojiGroup.OTHER),
        KaomojiItem("ᕕ( ᐛ )ᕗ", KaomojiGroup.OTHER),
        KaomojiItem("(´ρ`)", KaomojiGroup.OTHER),
        KaomojiItem("σ( ᑒ )", KaomojiGroup.OTHER),
        KaomojiItem("↙(`ヮ´ )↗", KaomojiGroup.OTHER),
        KaomojiItem("( `ᵂ´)", KaomojiGroup.OTHER),
        KaomojiItem("(´^｀)", KaomojiGroup.OTHER),
        KaomojiItem("=͟͟͞͞( 'ヮ' 三 'ヮ' =͟͟͞͞)", KaomojiGroup.OTHER),
        KaomojiItem("( *ﾟ∇ﾟ)", KaomojiGroup.OTHER),
        KaomojiItem("( ﾟᯅ 。)", KaomojiGroup.OTHER),
        KaomojiItem("( ﾟπ 。)", KaomojiGroup.OTHER),
        KaomojiItem("/(◕‿‿◕)\\", KaomojiGroup.OTHER),
        KaomojiItem("･ﾟ( ﾉヮ´ )", KaomojiGroup.OTHER),
        KaomojiItem("(`ゥ´ )", KaomojiGroup.OTHER),
        KaomojiItem("(`ヮ´)", KaomojiGroup.OTHER),
        KaomojiItem("(;´ヮ`)7", KaomojiGroup.OTHER),
        KaomojiItem("乚(`ヮ´ ﾐэ)Э三三", KaomojiGroup.OTHER),
        KaomojiItem("(￣∇￣)", KaomojiGroup.OTHER),
        KaomojiItem("(￣3￣)", KaomojiGroup.OTHER),
        KaomojiItem("(￣ｰ￣)", KaomojiGroup.OTHER),
        KaomojiItem("(￣.￣)", KaomojiGroup.OTHER),
        KaomojiItem("(￣皿￣)", KaomojiGroup.OTHER),
        KaomojiItem("(￣艸￣)", KaomojiGroup.OTHER),
        KaomojiItem("(￣︿￣)", KaomojiGroup.OTHER),
        KaomojiItem("(￣︶￣)", KaomojiGroup.OTHER),
        KaomojiItem("Y( ᐛ )Y", KaomojiGroup.OTHER),
        KaomojiItem("⁽´°`⁾", KaomojiGroup.OTHER),
        KaomojiItem("⁽ ^ᐜ^⁾", KaomojiGroup.OTHER),
        KaomojiItem("⁽ ˆ꒳ˆ⁾", KaomojiGroup.OTHER),
        KaomojiItem("⁽ ˇᐜˇ⁾", KaomojiGroup.OTHER),
        KaomojiItem("⁽ ˙³˙⁾", KaomojiGroup.OTHER),
        KaomojiItem("₍˄·͈༝·͈˄₎◞", KaomojiGroup.OTHER),
        KaomojiItem("( ` ・´)", KaomojiGroup.OTHER),
    )

    /**
     * 「常用」24 条，按**实测频次**排（不是拍脑袋）：
     * 抓综合版 3 页 + 6 个热串第一页共 31,252 字正文，命中 61 种 295 次，这是前 24 名。
     * `( ﾟ∀。)` 以 63 次居首。为什么正好 24 条：手机 3 列时是 8 行，一屏放得下。
     */
    val COMMON: List<String> = listOf(
        "( ﾟ∀。)",
        "(　ﾟ 3ﾟ)",
        "( ´_ゝ`)",
        "(つд⊂)",
        "ﾟ∀ﾟ)σ",
        "(・_ゝ・)",
        "σ`∀´)",
        "(`ヮ´)",
        "(｀･ω･)",
        "(=ﾟωﾟ)=",
        "(´ﾟДﾟ`)",
        "(`ε´ )",
        "(´ρ`)",
        "ᕕ( ﾟ∀。)ᕗ",
        "( ｣ﾟДﾟ)｣＜",
        "( `д´)",
        "( ﾟ∀ﾟ)",
        "(`ヮ´ )σ`∀´) ﾟ∀ﾟ)σ",
        "(・∀・)",
        "ᕕ( ᐛ )ᕗ",
        "|∀ﾟ",
        "( *ﾟ∇ﾟ)",
        "|ω・´)",
        "(╬ﾟдﾟ)",
    )

    /**
     * 面板里的最终顺序：**收藏 → 自建 → 常用 → 按嘴型 → [trailing]**。
     *
     * 全程按 [KaomojiItem.key] 去重，所以收藏过的条目不会在自己的组里再出现一次；
     * 也没有任何分组标题，只有顺序。
     *
     * [trailing] 是单字符与装饰件（可拼合的零件）：默认排在最后，但**也能收藏**——
     * 收藏之后同样会跑到最前面，不然用户点了星标却什么都没发生。
     */
    fun ordered(
        favorites: Set<String>,
        custom: List<KaomojiItem>,
        trailing: List<KaomojiItem> = emptyList(),
    ): List<KaomojiItem> {
        val out = LinkedHashMap<String, KaomojiItem>()
        BUILT_IN.forEach { if (it.key in favorites) out[it.key] = it }
        custom.forEach { if (it.key in favorites) out[it.key] = it }
        trailing.forEach { if (it.key in favorites) out[it.key] = it }
        custom.forEach { out.putIfAbsent(it.key, it) }
        val byKey = BUILT_IN.associateBy { it.key }
        COMMON.forEach { raw -> byKey[normalize(raw)]?.let { out.putIfAbsent(it.key, it) } }
        BUILT_IN.forEach { out.putIfAbsent(it.key, it) }
        trailing.forEach { out.putIfAbsent(it.key, it) }
        return out.values.toList()
    }
}

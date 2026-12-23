package com.qihaodao.xdnmb.ui.components

/**
 * 单栏串详情（compact）第二栏的显示方案（下一版本 #1）。
 *
 * 第二栏把「已载入 X / Y 条回应」「第 X / Y 页」「载入第 N 页」压进同一条 48dp 可点区里：
 *  - 多页串：页码是一个带底衬的入口，点开现有跳页对话框；
 *  - 只有 startPage > 1 才给「载入第 N-1 页 / 上一页 / 向上箭头」入口；
 *  - 单页串只留计数，不显示「第 1 / 1 页」。
 *
 * 这里只放**纯决策与文案**，不依赖 Compose：Composable 侧用真实字体量出各候选文案的宽度，
 * 再交给 [planCompactReplyBar] 选档位。这样窄屏 / 大字号 / 系统大字叠加时的退让顺序
 * 可以单测，不必依赖 Compose UI test 基础设施。
 *
 * 退让顺序（与已确认的 `紧凑顶栏-v2.png` 一致）：
 *  全称计数 → 短计数 → 短页码 → 「上一页」→ 极端（向上箭头 + 只留当前页 + 省略计数）。
 *
 * 大字号（应用字号 / 系统字体放大叠加后超过 [CompactReplyBarMetrics.LARGE_FONT_SCALE]）会额外
 * 预留 [CompactReplyBarMetrics.LARGE_FONT_COMFORT_MARGIN_DP] 的呼吸空间：所以 480dp / 160% 时
 * 先把计数缩成「38 / 228 条」而页码、上一页仍全称；320dp / 160% 才依次缩成「上一页 / 3 / 12 /
 * 38 / 228 条」——与已确认视觉的两档样例一致。
 *
 * 触控区不参与退让：上一页按钮 / 页码入口 / 向上箭头都保持至少 48dp 高（宽也至少 48dp）。
 */
enum class CompactEarlierDisplay {
    /** 没有上一页入口（单页，或 startPage == 1）。 */
    NONE,

    /** 「载入第 N-1 页」。 */
    FULL,

    /** 「上一页」。 */
    SHORT,

    /** 向上箭头图标（仍按 48dp 触控区，读屏保留完整目标）。 */
    ICON,
}

enum class CompactPageDisplay {
    /** 单页串：不显示页码，更不显示「1 / 1」。 */
    NONE,

    /** 「第 X / Y 页」。 */
    FULL,

    /** 「X / Y」。 */
    SHORT,

    /** 只留当前页「X」。 */
    CURRENT,
}

enum class CompactCountDisplay {
    /** 「已载入 X / Y 条回应」。 */
    FULL,

    /** 「X / Y 条」。 */
    SHORT,

    /** 极端退让：视觉上省略计数（读屏仍在页码入口的语义里保留完整计数）。 */
    HIDDEN,
}

data class CompactReplyBarPlan(
    val earlier: CompactEarlierDisplay,
    val page: CompactPageDisplay,
    val count: CompactCountDisplay,
)

/**
 * 第二栏的尺寸常量。Composable 与纯函数共用同一组值，避免「量宽时一套、排版时另一套」。
 * 视觉规格：第二栏 12sp，左右各留 8–9dp；文字底衬约 22dp；可点区至少 48dp 高。
 */
object CompactReplyBarMetrics {
    /** 第二栏左右外边距。 */
    const val SIDE_PADDING_DP = 8f

    /** 「载入第 N 页 / 上一页」文字左右内边距（整块都可点，48dp 高）。 */
    const val EARLIER_HORIZONTAL_PADDING_DP = 6f

    /** 上一页文字按钮的最小宽度（保持 48dp 触控区）。 */
    const val EARLIER_MIN_WIDTH_DP = 48f

    /** 向上箭头 IconButton 的宽度（48dp 触控区）。 */
    const val ICON_WIDTH_DP = 48f

    /** 页码底衬左右内边距；竖向 5dp + 12sp 行高 ≈ 22dp（大字号时自然变高）。 */
    const val PAGE_HORIZONTAL_PADDING_DP = 8f

    /**
     * 左组内部（上一页 → 页码）与右侧计数之间至少保留的间距。
     * 已确认视觉里上一页文字到页码底衬约 6.5–7dp；取 6dp 给 320dp 全称方案留出余量。
     */
    const val GROUP_GAP_DP = 6f

    /** 超过这个有效字号倍率（应用字号 × 系统字体倍率）时进入大字号档，多预留呼吸空间。 */
    const val LARGE_FONT_SCALE = 1.25f

    /** 大字号档在常规左右留白之外再预留的呼吸空间，避免大字撑满后贴边（见 KDoc 的两档样例）。 */
    const val LARGE_FONT_COMFORT_MARGIN_DP = 32f
}

/**
 * 候选文案在当前字体 / 字号下的实测宽度（dp，只含文字本身，不含内边距与间距）。
 * 由 Composable 用 `TextMeasurer` 量出后传入；单测可用手算 / 截图量出的近似值。
 */
data class CompactReplyBarWidths(
    val earlierFull: Float = 0f,
    val earlierShort: Float = 0f,
    val pageFull: Float = 0f,
    val pageShort: Float = 0f,
    val pageCurrent: Float = 0f,
    val countFull: Float = 0f,
    val countShort: Float = 0f,
    /** 「正在载入…」的宽度（加载时占据右侧计数位）。 */
    val loadingText: Float = 0f,
)

/**
 * 选择第二栏的显示档位。
 *
 * @param availableWidthDp 第二栏可用总宽度（含左右 [CompactReplyBarMetrics.SIDE_PADDING_DP]）。
 * @param widths 各候选文案的实测宽度。
 * @param hasEarlier 是否显示「载入第 N-1 页」：仅 `startPage > 1`。
 * @param hasPage 是否可跳页：`totalPages > 1`。为 false 时按单页串处理，只留计数。
 * @param loading 正在加载：右侧显示「正在载入…」（极端省略计数时并入读屏描述）。
 * @param effectiveFontScale 有效字号倍率（应用字号 × 系统字体倍率）。
 */
fun planCompactReplyBar(
    availableWidthDp: Float,
    widths: CompactReplyBarWidths,
    hasEarlier: Boolean,
    hasPage: Boolean,
    loading: Boolean,
    effectiveFontScale: Float,
): CompactReplyBarPlan {
    val usable = (availableWidthDp - 2f * CompactReplyBarMetrics.SIDE_PADDING_DP).coerceAtLeast(0f)

    val large = effectiveFontScale > CompactReplyBarMetrics.LARGE_FONT_SCALE
    // 单页只按能否放下计数判断；多页在大字号下留出呼吸空间（已确认视觉的 480dp / 160% 样例）。
    val fitBudget = (
        usable - if (large) CompactReplyBarMetrics.LARGE_FONT_COMFORT_MARGIN_DP else 0f
        ).coerceAtLeast(0f)

    // 单页串不显示 1 / 1；只有计数时按能否放下决定全称 / 短计数。
    // 但 startPage > 1 的历史位置即使 totalPages 暂时算成 1，也必须保留「载入上一页」，
    // 否则旧位置落在已消失的页上时只剩下拉刷新一条路。
    if (!hasPage) {
        if (!hasEarlier) {
            val count = if (widths.countFull <= usable) CompactCountDisplay.FULL else CompactCountDisplay.SHORT
            return CompactReplyBarPlan(
                earlier = CompactEarlierDisplay.NONE,
                page = CompactPageDisplay.NONE,
                count = count,
            )
        }
        val noPageCandidates = listOf(
            CompactReplyBarPlan(CompactEarlierDisplay.FULL, CompactPageDisplay.NONE, CompactCountDisplay.FULL),
            CompactReplyBarPlan(CompactEarlierDisplay.FULL, CompactPageDisplay.NONE, CompactCountDisplay.SHORT),
            CompactReplyBarPlan(CompactEarlierDisplay.SHORT, CompactPageDisplay.NONE, CompactCountDisplay.SHORT),
            CompactReplyBarPlan(CompactEarlierDisplay.ICON, CompactPageDisplay.NONE, CompactCountDisplay.HIDDEN),
        )
        return noPageCandidates.firstOrNull {
            compactReplyBarContentWidth(it, widths, hasEarlier, hasPage, loading) <= fitBudget
        } ?: noPageCandidates.last()
    }

    val candidates = buildList {
        if (hasEarlier) {
            add(CompactReplyBarPlan(CompactEarlierDisplay.FULL, CompactPageDisplay.FULL, CompactCountDisplay.FULL))
            add(CompactReplyBarPlan(CompactEarlierDisplay.FULL, CompactPageDisplay.FULL, CompactCountDisplay.SHORT))
            add(CompactReplyBarPlan(CompactEarlierDisplay.FULL, CompactPageDisplay.SHORT, CompactCountDisplay.SHORT))
            add(CompactReplyBarPlan(CompactEarlierDisplay.SHORT, CompactPageDisplay.SHORT, CompactCountDisplay.SHORT))
            add(CompactReplyBarPlan(CompactEarlierDisplay.ICON, CompactPageDisplay.CURRENT, CompactCountDisplay.HIDDEN))
        } else {
            add(CompactReplyBarPlan(CompactEarlierDisplay.NONE, CompactPageDisplay.FULL, CompactCountDisplay.FULL))
            add(CompactReplyBarPlan(CompactEarlierDisplay.NONE, CompactPageDisplay.FULL, CompactCountDisplay.SHORT))
            add(CompactReplyBarPlan(CompactEarlierDisplay.NONE, CompactPageDisplay.SHORT, CompactCountDisplay.SHORT))
            add(CompactReplyBarPlan(CompactEarlierDisplay.NONE, CompactPageDisplay.CURRENT, CompactCountDisplay.HIDDEN))
        }
    }
    return candidates.firstOrNull {
        compactReplyBarContentWidth(it, widths, hasEarlier, hasPage, loading) <= fitBudget
    } ?: candidates.last()
}

/**
 * 某个方案在第二栏里需要的内容宽度（dp，不含左右外边距，含按钮内边距与最小触控宽度）。
 * 仅用于选择档位，也方便单测直接核对边界。
 */
fun compactReplyBarContentWidth(
    plan: CompactReplyBarPlan,
    widths: CompactReplyBarWidths,
    hasEarlier: Boolean,
    hasPage: Boolean,
    loading: Boolean,
): Float {
    val leftParts = mutableListOf<Float>()
    if (hasEarlier && plan.earlier != CompactEarlierDisplay.NONE) {
        leftParts += when (plan.earlier) {
            CompactEarlierDisplay.FULL -> maxOf(
                CompactReplyBarMetrics.EARLIER_MIN_WIDTH_DP,
                widths.earlierFull + 2f * CompactReplyBarMetrics.EARLIER_HORIZONTAL_PADDING_DP,
            )
            CompactEarlierDisplay.SHORT -> maxOf(
                CompactReplyBarMetrics.EARLIER_MIN_WIDTH_DP,
                widths.earlierShort + 2f * CompactReplyBarMetrics.EARLIER_HORIZONTAL_PADDING_DP,
            )
            CompactEarlierDisplay.ICON -> CompactReplyBarMetrics.ICON_WIDTH_DP
            CompactEarlierDisplay.NONE -> 0f
        }
    }
    if (hasPage) {
        val pageTextWidth = when (plan.page) {
            CompactPageDisplay.FULL -> widths.pageFull
            CompactPageDisplay.SHORT -> widths.pageShort
            CompactPageDisplay.CURRENT -> widths.pageCurrent
            CompactPageDisplay.NONE -> 0f
        }
        if (plan.page != CompactPageDisplay.NONE) {
            leftParts += pageTextWidth + 2f * CompactReplyBarMetrics.PAGE_HORIZONTAL_PADDING_DP
        }
    }
    val left = leftParts.sum() +
        CompactReplyBarMetrics.GROUP_GAP_DP * (leftParts.size - 1).coerceAtLeast(0)

    val right = when {
        plan.count == CompactCountDisplay.HIDDEN -> 0f
        // 单页串始终显示计数；「正在载入…」只替换多页串的右侧计数位。
        loading && hasPage -> widths.loadingText
        plan.count == CompactCountDisplay.FULL -> widths.countFull
        else -> widths.countShort
    }
    return left + right + if (leftParts.isNotEmpty() && right > 0f) CompactReplyBarMetrics.GROUP_GAP_DP else 0f
}

// ---------------------------------------------------------------- 文案（读屏与视觉共用一处口径）

/** 加载中右侧文案。 */
const val COMPACT_LOADING_TEXT = "正在载入…"

/** 完整计数文案：读屏、窄屏短计数与极端省略时的语义都用这一句。 */
fun compactFullCountText(loadedCount: Int, totalCount: Int): String =
    "已载入 $loadedCount / $totalCount 条回应"

fun compactCountText(loadedCount: Int, totalCount: Int, display: CompactCountDisplay): String =
    when (display) {
        CompactCountDisplay.FULL -> compactFullCountText(loadedCount, totalCount)
        CompactCountDisplay.SHORT -> "$loadedCount / $totalCount 条"
        CompactCountDisplay.HIDDEN -> ""
    }

/** 页码入口的可见文案。`NONE` 仅在单页串出现（不显示 1 / 1）。 */
fun compactPageText(currentPage: Int, totalPages: Int, display: CompactPageDisplay): String =
    when (display) {
        CompactPageDisplay.FULL -> "第 $currentPage / $totalPages 页"
        CompactPageDisplay.SHORT -> "$currentPage / $totalPages"
        CompactPageDisplay.CURRENT -> "$currentPage"
        CompactPageDisplay.NONE -> ""
    }

/** 上一页入口的可见文案（`ICON` 时由箭头图标承担，文字为空）。 */
fun compactEarlierText(startPage: Int, display: CompactEarlierDisplay): String =
    when (display) {
        CompactEarlierDisplay.FULL -> "载入第 ${startPage - 1} 页"
        CompactEarlierDisplay.SHORT -> "上一页"
        CompactEarlierDisplay.ICON, CompactEarlierDisplay.NONE -> ""
    }

/** 上一页入口的读屏目标：即使缩成「上一页」或向上箭头，也报完整目的页。 */
fun compactEarlierDescription(startPage: Int): String = "载入第 ${startPage - 1} 页"

/**
 * 页码入口的读屏描述。
 *
 * 极端退让把计数省略掉时 [includeCount] = true，把完整计数挂在页码入口上，
 * 保证读屏仍能听到「第 X 页，共 Y 页」和「已载入 X / Y 条回应」；加载中再加「正在载入」。
 */
fun compactPageContentDescription(
    currentPage: Int,
    totalPages: Int,
    fullCountText: String,
    includeCount: Boolean,
    loading: Boolean,
): String = buildString {
    append("第 $currentPage 页，共 $totalPages 页，点按打开跳页")
    if (includeCount) {
        append("；")
        if (loading) append("正在载入，")
        append(fullCountText)
    }
}

/** 右侧「正在载入…」在视觉上替代计数时，读屏仍把完整计数带上。 */
fun compactLoadingDescription(fullCountText: String): String = "正在载入，$fullCountText"

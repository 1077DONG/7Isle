package com.qihaodao.xdnmb.ui.content

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.store.ThemePalette
import com.qihaodao.xdnmb.ui.theme.paletteTokens

/*
 * 链接蓝 / 引用绿不再是写死的单色：它们按配色与深浅从 LocalAppColors 取
 * （Token表-v3 的 semantic.link / semantic.quote）。[parsePostContent] 的默认值用海青浅色，
 * 只给不在主题里的调用（纯文本摘要）与单测兜底；界面调用点必须把当前配色传进来。
 */

sealed interface LinkAction {
    /** 跳到本串内的某条回应 */
    data class Ref(val postId: Long) : LinkAction

    /** 打开另一个串（站内串链接） */
    data class OpenThread(val tid: Long) : LinkAction

    /**
     * 正文里裸着的长数字（帖号）。**先判定它是串首还是一条回应再决定去向**（1.2.2a）。
     *
     * 为什么要与 [OpenThread] 分开：串链接是明确的「这是一个串」，
     * 而裸数字只是「这是一个号码」——早期直接当串号打开，号码其实是回应时
     * 就会打开一个不存在的串、给用户一个报错页。现在由界面侧统一判定。
     */
    data class OpenPostNo(val no: Long) : LinkAction

    /** 其余链接一律交给系统浏览器 */
    data class OpenUrl(val url: String) : LinkAction
}

data class Clickable(val start: Int, val end: Int, val action: LinkAction)

data class ParsedContent(
    val text: AnnotatedString,
    val clickables: List<Clickable> = emptyList(),
    val inlineImages: List<String> = emptyList(),
    /** [h]…[/h] 防剧透区段，渲染成可点开小黑条 */
    val hiddenRanges: List<IntRange> = emptyList(),
) {
    val isEmpty: Boolean get() = text.text.isBlank() && inlineImages.isEmpty()

    companion object {
        val Empty = ParsedContent(AnnotatedString(""))
    }
}

private data class Style(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val color: Color? = null,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val href: String? = null,
    val quoteColor: Boolean = false,
    /** <small>：骰子结果里的范围就是这种，字号收一档 */
    val small: Boolean = false,
)

private data class Run(val text: String, val style: Style)

/**
 * 正文颜色表。
 *
 * 前 16 个是手工调过的常用色：站点给的是最土的纯色（`blue` = #0000FF、`lime` = #00FF00），
 * 直接铺在深色背景上会刺眼，所以按 Material 的色阶压暗/提纯过。
 *
 * 其余取自 CSS 标准色名（1.3.1d 补齐）。岛上允许正文与饼干写任意 CSS 颜色名，
 * 常见的是 `<font color="MediumTurquoise">`、`DeepPink` 这类，只认十来个名字时
 * 剩下的会**静默失效**——用户看到的就是「别人那串有颜色，我这串没有」。
 * 这些按亮度做了可读性钳制（见 [cssColor]），避免纯白/纯黄在浅色底上消失。
 */
private val COLOR_NAMES: Map<String, Color> by lazy {
    buildMap {
    put("red", Color(0xFFD32F2F))
    put("green", Color(0xFF2E7D32))
    put("blue", Color(0xFF1565C0))
    put("deepskyblue", Color(0xFF00B0FF))
    put("orange", Color(0xFFEF6C00))
    put("purple", Color(0xFF6A1B9A))
    put("gray", Color(0xFF757575))
    put("grey", Color(0xFF757575))
    put("black", Color(0xFF000000))
    put("white", Color(0xFFFFFFFF))
    put("yellow", Color(0xFFF9A825))
    put("pink", Color(0xFFD81B60))
    put("brown", Color(0xFF5D4037))
    put("cyan", Color(0xFF00838F))
    put("magenta", Color(0xFFC2185B))
    put("lime", Color(0xFF7CB342))
    putAll(CSS_COLOR_HEX.mapValues { (_, hex) -> cssColor(hex) })
    }
}

/**
 * CSS 标准色名 → 十六进制。只列浏览器认识的那一套（含 X11 的 `grey` 写法）。
 * 大小写无关：查表前统一小写。
 */
private val CSS_COLOR_HEX: Map<String, String> = mapOf(
    "aliceblue" to "F0F8FF", "antiquewhite" to "FAEBD7", "aqua" to "00FFFF",
    "aquamarine" to "7FFFD4", "azure" to "F0FFFF", "beige" to "F5F5DC",
    "bisque" to "FFE4C4", "blanchedalmond" to "FFEBCD", "blueviolet" to "8A2BE2",
    "burlywood" to "DEB887", "cadetblue" to "5F9EA0", "chartreuse" to "7FFF00",
    "chocolate" to "D2691E", "coral" to "FF7F50", "cornflowerblue" to "6495ED",
    "cornsilk" to "FFF8DC", "crimson" to "DC143C", "darkblue" to "00008B",
    "darkcyan" to "008B8B", "darkgoldenrod" to "B8860B", "darkgray" to "A9A9A9",
    "darkgreen" to "006400", "darkgrey" to "A9A9A9", "darkkhaki" to "BDB76B",
    "darkmagenta" to "8B008B", "darkolivegreen" to "556B2F", "darkorange" to "FF8C00",
    "darkorchid" to "9932CC", "darkred" to "8B0000", "darksalmon" to "E9967A",
    "darkseagreen" to "8FBC8F", "darkslateblue" to "483D8B", "darkslategray" to "2F4F4F",
    "darkslategrey" to "2F4F4F", "darkturquoise" to "00CED1", "darkviolet" to "9400D3",
    "deeppink" to "FF1493", "dimgray" to "696969", "dimgrey" to "696969",
    "dodgerblue" to "1E90FF", "firebrick" to "B22222", "floralwhite" to "FFFAF0",
    "forestgreen" to "228B22", "fuchsia" to "FF00FF", "gainsboro" to "DCDCDC",
    "ghostwhite" to "F8F8FF", "gold" to "FFD700", "goldenrod" to "DAA520",
    "greenyellow" to "ADFF2F", "honeydew" to "F0FFF0", "hotpink" to "FF69B4",
    "indianred" to "CD5C5C", "indigo" to "4B0082", "ivory" to "FFFFF0",
    "khaki" to "F0E68C", "lavender" to "E6E6FA", "lavenderblush" to "FFF0F5",
    "lawngreen" to "7CFC00", "lemonchiffon" to "FFFACD", "lightblue" to "ADD8E6",
    "lightcoral" to "F08080", "lightcyan" to "E0FFFF", "lightgoldenrodyellow" to "FAFAD2",
    "lightgray" to "D3D3D3", "lightgreen" to "90EE90", "lightgrey" to "D3D3D3",
    "lightpink" to "FFB6C1", "lightsalmon" to "FFA07A", "lightseagreen" to "20B2AA",
    "lightskyblue" to "87CEFA", "lightslategray" to "778899", "lightslategrey" to "778899",
    "lightsteelblue" to "B0C4DE", "lightyellow" to "FFFFE0", "limegreen" to "32CD32",
    "linen" to "FAF0E6", "maroon" to "800000", "mediumaquamarine" to "66CDAA",
    "mediumblue" to "0000CD", "mediumorchid" to "BA55D3", "mediumpurple" to "9370DB",
    "mediumseagreen" to "3CB371", "mediumslateblue" to "7B68EE",
    "mediumspringgreen" to "00FA9A", "mediumturquoise" to "48D1CC",
    "mediumvioletred" to "C71585", "midnightblue" to "191970", "mintcream" to "F5FFFA",
    "mistyrose" to "FFE4E1", "moccasin" to "FFE4B5", "navajowhite" to "FFDEAD",
    "navy" to "000080", "oldlace" to "FDF5E6", "olive" to "808000",
    "olivedrab" to "6B8E23", "orangered" to "FF4500", "orchid" to "DA70D6",
    "palegoldenrod" to "EEE8AA", "palegreen" to "98FB98", "paleturquoise" to "AFEEEE",
    "palevioletred" to "DB7093", "papayawhip" to "FFEFD5", "peachpuff" to "FFDAB9",
    "peru" to "CD853F", "plum" to "DDA0DD", "powderblue" to "B0E0E6",
    "rebeccapurple" to "663399", "rosybrown" to "BC8F8F", "royalblue" to "4169E1",
    "saddlebrown" to "8B4513", "salmon" to "FA8072", "sandybrown" to "F4A460",
    "seagreen" to "2E8B57", "seashell" to "FFF5EE", "sienna" to "A0522D",
    "silver" to "C0C0C0", "skyblue" to "87CEEB", "slateblue" to "6A5ACD",
    "slategray" to "708090", "slategrey" to "708090", "snow" to "FFFAFA",
    "springgreen" to "00FF7F", "steelblue" to "4682B4", "tan" to "D2B48C",
    "teal" to "008080", "thistle" to "D8BFD8", "tomato" to "FF6347",
    "turquoise" to "40E0D0", "violet" to "EE82EE", "wheat" to "F5DEB3",
    "whitesmoke" to "F5F5F5", "yellowgreen" to "9ACD32",
)

/**
 * 把 CSS 色名转成能用的颜色，并做一次可读性钳制。
 *
 * 为什么需要钳制：正文颜色是按「字色」用的，而 `ivory`、`lightyellow`、`snow`
 * 这类颜色在浅色主题下等于隐形。判定用感知亮度，超过阈值就整体压暗，
 * 深色主题下也不会因此变得看不清（压暗后的浅色仍比背景亮）。
 */
private fun cssColor(hex: String): Color {
    val v = hex.toLongOrNull(16) ?: return Color.Unspecified
    var r = (v shr 16 and 0xFF).toInt()
    var g = (v shr 8 and 0xFF).toInt()
    var b = (v and 0xFF).toInt()
    val luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
    if (luminance > 0.72f) {
        r = (r * 0.58f).toInt()
        g = (g * 0.58f).toInt()
        b = (b * 0.58f).toInt()
    }
    return Color(0xFF000000 or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
}

private val REF_REGEX = Regex("""[>＞]{0,3}No\.(\d{4,})""")

/**
 * 注意：调用方已经把尖括号剥掉了，传进来的是「标签内部」的文本
 * （例如 `br /`、`font color="#789922"`、`/font`），
 * 所以这里不能再要求末尾出现 `>`，否则所有标签都会匹配失败、
 * 以原文形式留在正文里。
 */
private val TAG_REGEX = Regex("""^\s*(/)?\s*([a-zA-Z][a-zA-Z0-9]*)((?:\s+[^>]*?)?)\s*/?\s*$""")

/**
 * 紧贴 `<br>` 的源码换行（1.3.3）。
 *
 * 站点正文里的换行是「`<br />` + 一个源码换行」：前者被解析成 `\n`，后者作为文本节点
 * 又被原样保留，一个回车于是变成两个换行，段间距整体翻倍。
 * 只丢掉**紧贴 `<br>`** 的那一个换行；纯文本里的 `\n` 一律不动——否则没有 `<br>` 的老帖
 * 会挤成一行。
 */
private val BR_TRAILING_BREAK = Regex("""<br\s*/?>[ \t]*\r?\n""", RegexOption.IGNORE_CASE)
private val BR_LEADING_BREAK = Regex("""\r?\n[ \t]*(?=<br)""", RegexOption.IGNORE_CASE)

/** 把「`<br>` + 源码换行」归一成单纯的 `<br>`。 */
internal fun normalizeBreaks(html: String): String =
    html.replace(BR_TRAILING_BREAK, "<br>").replace(BR_LEADING_BREAK, "")

/**
 * 解析站点正文 HTML。
 *
 * @param linkColor 链接蓝：`<a>` 没有作者指定色、裸网址、裸帖号用。作者显式指定颜色时仍用作者的。
 * @param quoteColor 引用绿：`>>No.xxxx` 引用用。默认取海青浅色，界面应传当前配色的
 *   `LocalAppColors.current.link` / `.quote`。
 */
fun parsePostContent(
    html: String?,
    linkColor: Color = paletteTokens(ThemePalette.SEA).light.semantic.link,
    quoteColor: Color = paletteTokens(ThemePalette.SEA).light.semantic.quote,
): ParsedContent {
    val source = normalizeBreaks(html.orEmpty())
    if (source.isBlank()) return ParsedContent.Empty

    val runs = ArrayList<Run>(32)
    val buffer = StringBuilder()
    val stack = ArrayDeque<Style>()
    val inlineImages = ArrayList<String>(2)
    val hiddenRanges = ArrayList<IntRange>(2)
    var hiddenStart: Int? = null
    var style = Style()

    fun flush() {
        if (buffer.isEmpty()) return
        runs.add(Run(buffer.toString(), style))
        buffer.setLength(0)
    }

    /** 当前已产出的正文长度（用于记录防剧透区段） */
    fun emittedLength(): Int = runs.sumOf { it.text.length }

    fun beginHidden() {
        flush()
        hiddenStart = emittedLength()
    }

    fun endHidden() {
        flush()
        val start = hiddenStart
        if (start != null) {
            val end = emittedLength()
            if (end > start) hiddenRanges.add(start until end)
        }
        hiddenStart = null
    }

    /**
     * 追加正文，并处理防剧透标记 [h]…[/h]。
     * 标记本身不进入正文（与网页版行为一致：整段替换成小黑条）。
     */
    fun emitText(raw: String) {
        var i = 0
        while (i < raw.length) {
            val open = raw.indexOf(HIDDEN_OPEN, i)
            val close = raw.indexOf(HIDDEN_CLOSE, i)
            val next = when {
                open < 0 -> close
                close < 0 -> open
                else -> minOf(open, close)
            }
            if (next < 0) {
                appendEntities(buffer, raw.substring(i))
                return
            }
            appendEntities(buffer, raw.substring(i, next))
            if (next == open) {
                beginHidden()
                i = next + HIDDEN_OPEN.length
            } else {
                endHidden()
                i = next + HIDDEN_CLOSE.length
            }
        }
    }

    var index = 0
    while (index < source.length) {
        val lt = source.indexOf('<', index)
        if (lt < 0) {
            emitText(source.substring(index))
            break
        }
        if (lt > index) {
            emitText(source.substring(index, lt))
        }
        val gt = source.indexOf('>', lt)
        if (gt < 0) {
            emitText(source.substring(lt))
            break
        }
        val rawTag = source.substring(lt + 1, gt)
        val match = TAG_REGEX.matchEntire(rawTag.trim())
        if (match == null) {
            // 不是可识别的标签，按纯文本处理
            appendEntities(buffer, "<$rawTag>")
            index = gt + 1
            continue
        }

        val closing = match.groupValues[1].isNotEmpty()
        val name = match.groupValues[2].lowercase()
        val attrs = match.groupValues[3]

        if (closing) {
            flush()
            if (stack.isNotEmpty()) style = stack.removeLast()
        } else {
            when (name) {
                "br" -> {
                    flush()
                    buffer.append('\n')
                }
                "img" -> {
                    flush()
                    val src = attr(attrs, "src")
                    NmbApi.absolutize(src)?.let { inlineImages.add(it) }
                }
                "a" -> {
                    flush()
                    stack.addLast(style)
                    style = style.copy(
                        href = NmbApi.absolutize(attr(attrs, "href")),
                        underline = true,
                    )
                }
                "font" -> {
                    flush()
                    stack.addLast(style)
                    val color = parseColor(attr(attrs, "color"))
                    style = style.copy(
                        color = color ?: style.color,
                        quoteColor = isQuoteColor(attr(attrs, "color")) || style.quoteColor,
                    )
                }
                "span" -> {
                    flush()
                    stack.addLast(style)
                    val css = attr(attrs, "style")
                    val color = css?.let { parseCssColor(it) }
                    style = style.copy(
                        color = color ?: style.color,
                        quoteColor = style.quoteColor || (css?.let { isQuoteColor(it) } == true),
                        bold = style.bold || css?.contains("bold", true) == true,
                    )
                }
                "strong", "b" -> {
                    flush(); stack.addLast(style); style = style.copy(bold = true)
                }
                "em", "i" -> {
                    flush(); stack.addLast(style); style = style.copy(italic = true)
                }
                "u" -> {
                    flush(); stack.addLast(style); style = style.copy(underline = true)
                }
                "del", "s", "strike" -> {
                    flush(); stack.addLast(style); style = style.copy(strike = true)
                }
                "small" -> {
                    // 服务端投掷骰子后，范围是包在 <small> 里的
                    flush(); stack.addLast(style); style = style.copy(small = true)
                }
                "div", "p", "li", "tr" -> {
                    flush()
                    if (buffer.isEmpty() && (runs.isEmpty() || runs.last().text.endsWith("\n"))) {
                        // 块级标签开头，避免多余空行
                    }
                }
                else -> {
                    // 其他标签直接忽略
                }
            }
        }
        index = gt + 1
    }
    flush()
    // 没收尾的 [h] 一直隐藏到结尾
    if (hiddenStart != null) endHidden()

    if (runs.isEmpty() && inlineImages.isEmpty()) return ParsedContent.Empty

    val builder = AnnotatedString.Builder()
    for (run in runs) {
        val start = builder.length
        builder.append(run.text)
        val s = run.style
        if (s.bold || s.italic || s.color != null || s.underline || s.strike || s.small) {
            builder.addStyle(
                SpanStyle(
                    fontWeight = if (s.bold) FontWeight.SemiBold else null,
                    fontStyle = if (s.italic) FontStyle.Italic else null,
                    color = s.color ?: Color.Unspecified,
                    fontSize = if (s.small) 0.84.em else TextUnit.Unspecified,
                    textDecoration = when {
                        s.strike -> TextDecoration.LineThrough
                        s.underline -> TextDecoration.Underline
                        else -> null
                    },
                ),
                start,
                builder.length,
            )
        }
    }

    val clickables = ArrayList<Clickable>()

    // 1. <a> 链接
    var cursor = 0
    for (run in runs) {
        val start = cursor
        val end = cursor + run.text.length
        cursor = end
        val href = run.style.href ?: continue
        clickables.add(Clickable(start, end, linkActionFor(href)))
        builder.addStyle(
            SpanStyle(color = run.style.color ?: linkColor),
            start,
            end,
        )
    }

    // 2. >>No.xxxx 引用
    // 注意：必须用 toAnnotatedString().text 取正文，Builder.toString() 返回的不是文本内容
    val plain = builder.toAnnotatedString().text
    for (m in REF_REGEX.findAll(plain)) {
        val id = m.groupValues[1].toLongOrNull() ?: continue
        if (clickables.any { it.start == m.range.first && it.end == m.range.last + 1 }) continue
        clickables.add(Clickable(m.range.first, m.range.last + 1, LinkAction.Ref(id)))
        builder.addStyle(
            SpanStyle(color = quoteColor, fontWeight = FontWeight.Medium),
            m.range.first,
            m.range.last + 1,
        )
    }

    // 3. 正文里裸着的网址
    // 站点**不会**把用户写的网址包成 <a>，网页版靠 JS 现场识别，接口里就是一段纯文本
    // （沙盒串里的探针 https://www.nmbxd.com/t/69512524 就是这种情况）。
    // 这一步要在裸串号**之前**做：整条网址应当是一个点击区，
    // 而不是被拆成只剩中间那串数字可点。
    val urlRanges = ArrayList<IntRange>(4)
    for (regex in listOf(SCHEME_URL, BARE_DOMAIN)) {
        for (m in regex.findAll(plain)) {
            val trimmed = m.value.trimEnd(*URL_TRAILING_TRIM)
            val start = m.range.first
            val end = start + trimmed.length
            if (end <= start) continue
            if (clickables.any { start < it.end && it.start < end }) continue
            if (urlRanges.any { start <= it.last && it.first <= end - 1 }) continue
            val url = if (SCHEME_PREFIX.containsMatchIn(trimmed)) {
                trimmed
            } else {
                // 裸域名（baidu.com）没有协议，补一个再交给系统，否则 Uri 解析不出 host
                "https://$trimmed"
            }
            clickables.add(Clickable(start, end, linkActionFor(url)))
            builder.addStyle(SpanStyle(color = linkColor), start, end)
            urlRanges.add(start until end)
        }
    }

    // 4. 正文里裸着的长数字，按帖号处理
    //    刻意**不**直接当成串号：这个数字完全可能只是某串里的一条回应，
    //    直接开串会撞上「该串不存在」（2026-10-16 定位）。先判定性质再决定去向，
    //    与 `>>No.xxxx` 那条路一致 —— 见 LinkAction.OpenPostNo。
    for (m in BARE_TID_REGEX.findAll(plain)) {
        val value = m.groupValues[1]
        if (looksLikeDate(value)) continue
        val no = value.toLongOrNull() ?: continue
        val start = m.range.first
        val end = m.range.last + 1
        // 已经被引用 / 链接 / 网址占住，或者与它们相交，就不要再抢
        if (clickables.any { start < it.end && it.start < end }) continue
        clickables.add(Clickable(start, end, LinkAction.OpenPostNo(no)))
        builder.addStyle(
            SpanStyle(color = linkColor, fontWeight = FontWeight.Medium),
            start,
            end,
        )
    }

    val finalText = trimBlankEdges(builder.toAnnotatedString(), clickables, hiddenRanges)
    return ParsedContent(
        text = finalText.text,
        clickables = finalText.clickables,
        inlineImages = inlineImages,
        hiddenRanges = finalText.hiddenRanges,
    )
}

private const val HIDDEN_OPEN = "[h]"
private const val HIDDEN_CLOSE = "[/h]"

private data class TrimResult(
    val text: AnnotatedString,
    val clickables: List<Clickable>,
    val hiddenRanges: List<IntRange>,
)

/** 去掉正文首尾多余空行，并同步修正可点击区间与防剧透区间。 */
private fun trimBlankEdges(
    source: AnnotatedString,
    clickables: List<Clickable>,
    hiddenRanges: List<IntRange>,
): TrimResult {
    val raw = source.text
    var start = 0
    while (start < raw.length && (raw[start] == '\n' || raw[start] == '\r' || raw[start] == ' ')) start++
    var end = raw.length
    while (end > start && (raw[end - 1] == '\n' || raw[end - 1] == '\r' || raw[end - 1] == ' ')) end--
    if (start == 0 && end == raw.length) {
        return TrimResult(source, clickables, hiddenRanges)
    }

    val sliced = source.subSequence(start, end)
    val shifted = clickables.mapNotNull { c ->
        val s = maxOf(c.start, start)
        val e = minOf(c.end, end)
        if (s >= e) null else Clickable(s - start, e - start, c.action)
    }
    val shiftedHidden = hiddenRanges.mapNotNull { r ->
        val s = maxOf(r.first, start)
        val e = minOf(r.last + 1, end)
        if (s >= e) null else (s - start) until (e - start)
    }
    return TrimResult(sliced, shifted, shiftedHidden)
}

private val THREAD_PATH = Regex("""(?:^|/)t/(\d+)(?:[/?#]|$)""")

/** 从 URL 里抠出主机名（小写，去掉端口与用户信息）。抠不出来返回 null。 */
private val URL_HOST = Regex("""^[a-zA-Z][a-zA-Z0-9+.\-]*://([^/?#]*)""")

private fun hostOf(url: String): String? =
    URL_HOST.find(url)
        ?.groupValues
        ?.getOrNull(1)
        ?.substringAfterLast('@')
        ?.substringBefore(':')
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() }

/**
 * 站内域名。两个都在用：`nmbxd.com` 会 301 到 `nmbxd1.com`，帖子里两种写法都有。
 */
private fun isSiteHost(host: String): Boolean =
    host == "nmbxd1.com" || host.endsWith(".nmbxd1.com") ||
        host == "nmbxd.com" || host.endsWith(".nmbxd.com")

/**
 * 决定一个 `<a href>` 该怎么打开。
 *
 * - **站内的串链接**（`/t/<串号>`）在应用内跳转；
 * - 其余一律交给系统浏览器，包括站内的非串页面——那些页面（用户系统、版块网页等）
 *   客户端没有对应界面，硬拦下来只会让用户出不去。
 */
private fun linkActionFor(url: String): LinkAction {
    val host = hostOf(url)
    // host 为 null 说明是个相对地址，那本来就是站内的
    if (host == null || isSiteHost(host)) {
        val tid = THREAD_PATH.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (tid != null) return LinkAction.OpenThread(tid)
    }
    return LinkAction.OpenUrl(url)
}

/**
 * 正文里裸着的长数字：8 位及以上，左右不能再接数字或字母
 * （否则 `a12345678b`、`1234567890` 这种会被切出一段来当成串号）。
 * 上限收到 12 位——再长就不像串号，更像订单号、哈希串之类。
 */
private val BARE_TID_REGEX = Regex("""(?<![0-9A-Za-z])(\d{8,12})(?![0-9A-Za-z])""")

/**
 * 带协议的网址。字符类只收 RFC 3986 允许的字符，
 * 中文、空格、全角标点天然被排除——中文句子里网址前后不加空格也不会把整句话吞掉。
 */
private val SCHEME_URL =
    Regex("""https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+""", RegexOption.IGNORE_CASE)

private val SCHEME_PREFIX = Regex("""^https?://""", RegexOption.IGNORE_CASE)

/**
 * 不带协议的裸域名，例如 `baidu.com`、`www.nmbxd.com/t/69512524`。
 *
 * 左边不能紧挨字母 / 数字 / `@` / `/` / `.`：前者说明它属于更长的单词，
 * `@` 说明是邮箱（点开邮箱没有意义），`/` 说明它已经在别的网址里了。
 * 顶级域用白名单，免得把 `1.5`、`v1.2` 这种当成域名。
 */
private val BARE_DOMAIN = Regex(
    """(?<![A-Za-z0-9@/\-.])""" +
        """(?:[A-Za-z0-9](?:[A-Za-z0-9\-]{0,61}[A-Za-z0-9])?\.)+""" +
        """(?:com|cn|net|org|io|cc|tv|info|xyz|top|site|app|dev|edu|gov|biz|me|fun|live|wiki)""" +
        """(?:/[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]*)?""",
    RegexOption.IGNORE_CASE,
)

/** 网址末尾常跟在句子里的标点，不该算进链接。 */
private val URL_TRAILING_TRIM = charArrayOf(
    '.', ',', ';', ':', '!', '?', ')', ']', '}', '。', '，', '；', '：', '！', '？', '）', '】',
)

/**
 * 长得像日期的长数字：`20260927`、`202609271230`、`20260927123045`。
 *
 * 内容里日期比旧串号常见得多。与其让一串日期全变成可点的「串号」、点了却提示
 * 「没有这个串」，不如把日期排除掉——代价只是个别位于 19xx/20xx 段的旧串号点不开。
 */
private fun looksLikeDate(value: String): Boolean {
    if (value.length != 8 && value.length != 12 && value.length != 14) return false
    val year = value.take(4).toIntOrNull() ?: return false
    if (year !in 1900..2099) return false
    val month = value.substring(4, 6).toIntOrNull() ?: return false
    val day = value.substring(6, 8).toIntOrNull() ?: return false
    return month in 1..12 && day in 1..31
}

private fun attr(attrs: String?, key: String): String? {
    if (attrs.isNullOrBlank()) return null
    val m = Regex("""$key\s*=\s*"([^"]*)"|$key\s*=\s*'([^']*)'""", RegexOption.IGNORE_CASE)
        .find(attrs) ?: return null
    return m.groupValues[1].ifEmpty { m.groupValues[2] }.takeIf { it.isNotBlank() }
}

private fun parseColor(raw: String?): Color? {
    val v = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return parseHex(v) ?: parseRgb(v) ?: COLOR_NAMES[v.lowercase().replace(" ", "")]
}

private fun isQuoteColor(raw: String?): Boolean {
    val v = raw?.trim()?.lowercase() ?: return false
    return v.contains("789922") || v.contains("#789922")
}

private fun parseCssColor(css: String): Color? {
    val m = Regex("""color\s*:\s*([^;]+)""", RegexOption.IGNORE_CASE).find(css) ?: return null
    val value = m.groupValues[1].trim()
    return parseHex(value) ?: parseRgb(value) ?: COLOR_NAMES[value.lowercase().replace(" ", "")]
}

/**
 * `rgb(255, 0, 0)` / `rgba(255,0,0,.8)`。
 *
 * 站点编辑器在老版本的富文本里会写成 rgb 形式，只认十六进制与色名时会静默丢掉颜色。
 * alpha 一律忽略：正文颜色只用来区分段落，半透明反而降低可读性。
 */
private fun parseRgb(raw: String): Color? {
    val m = Regex("""rgba?\(([^)]+)\)""", RegexOption.IGNORE_CASE).find(raw) ?: return null
    val parts = m.groupValues[1].split(',').map { it.trim().toFloatOrNull() ?: return null }
    if (parts.size < 3) return null
    val r = parts[0].toInt().coerceIn(0, 255)
    val g = parts[1].toInt().coerceIn(0, 255)
    val b = parts[2].toInt().coerceIn(0, 255)
    return Color(0xFF000000 or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
}

private fun parseHex(raw: String): Color? {
    val v = raw.trim().removePrefix("#")
    return when (v.length) {
        6 -> runCatching { Color(0xFF000000 or v.toLong(16)) }.getOrNull()
        3 -> runCatching {
            val expanded = v.map { "$it$it" }.joinToString("")
            Color(0xFF000000 or expanded.toLong(16))
        }.getOrNull()
        else -> null
    }
}

private val ENTITIES = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'",
    "nbsp" to " ", "bull" to "·", "hellip" to "…", "mdash" to "—", "ndash" to "–",
    "ldquo" to "“", "rdquo" to "”", "lsquo" to "‘", "rsquo" to "’",
    "times" to "×", "copy" to "©", "reg" to "®", "deg" to "°", "middot" to "·",
)

private fun appendEntities(sb: StringBuilder, text: String) {
    var i = 0
    while (i < text.length) {
        val amp = text.indexOf('&', i)
        if (amp < 0) {
            sb.append(text, i, text.length)
            break
        }
        sb.append(text, i, amp)
        val semi = text.indexOf(';', amp)
        if (semi < 0 || semi - amp > 10) {
            sb.append('&')
            i = amp + 1
            continue
        }
        val body = text.substring(amp + 1, semi)
        val decoded = when {
            body.startsWith("#x") || body.startsWith("#X") ->
                body.drop(2).toIntOrNull(16)?.let { codePointToChars(it) }
            body.startsWith("#") -> body.drop(1).toIntOrNull()?.let { codePointToChars(it) }
            else -> ENTITIES[body.lowercase()]
        }
        if (decoded != null) {
            sb.append(decoded)
        } else {
            sb.append('&').append(body).append(';')
        }
        i = semi + 1
    }
}

private fun codePointToChars(code: Int): String? =
    runCatching { String(Character.toChars(code)) }.getOrNull()

/** 列表页只要纯文本摘要。 */
fun htmlToPlainText(html: String?): String {
    val parsed = parsePostContent(html)
    return parsed.text.text.replace(Regex("""\n{2,}"""), "\n").trim()
}

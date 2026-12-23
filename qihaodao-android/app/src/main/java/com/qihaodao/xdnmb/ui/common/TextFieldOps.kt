package com.qihaodao.xdnmb.ui.common

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * 在光标处插入一段文本，并把光标放到该放的位置。
 *
 * 之所以要有这个函数：正文原来用 `String` 存，拿不到光标位置，所有快捷插入
 * （颜文字、骰子、防剧透、引用）只能一律**追加到末尾**——用户把光标放中间再点，
 * 内容却跑到最后去了，而且插完光标也不跟过去。换成 [TextFieldValue] 之后
 * 才拿得到 `selection`，插入行为才符合直觉。
 *
 * @param fragment 要插入的内容。
 * @param cursorBack 插入后光标**从插入内容末尾往回退**的字符数。
 *   「防剧透」插 `[h] [/h]` 时传 4，光标就停在中括号之间，可以立刻写正文。
 */
fun TextFieldValue.insertAtCursor(fragment: String, cursorBack: Int = 0): TextFieldValue {
    // 有选中内容时按「替换选区」处理，这符合文本编辑器的通用习惯
    val start = selection.min.coerceIn(0, text.length)
    val end = selection.max.coerceIn(0, text.length)

    val before = text.substring(0, start)
    val after = text.substring(end)

    // 与前面的文字之间补一个空格，免得粘成一坨；行首或前面已有空白则不补
    val needsSpace = before.isNotEmpty() && !before.endsWith(" ") && !before.endsWith("\n")
    val inserted = (if (needsSpace) " " else "") + fragment

    val newText = before + inserted + after
    val cursor = (start + inserted.length - cursorBack).coerceIn(0, before.length + inserted.length)

    return TextFieldValue(text = newText, selection = TextRange(cursor))
}

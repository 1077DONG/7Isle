package com.qihaodao.xdnmb.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

/**
 * 全应用统一的复制入口。
 *
 * 以前 `clipboard.setText(...) + onToast(...)` 散在 7 个文件里，措辞也各写各的
 * （「已复制」/「已复制链接」/「串号已复制」…）。1.2.2a 把它们收成一处，
 * 好处有两个：提示语口径一致；以后改文案只改这里。
 *
 * 返回的 lambda 签名是 `(要复制的文字, 这是什么东西) -> Unit`，自动拼成
 * 「已复制{东西}」。
 *
 * 1.3.0a 去掉了「（N 字）」后缀：复制链接时会变成「已复制本串链接（38 字）」，
 * 这个数字既不能证明内容完整，也不说明任何事。要确认复制全了，粘贴一次就知道。
 *
 * 空内容不写剪贴板，也不报「已复制」——否则用户会以为复制成功了。
 */
@Composable
fun rememberCopyToClipboard(onToast: (String) -> Unit): (String, String) -> Unit {
    val clipboard = LocalClipboardManager.current
    return remember(clipboard, onToast) {
        { text, what ->
            if (text.isBlank()) {
                onToast("没有可复制的内容")
            } else {
                clipboard.setText(AnnotatedString(text))
                onToast(if (what.isBlank()) "已复制" else "已复制$what")
            }
        }
    }
}

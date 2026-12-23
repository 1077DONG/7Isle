package com.qihaodao.xdnmb.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 交给系统里能处理这个链接的应用打开，通常是浏览器。
 *
 * 七号岛只是浏览工具，不替用户决定用哪个浏览器，所以一律走 ACTION_VIEW
 * 让系统去弹选择器；也不做内置 WebView——那等于把自己变成一个浏览器，
 * 责任与维护成本都不该由这个客户端承担。
 *
 * 返回是否真的发出去了。发出去了不等于打开了，只表示系统里有应用接收。
 */
fun openInBrowser(context: Context, url: String): Boolean {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase()
    // 只放行 http/https。其他 scheme（intent:、file:、javascript: 之类）
    // 从帖子里被点出来没有任何正当理由。
    if (scheme != "http" && scheme != "https") return false
    return try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

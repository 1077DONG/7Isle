package com.qihaodao.xdnmb.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import androidx.compose.runtime.compositionLocalOf
import androidx.core.view.WindowCompat

/**
 * 应用当前实际生效的深浅色（1.3.6d）。
 *
 * 由 `MainActivity` 按用户的主题设置算好再往下传：看图是纯黑底，需要临时把状态栏图标
 * 变成白色，关掉之后要还原成与主题一致的颜色 —— 光知道「系统是不是深色」不够，
 * 用户可能把应用单独设成了浅色。
 */
val LocalAppDarkTheme = compositionLocalOf { false }

/** 设置状态栏 / 导航栏图标的深浅。`dark = true` 表示背景深、图标要白。 */
fun applySystemBarIconAppearance(window: Window, dark: Boolean) {
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
    }
}

/** 从 Compose 的 context 里找出宿主 Activity（可能是多层 ContextWrapper）。 */
fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

package com.qihaodao.xdnmb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.qihaodao.xdnmb.ui.common.LocalAppDarkTheme
import com.qihaodao.xdnmb.ui.common.applySystemBarIconAppearance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qihaodao.xdnmb.data.store.ThemeMode
import com.qihaodao.xdnmb.data.store.ThemePalette
import com.qihaodao.xdnmb.ui.AppRoot
import com.qihaodao.xdnmb.ui.theme.QiHaoDaoTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 边到边：内容画到状态栏与导航栏之下，由各页自己的 insets 让位。
        enableEdgeToEdge()
        // 图片网络策略（1.3.14）：只在这里初始化一次，策略内部实时判断是否 Wi-Fi
        com.qihaodao.xdnmb.ui.common.ImageNetPolicy.init(applicationContext)
        // 注意：开关值的同步在 setContent 里（需要 collect Flow），这里只初始化 Context

        setContent {
            val container = remember { XdApp.container() }
            val themeMode by container.settings.themeModeFlow
                .collectAsStateWithLifecycle(ThemeMode.SYSTEM)
            // 五套配色（#3）：与深浅模式独立；缺失 / 非法值由 ThemePalette.fromStored 回落海青。
            val themePalette by container.settings.themePaletteFlow
                .collectAsStateWithLifecycle(ThemePalette.DEFAULT)
            val fontScale by container.settings.fontScaleFlow.collectAsStateWithLifecycle(1f)
            val lineSpacing by container.settings.lineSpacingFlow.collectAsStateWithLifecycle(1f)
            val bodyWeight by container.settings.bodyWeightFlow.collectAsStateWithLifecycle(400)
            // 仅 Wi-Fi 加载图片（1.3.17c 修启动竞态）：先拿 null，读到真实设置后才置 synced，
            // 避免「以前关过该开关」的用户在冷启动最初几帧被误拦。
            val wifiOnlyState by androidx.compose.runtime.produceState<Boolean?>(
                initialValue = null,
                container.settings,
            ) {
                container.settings.imagesWifiOnlyFlow.collect { value = it }
            }
            androidx.compose.runtime.LaunchedEffect(wifiOnlyState) {
                val v = wifiOnlyState ?: return@LaunchedEffect
                com.qihaodao.xdnmb.ui.common.ImageNetPolicy.wifiOnly = v
                com.qihaodao.xdnmb.ui.common.ImageNetPolicy.synced = true
            }
            val systemDark = isSystemInDarkTheme()
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            /**
             * 浅色主题下状态栏图标要转成深色（1.3.4f）。
             *
             * `enableEdgeToEdge()` 默认只跟随系统深浅，不看应用内的主题选择：
             * 应用切到浅色而系统仍是深色时，时间、电量、信号还是白的，
             * 在近白背景上几乎看不见（2026-10-28 走查发现）。
             * 这里按**实际生效的主题**来定，而不是按系统的。
             */
            SideEffect { applySystemBarIconAppearance(window, dark = dark) }

            CompositionLocalProvider(LocalAppDarkTheme provides dark) {
                QiHaoDaoTheme(
                    themeMode = themeMode,
                    palette = themePalette,
                    fontScale = fontScale,
                    lineSpacing = lineSpacing,
                    bodyWeight = bodyWeight,
                ) {
                    AppRoot(container = container)
                }
            }
        }
    }
}

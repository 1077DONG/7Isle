package com.qihaodao.xdnmb.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.qihaodao.xdnmb.data.store.ThemeMode
import com.qihaodao.xdnmb.data.store.ThemePalette

/**
 * 把一套配色的 token 装进 Material 3 的 `ColorScheme`。
 *
 * Android Material 3 **1.3.1** 的 `ColorScheme` 只有 36 个颜色角色（48 个 token 减去 12 个 Fixed），
 * 这里把 36 个全部显式传入，不让 `error` / `errorContainer` / `onError*` / `onTertiary*` /
 * `surfaceTint` / `inversePrimary` / 各级 surface 容器再落到库的默认紫色或旧海青值。
 * Fixed 角色是 Token表-v3 的扩展参考，1.3.1 的库没有对应字段，保留在 [SchemeTokens] 里但不假装生效。
 *
 * 纯函数（不依赖 Composable），单测可以直接拿它核对接线。
 */
fun SchemeTokens.toColorScheme(dark: Boolean): ColorScheme {
    val c: (M3Role) -> Color = { role -> roles.getValue(role) }
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(M3Role.Primary),
        onPrimary = c(M3Role.OnPrimary),
        primaryContainer = c(M3Role.PrimaryContainer),
        onPrimaryContainer = c(M3Role.OnPrimaryContainer),
        secondary = c(M3Role.Secondary),
        onSecondary = c(M3Role.OnSecondary),
        secondaryContainer = c(M3Role.SecondaryContainer),
        onSecondaryContainer = c(M3Role.OnSecondaryContainer),
        tertiary = c(M3Role.Tertiary),
        onTertiary = c(M3Role.OnTertiary),
        tertiaryContainer = c(M3Role.TertiaryContainer),
        onTertiaryContainer = c(M3Role.OnTertiaryContainer),
        error = c(M3Role.Error),
        onError = c(M3Role.OnError),
        errorContainer = c(M3Role.ErrorContainer),
        onErrorContainer = c(M3Role.OnErrorContainer),
        background = c(M3Role.Background),
        onBackground = c(M3Role.OnBackground),
        surface = c(M3Role.Surface),
        onSurface = c(M3Role.OnSurface),
        surfaceVariant = c(M3Role.SurfaceVariant),
        onSurfaceVariant = c(M3Role.OnSurfaceVariant),
        surfaceContainerLowest = c(M3Role.SurfaceContainerLowest),
        surfaceContainerLow = c(M3Role.SurfaceContainerLow),
        surfaceContainer = c(M3Role.SurfaceContainer),
        surfaceContainerHigh = c(M3Role.SurfaceContainerHigh),
        surfaceContainerHighest = c(M3Role.SurfaceContainerHighest),
        surfaceBright = c(M3Role.SurfaceBright),
        surfaceDim = c(M3Role.SurfaceDim),
        surfaceTint = c(M3Role.SurfaceTint),
        outline = c(M3Role.Outline),
        outlineVariant = c(M3Role.OutlineVariant),
        inverseSurface = c(M3Role.InverseSurface),
        inverseOnSurface = c(M3Role.InverseOnSurface),
        inversePrimary = c(M3Role.InversePrimary),
        scrim = c(M3Role.Scrim),
    )
}

/**
 * 应用自己的语义色与 extras，不放 Material 角色。
 *
 * 来源是每套配色浅 / 深的 [SemanticTokens]：PO 橙、订阅标记、SAGE 红、链接蓝、引用绿
 * 以及 SAGE 的独立红字 / 红底白字和禁用图标墨色。**站点正文里作者指定的 HTML 颜色不在这里**，
 * 它们仍按站点原意渲染（见 `HtmlContent` 的 CSS 色表）。
 */
data class AppColors(
    /** PO 标记的文字色；底衬用它的 16% alpha。 */
    val poAccent: Color,
    /** 已订阅 / 收藏强调色（顶栏书签、Tips 饼干标）。 */
    val subscribed: Color,
    /** SAGE 印记的红底（白字用 [onSage]）。 */
    val sage: Color,
    /** SAGE 的独立红字（只做文字时用，不能拿 [sage] 当字色）。 */
    val sageText: Color,
    /** SAGE 红底上的白字。 */
    val onSage: Color,
    /** 链接蓝：`<a>` 没写作者色、裸网址、裸帖号。 */
    val link: Color,
    /** 引用绿：`>>No.xxxx` 引用。 */
    val quote: Color,
    /** 禁用图标墨色（只用于禁用图标，不用于正文或普通文字）。 */
    val disabledInk: Color,
)

/** 把 token 里的语义色搬到 CompositionLocal 的数据类。 */
fun SemanticTokens.toAppColors(): AppColors = AppColors(
    poAccent = poAccent,
    subscribed = subscribed,
    sage = sage,
    sageText = sageText,
    onSage = onSage,
    link = link,
    quote = quote,
    disabledInk = disabledInk,
)

/** 默认值与海青浅色一致，供没有主题包裹的预览 / 测试兜底；真实界面由 [QiHaoDaoTheme] 注入。 */
val LocalAppColors = staticCompositionLocalOf {
    paletteTokens(ThemePalette.DEFAULT).light.semantic.toAppColors()
}

/**
 * 字体尺寸整体可按倍率缩放，方便在平板上把字放大。
 *
 * [lineSpacing] 只作用于**正文**（bodyLarge / bodyMedium / bodySmall，1.3.8）：
 * 标题、标签、按钮跟着变会让版面结构散掉，而用户抱怨的“大段文字看着花”正是正文。
 */
fun buildTypography(
    scale: Float,
    lineSpacing: Float = 1f,
    /** 正文字重（1.3.11）：400/500/600，只作用 body*。 */
    bodyWeight: Int = 400,
): Typography {
    val base = Typography()

    fun TextStyle?.scaled(
        size: Float,
        lineHeightDelta: Float = 4f,
        spacing: Float = 1f,
    ): TextStyle {
        val s = this ?: TextStyle()
        return s.copy(
            fontSize = (size * scale).sp,
            lineHeight = ((size + lineHeightDelta) * scale * spacing).sp,
        )
    }

    return Typography(
        displayLarge = base.displayLarge.scaled(57f),
        displayMedium = base.displayMedium.scaled(45f),
        displaySmall = base.displaySmall.scaled(36f),
        headlineLarge = base.headlineLarge.scaled(32f),
        headlineMedium = base.headlineMedium.scaled(28f),
        headlineSmall = base.headlineSmall.scaled(24f),
        titleLarge = base.titleLarge.scaled(22f, 2f),
        titleMedium = base.titleMedium.scaled(16f, 1f),
        titleSmall = base.titleSmall.scaled(14f, 1f),
        bodyLarge = base.bodyLarge.scaled(16f, 2f, lineSpacing).copy(fontWeight = FontWeight(bodyWeight)),
        bodyMedium = base.bodyMedium.scaled(14f, 1f, lineSpacing).copy(fontWeight = FontWeight(bodyWeight)),
        bodySmall = base.bodySmall.scaled(12f, 0f, lineSpacing).copy(fontWeight = FontWeight(bodyWeight)),
        labelLarge = base.labelLarge.scaled(14f, 1f),
        labelMedium = base.labelMedium.scaled(12f, 0f),
        labelSmall = base.labelSmall.scaled(11f, 0f),
    )
}

/**
 * 全局主题入口。
 *
 * @param themeMode 深浅模式（跟随系统 / 浅色 / 深色），与 [palette] 相互独立。
 * @param palette 五套配色（默认海青）；由设置 Flow 传入，非法 / 缺失已回落海青。
 */
@Composable
fun QiHaoDaoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    palette: ThemePalette = ThemePalette.DEFAULT,
    fontScale: Float = 1f,
    /** 正文行间距倍数（1.3.8）：只影响正文，标题与标签保持原样。 */
    lineSpacing: Float = 1f,
    /** 正文字重（1.3.11）：400/500/600，只作用 body*。 */
    bodyWeight: Int = 400,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val tokens = paletteTokens(palette)
    val active = if (dark) tokens.dark else tokens.light
    // 配色只决定颜色；深浅判定仍只看 themeMode，系统栏图标在 MainActivity 按同一个 dark 设置。
    val colors = active.toColorScheme(dark)

    CompositionLocalProvider(LocalAppColors provides active.semantic.toAppColors()) {
        MaterialTheme(
            colorScheme = colors,
            typography = buildTypography(fontScale, lineSpacing, bodyWeight),
            shapes = MaterialTheme.shapes,
            content = content,
        )
    }
}

/** 正文里等宽一点的字体族，用来显示 face 表情等字符画。 */
val FaceFontFamily: FontFamily = FontFamily.Monospace

val DefaultBodyWeight = FontWeight.Normal

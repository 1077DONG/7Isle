package com.qihaodao.xdnmb.ui.theme

import androidx.compose.ui.graphics.Color
import com.qihaodao.xdnmb.data.store.ThemePalette

/**
 * 五套配色的完整取值表。
 *
 * 五套配色的取值集中维护在这里；若要改色，请成套调整对应角色的数值，
 * 不要在界面里散落硬编码色值。
 *
 * - 每套浅 / 深各 48 个 Material 3 角色。Android Material 3 1.3.1 的 `ColorScheme` 只支持其中 36 个；
 *   `primaryFixed` 等 12 个 Fixed 角色是表里的扩展参考，先保留常量、不传库，免得误以为已经生效。
 * - [SemanticTokens] 只控制应用自己的语义色（PO 橙、订阅标记、SAGE 红、链接蓝、引用绿）；
 *   正文里作者指定的 HTML 颜色不走这里。
 * - `sage` 是 SAGE 白字红底；`sageText` 是独立红字；`disabledInk` 只用于禁用图标。
 */

/** Material 3 的 48 个颜色角色，名称与 Token表-v3 的 role 键一一对应（首字母大写）。 */
enum class M3Role {
    Primary,
    OnPrimary,
    PrimaryContainer,
    OnPrimaryContainer,
    Secondary,
    OnSecondary,
    SecondaryContainer,
    OnSecondaryContainer,
    Tertiary,
    OnTertiary,
    TertiaryContainer,
    OnTertiaryContainer,
    Error,
    OnError,
    ErrorContainer,
    OnErrorContainer,
    Background,
    OnBackground,
    Surface,
    OnSurface,
    SurfaceVariant,
    OnSurfaceVariant,
    SurfaceContainerLowest,
    SurfaceContainerLow,
    SurfaceContainer,
    SurfaceContainerHigh,
    SurfaceContainerHighest,
    SurfaceBright,
    SurfaceDim,
    SurfaceTint,
    Outline,
    OutlineVariant,
    InverseSurface,
    InverseOnSurface,
    InversePrimary,
    Scrim,
    PrimaryFixed,
    PrimaryFixedDim,
    OnPrimaryFixed,
    OnPrimaryFixedVariant,
    SecondaryFixed,
    SecondaryFixedDim,
    OnSecondaryFixed,
    OnSecondaryFixedVariant,
    TertiaryFixed,
    TertiaryFixedDim,
    OnTertiaryFixed,
    OnTertiaryFixedVariant;

    /** Token表里的 role 键，例如 `onPrimaryContainer`。 */
    val token: String get() = name.replaceFirstChar { it.lowercase() }

    /** M3 1.3.1 的 [androidx.compose.material3.ColorScheme] 是否支持该角色。Fixed 只是扩展参考。 */
    val inMaterialColorScheme: Boolean get() = !name.contains("Fixed")

    companion object {
        /** M3 1.3.1 实际可传入 ColorScheme 的角色（48 − 12 个 Fixed）。 */
        val materialRoles: List<M3Role> get() = entries.filter { it.inMaterialColorScheme }
    }
}

/** 应用语义色与 extras；每套配色的浅 / 深各一份。 */
data class SemanticTokens(
    val poAccent: Color,
    val subscribed: Color,
    val sage: Color,
    val link: Color,
    val quote: Color,
    val sageText: Color,
    val onSage: Color,
    val disabledInk: Color
)

/** 一套配色在某个深浅模式下的全部 token。 */
data class SchemeTokens(
    val roles: Map<M3Role, Color>,
    val semantic: SemanticTokens,
) {
    init {
        // 少一个角色就在首次取用时立刻炸出来，而不是悄悄退回库默认色。
        require(roles.keys == M3Role.entries.toSet()) {
            "配色 token 必须覆盖全部 ${M3Role.entries.size} 个 Material 角色"
        }
    }

    operator fun get(role: M3Role): Color = roles.getValue(role)
}

/** 一套配色的浅色与深色；深浅模式与配色是两个独立选项。 */
data class PaletteTokens(
    val light: SchemeTokens,
    val dark: SchemeTokens,
)

// ------------------------------------------------------------------ 海青（默认）

private val SeaLightSemantic = SemanticTokens(
    poAccent = Color(0xFF8D4B0F),
    subscribed = Color(0xFF00655B),
    sage = Color(0xFFC62828),
    link = Color(0xFF1B6FB5),
    quote = Color(0xFF5B7320),
    sageText = Color(0xFFAC2127),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF858788)
)

private val SeaLight = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFF10656F),
        M3Role.OnPrimary to Color(0xFFFFFFFF),
        M3Role.PrimaryContainer to Color(0xFFB6EBF3),
        M3Role.OnPrimaryContainer to Color(0xFF00201F),
        M3Role.Secondary to Color(0xFF4A6367),
        M3Role.OnSecondary to Color(0xFFFFFFFF),
        M3Role.SecondaryContainer to Color(0xFFCDE7EC),
        M3Role.OnSecondaryContainer to Color(0xFF00201F),
        M3Role.Tertiary to Color(0xFF8A6A00),
        M3Role.OnTertiary to Color(0xFFFFFFFF),
        M3Role.TertiaryContainer to Color(0xFFFFE08A),
        M3Role.OnTertiaryContainer to Color(0xFF31111D),
        M3Role.Error to Color(0xFFB3261E),
        M3Role.OnError to Color(0xFFFFFFFF),
        M3Role.ErrorContainer to Color(0xFFF9DEDC),
        M3Role.OnErrorContainer to Color(0xFF410E0B),
        M3Role.Background to Color(0xFFF5F9FA),
        M3Role.OnBackground to Color(0xFF161D1E),
        M3Role.Surface to Color(0xFFFFFFFF),
        M3Role.OnSurface to Color(0xFF161D1E),
        M3Role.SurfaceVariant to Color(0xFFF0F4F5),
        M3Role.OnSurfaceVariant to Color(0xFF485355),
        M3Role.SurfaceContainerLowest to Color(0xFFFFFFFF),
        M3Role.SurfaceContainerLow to Color(0xFFFFFFFF),
        M3Role.SurfaceContainer to Color(0xFFEAF1F2),
        M3Role.SurfaceContainerHigh to Color(0xFFEAF1F2),
        M3Role.SurfaceContainerHighest to Color(0xFFE6E0E9),
        M3Role.SurfaceBright to Color(0xFFFEF7FF),
        M3Role.SurfaceDim to Color(0xFFDED8E1),
        M3Role.SurfaceTint to Color(0xFF10656F),
        M3Role.Outline to Color(0xFF67787A),
        M3Role.OutlineVariant to Color(0xFFE1E8E9),
        M3Role.InverseSurface to Color(0xFF322F35),
        M3Role.InverseOnSurface to Color(0xFFF5EFF7),
        M3Role.InversePrimary to Color(0xFFD0BCFF),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFEADDFF),
        M3Role.PrimaryFixedDim to Color(0xFFD0BCFF),
        M3Role.OnPrimaryFixed to Color(0xFF21005D),
        M3Role.OnPrimaryFixedVariant to Color(0xFF4F378B),
        M3Role.SecondaryFixed to Color(0xFFE8DEF8),
        M3Role.SecondaryFixedDim to Color(0xFFCCC2DC),
        M3Role.OnSecondaryFixed to Color(0xFF1D192B),
        M3Role.OnSecondaryFixedVariant to Color(0xFF4A4458),
        M3Role.TertiaryFixed to Color(0xFFFFD8E4),
        M3Role.TertiaryFixedDim to Color(0xFFEFB8C8),
        M3Role.OnTertiaryFixed to Color(0xFF31111D),
        M3Role.OnTertiaryFixedVariant to Color(0xFF633B48)
    ),
    semantic = SeaLightSemantic,
)

private val SeaDarkSemantic = SemanticTokens(
    poAccent = Color(0xFFE8A05C),
    subscribed = Color(0xFF7FD5E1),
    sage = Color(0xFFC62828),
    link = Color(0xFF5493C8),
    quote = Color(0xFF7C973D),
    sageText = Color(0xFFFFABA9),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF6C7374)
)

private val SeaDark = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFF7FD5E1),
        M3Role.OnPrimary to Color(0xFF00363C),
        M3Role.PrimaryContainer to Color(0xFF004F58),
        M3Role.OnPrimaryContainer to Color(0xFFB6EBF3),
        M3Role.Secondary to Color(0xFFB1CBD0),
        M3Role.OnSecondary to Color(0xFF00363C),
        M3Role.SecondaryContainer to Color(0xFF32484C),
        M3Role.OnSecondaryContainer to Color(0xFFB6EBF3),
        M3Role.Tertiary to Color(0xFFE9C349),
        M3Role.OnTertiary to Color(0xFF492532),
        M3Role.TertiaryContainer to Color(0xFF5B4700),
        M3Role.OnTertiaryContainer to Color(0xFFFFD8E4),
        M3Role.Error to Color(0xFFF2B8B5),
        M3Role.OnError to Color(0xFF601410),
        M3Role.ErrorContainer to Color(0xFF8C1D18),
        M3Role.OnErrorContainer to Color(0xFFF9DEDC),
        M3Role.Background to Color(0xFF0D1314),
        M3Role.OnBackground to Color(0xFFDCE4E5),
        M3Role.Surface to Color(0xFF121A1B),
        M3Role.OnSurface to Color(0xFFDCE4E5),
        M3Role.SurfaceVariant to Color(0xFF1B2425),
        M3Role.OnSurfaceVariant to Color(0xFFB7C1C3),
        M3Role.SurfaceContainerLowest to Color(0xFF0F0D13),
        M3Role.SurfaceContainerLow to Color(0xFF121A1B),
        M3Role.SurfaceContainer to Color(0xFF1E2729),
        M3Role.SurfaceContainerHigh to Color(0xFF1E2729),
        M3Role.SurfaceContainerHighest to Color(0xFF36343B),
        M3Role.SurfaceBright to Color(0xFF3B383E),
        M3Role.SurfaceDim to Color(0xFF141218),
        M3Role.SurfaceTint to Color(0xFF7FD5E1),
        M3Role.Outline to Color(0xFF849698),
        M3Role.OutlineVariant to Color(0xFF2A3436),
        M3Role.InverseSurface to Color(0xFFE6E0E9),
        M3Role.InverseOnSurface to Color(0xFF322F35),
        M3Role.InversePrimary to Color(0xFF6750A4),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFEADDFF),
        M3Role.PrimaryFixedDim to Color(0xFFD0BCFF),
        M3Role.OnPrimaryFixed to Color(0xFF21005D),
        M3Role.OnPrimaryFixedVariant to Color(0xFF4F378B),
        M3Role.SecondaryFixed to Color(0xFFE8DEF8),
        M3Role.SecondaryFixedDim to Color(0xFFCCC2DC),
        M3Role.OnSecondaryFixed to Color(0xFF1D192B),
        M3Role.OnSecondaryFixedVariant to Color(0xFF4A4458),
        M3Role.TertiaryFixed to Color(0xFFFFD8E4),
        M3Role.TertiaryFixedDim to Color(0xFFEFB8C8),
        M3Role.OnTertiaryFixed to Color(0xFF31111D),
        M3Role.OnTertiaryFixedVariant to Color(0xFF633B48)
    ),
    semantic = SeaDarkSemantic,
)

private val SeaTokens = PaletteTokens(light = SeaLight, dark = SeaDark)

// ------------------------------------------------------------------ 晴沙（旧美术 key：暖杏）

private val ApricotLightSemantic = SemanticTokens(
    poAccent = Color(0xFF8E440C),
    subscribed = Color(0xFF14624E),
    sage = Color(0xFFC62828),
    link = Color(0xFF1D5F9F),
    quote = Color(0xFF4C641B),
    sageText = Color(0xFFAC2127),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF85827F)
)

private val ApricotLight = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFF87452F),
        M3Role.OnPrimary to Color(0xFFFFFFFF),
        M3Role.PrimaryContainer to Color(0xFFF2D4C5),
        M3Role.OnPrimaryContainer to Color(0xFF3A180D),
        M3Role.Secondary to Color(0xFF705446),
        M3Role.OnSecondary to Color(0xFFFFFFFF),
        M3Role.SecondaryContainer to Color(0xFFEAD7CB),
        M3Role.OnSecondaryContainer to Color(0xFF302019),
        M3Role.Tertiary to Color(0xFF685B35),
        M3Role.OnTertiary to Color(0xFFFFFFFF),
        M3Role.TertiaryContainer to Color(0xFFE9DFBB),
        M3Role.OnTertiaryContainer to Color(0xFF302A12),
        M3Role.Error to Color(0xFFB3261E),
        M3Role.OnError to Color(0xFFFFFFFF),
        M3Role.ErrorContainer to Color(0xFFF9DEDC),
        M3Role.OnErrorContainer to Color(0xFF410E0B),
        M3Role.Background to Color(0xFFFAF6F0),
        M3Role.OnBackground to Color(0xFF28211D),
        M3Role.Surface to Color(0xFFFFFDF9),
        M3Role.OnSurface to Color(0xFF28211D),
        M3Role.SurfaceVariant to Color(0xFFF2E9E0),
        M3Role.OnSurfaceVariant to Color(0xFF61534B),
        M3Role.SurfaceContainerLowest to Color(0xFFFFFFFF),
        M3Role.SurfaceContainerLow to Color(0xFFFCF8F3),
        M3Role.SurfaceContainer to Color(0xFFF6EEE6),
        M3Role.SurfaceContainerHigh to Color(0xFFF0E5DA),
        M3Role.SurfaceContainerHighest to Color(0xFFE9DBCF),
        M3Role.SurfaceBright to Color(0xFFFFFDF9),
        M3Role.SurfaceDim to Color(0xFFDED2C7),
        M3Role.SurfaceTint to Color(0xFF87452F),
        M3Role.Outline to Color(0xFF79685D),
        M3Role.OutlineVariant to Color(0xFFD8C8BB),
        M3Role.InverseSurface to Color(0xFF3B302A),
        M3Role.InverseOnSurface to Color(0xFFF7EDE5),
        M3Role.InversePrimary to Color(0xFFEDAE90),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFF2D4C5),
        M3Role.PrimaryFixedDim to Color(0xFFEDAE90),
        M3Role.OnPrimaryFixed to Color(0xFF3A180D),
        M3Role.OnPrimaryFixedVariant to Color(0xFF743B28),
        M3Role.SecondaryFixed to Color(0xFFEAD7CB),
        M3Role.SecondaryFixedDim to Color(0xFFD8B8A5),
        M3Role.OnSecondaryFixed to Color(0xFF302019),
        M3Role.OnSecondaryFixedVariant to Color(0xFF5F473C),
        M3Role.TertiaryFixed to Color(0xFFE9DFBB),
        M3Role.TertiaryFixedDim to Color(0xFFD1C38B),
        M3Role.OnTertiaryFixed to Color(0xFF302A12),
        M3Role.OnTertiaryFixedVariant to Color(0xFF594E2E)
    ),
    semantic = ApricotLightSemantic,
)

private val ApricotDarkSemantic = SemanticTokens(
    poAccent = Color(0xFFEFB27E),
    subscribed = Color(0xFF8CCFB1),
    sage = Color(0xFFC62828),
    link = Color(0xFFA4C9F5),
    quote = Color(0xFFC0D18A),
    sageText = Color(0xFFFFABA9),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF786F6B)
)

private val ApricotDark = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFFEDAE90),
        M3Role.OnPrimary to Color(0xFF4E210F),
        M3Role.PrimaryContainer to Color(0xFF6D3522),
        M3Role.OnPrimaryContainer to Color(0xFFFFDCCB),
        M3Role.Secondary to Color(0xFFD8B8A5),
        M3Role.OnSecondary to Color(0xFF43291D),
        M3Role.SecondaryContainer to Color(0xFF5B4134),
        M3Role.OnSecondaryContainer to Color(0xFFF4DED1),
        M3Role.Tertiary to Color(0xFFD1C38B),
        M3Role.OnTertiary to Color(0xFF393116),
        M3Role.TertiaryContainer to Color(0xFF504629),
        M3Role.OnTertiaryContainer to Color(0xFFEFE5BC),
        M3Role.Error to Color(0xFFF2B8B5),
        M3Role.OnError to Color(0xFF601410),
        M3Role.ErrorContainer to Color(0xFF8C1D18),
        M3Role.OnErrorContainer to Color(0xFFF9DEDC),
        M3Role.Background to Color(0xFF17120F),
        M3Role.OnBackground to Color(0xFFEEE0D7),
        M3Role.Surface to Color(0xFF1D1714),
        M3Role.OnSurface to Color(0xFFEEE0D7),
        M3Role.SurfaceVariant to Color(0xFF2B221D),
        M3Role.OnSurfaceVariant to Color(0xFFD5C0B3),
        M3Role.SurfaceContainerLowest to Color(0xFF110D0B),
        M3Role.SurfaceContainerLow to Color(0xFF211A16),
        M3Role.SurfaceContainer to Color(0xFF2A211C),
        M3Role.SurfaceContainerHigh to Color(0xFF352A24),
        M3Role.SurfaceContainerHighest to Color(0xFF41342C),
        M3Role.SurfaceBright to Color(0xFF493B32),
        M3Role.SurfaceDim to Color(0xFF17120F),
        M3Role.SurfaceTint to Color(0xFFEDAE90),
        M3Role.Outline to Color(0xFFA18C7E),
        M3Role.OutlineVariant to Color(0xFF4D3D34),
        M3Role.InverseSurface to Color(0xFFE9DBCF),
        M3Role.InverseOnSurface to Color(0xFF3B302A),
        M3Role.InversePrimary to Color(0xFF87452F),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFF2D4C5),
        M3Role.PrimaryFixedDim to Color(0xFFEDAE90),
        M3Role.OnPrimaryFixed to Color(0xFF3A180D),
        M3Role.OnPrimaryFixedVariant to Color(0xFF743B28),
        M3Role.SecondaryFixed to Color(0xFFEAD7CB),
        M3Role.SecondaryFixedDim to Color(0xFFD8B8A5),
        M3Role.OnSecondaryFixed to Color(0xFF302019),
        M3Role.OnSecondaryFixedVariant to Color(0xFF5F473C),
        M3Role.TertiaryFixed to Color(0xFFE9DFBB),
        M3Role.TertiaryFixedDim to Color(0xFFD1C38B),
        M3Role.OnTertiaryFixed to Color(0xFF302A12),
        M3Role.OnTertiaryFixedVariant to Color(0xFF594E2E)
    ),
    semantic = ApricotDarkSemantic,
)

private val ApricotTokens = PaletteTokens(light = ApricotLight, dark = ApricotDark)

// ------------------------------------------------------------------ 松烟（旧美术 key：松烟绿）

private val PineLightSemantic = SemanticTokens(
    poAccent = Color(0xFF8C470F),
    subscribed = Color(0xFF2B6247),
    sage = Color(0xFFC62828),
    link = Color(0xFF235B9B),
    quote = Color(0xFF4D651B),
    sageText = Color(0xFFAC2127),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF818380)
)

private val PineLight = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFF355C49),
        M3Role.OnPrimary to Color(0xFFFFFFFF),
        M3Role.PrimaryContainer to Color(0xFFCDE3D4),
        M3Role.OnPrimaryContainer to Color(0xFF123023),
        M3Role.Secondary to Color(0xFF506357),
        M3Role.OnSecondary to Color(0xFFFFFFFF),
        M3Role.SecondaryContainer to Color(0xFFD5E1D7),
        M3Role.OnSecondaryContainer to Color(0xFF203128),
        M3Role.Tertiary to Color(0xFF526573),
        M3Role.OnTertiary to Color(0xFFFFFFFF),
        M3Role.TertiaryContainer to Color(0xFFD6E2E9),
        M3Role.OnTertiaryContainer to Color(0xFF1D2C35),
        M3Role.Error to Color(0xFFB3261E),
        M3Role.OnError to Color(0xFFFFFFFF),
        M3Role.ErrorContainer to Color(0xFFF9DEDC),
        M3Role.OnErrorContainer to Color(0xFF410E0B),
        M3Role.Background to Color(0xFFF3F5F0),
        M3Role.OnBackground to Color(0xFF20251F),
        M3Role.Surface to Color(0xFFFBFCF8),
        M3Role.OnSurface to Color(0xFF20251F),
        M3Role.SurfaceVariant to Color(0xFFE8EDE5),
        M3Role.OnSurfaceVariant to Color(0xFF4F5A50),
        M3Role.SurfaceContainerLowest to Color(0xFFFFFFFF),
        M3Role.SurfaceContainerLow to Color(0xFFF7F9F4),
        M3Role.SurfaceContainer to Color(0xFFEDF1E9),
        M3Role.SurfaceContainerHigh to Color(0xFFE4EADF),
        M3Role.SurfaceContainerHighest to Color(0xFFDBE2D5),
        M3Role.SurfaceBright to Color(0xFFFBFCF8),
        M3Role.SurfaceDim to Color(0xFFD3DACE),
        M3Role.SurfaceTint to Color(0xFF355C49),
        M3Role.Outline to Color(0xFF6C786C),
        M3Role.OutlineVariant to Color(0xFFCBD4C6),
        M3Role.InverseSurface to Color(0xFF343B32),
        M3Role.InverseOnSurface to Color(0xFFECF1E7),
        M3Role.InversePrimary to Color(0xFFA8D1B6),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFCDE3D4),
        M3Role.PrimaryFixedDim to Color(0xFFA8D1B6),
        M3Role.OnPrimaryFixed to Color(0xFF123023),
        M3Role.OnPrimaryFixedVariant to Color(0xFF345A48),
        M3Role.SecondaryFixed to Color(0xFFD5E1D7),
        M3Role.SecondaryFixedDim to Color(0xFFB9CDBD),
        M3Role.OnSecondaryFixed to Color(0xFF203128),
        M3Role.OnSecondaryFixedVariant to Color(0xFF46564C),
        M3Role.TertiaryFixed to Color(0xFFD6E2E9),
        M3Role.TertiaryFixedDim to Color(0xFFB4CBD8),
        M3Role.OnTertiaryFixed to Color(0xFF1D2C35),
        M3Role.OnTertiaryFixedVariant to Color(0xFF44545F)
    ),
    semantic = PineLightSemantic,
)

private val PineDarkSemantic = SemanticTokens(
    poAccent = Color(0xFFEDB177),
    subscribed = Color(0xFFA8D1B6),
    sage = Color(0xFFC62828),
    link = Color(0xFFA9C9F5),
    quote = Color(0xFFC0D28A),
    sageText = Color(0xFFFFABA9),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF71766F)
)

private val PineDark = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFFA8D1B6),
        M3Role.OnPrimary to Color(0xFF103723),
        M3Role.PrimaryContainer to Color(0xFF294C38),
        M3Role.OnPrimaryContainer to Color(0xFFD2EADA),
        M3Role.Secondary to Color(0xFFB9CDBD),
        M3Role.OnSecondary to Color(0xFF2A3B2F),
        M3Role.SecondaryContainer to Color(0xFF405346),
        M3Role.OnSecondaryContainer to Color(0xFFD7E6D8),
        M3Role.Tertiary to Color(0xFFB4CBD8),
        M3Role.OnTertiary to Color(0xFF263945),
        M3Role.TertiaryContainer to Color(0xFF3D515D),
        M3Role.OnTertiaryContainer to Color(0xFFDCEAF1),
        M3Role.Error to Color(0xFFF2B8B5),
        M3Role.OnError to Color(0xFF601410),
        M3Role.ErrorContainer to Color(0xFF8C1D18),
        M3Role.OnErrorContainer to Color(0xFFF9DEDC),
        M3Role.Background to Color(0xFF10140F),
        M3Role.OnBackground to Color(0xFFE2E7DC),
        M3Role.Surface to Color(0xFF151A15),
        M3Role.OnSurface to Color(0xFFE2E7DC),
        M3Role.SurfaceVariant to Color(0xFF20271F),
        M3Role.OnSurfaceVariant to Color(0xFFBCC8B7),
        M3Role.SurfaceContainerLowest to Color(0xFF0B0F0B),
        M3Role.SurfaceContainerLow to Color(0xFF191F19),
        M3Role.SurfaceContainer to Color(0xFF222921),
        M3Role.SurfaceContainerHigh to Color(0xFF2C342A),
        M3Role.SurfaceContainerHighest to Color(0xFF384134),
        M3Role.SurfaceBright to Color(0xFF414B3C),
        M3Role.SurfaceDim to Color(0xFF10140F),
        M3Role.SurfaceTint to Color(0xFFA8D1B6),
        M3Role.Outline to Color(0xFF96A48F),
        M3Role.OutlineVariant to Color(0xFF465340),
        M3Role.InverseSurface to Color(0xFFDBE2D5),
        M3Role.InverseOnSurface to Color(0xFF343B32),
        M3Role.InversePrimary to Color(0xFF355C49),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFCDE3D4),
        M3Role.PrimaryFixedDim to Color(0xFFA8D1B6),
        M3Role.OnPrimaryFixed to Color(0xFF123023),
        M3Role.OnPrimaryFixedVariant to Color(0xFF345A48),
        M3Role.SecondaryFixed to Color(0xFFD5E1D7),
        M3Role.SecondaryFixedDim to Color(0xFFB9CDBD),
        M3Role.OnSecondaryFixed to Color(0xFF203128),
        M3Role.OnSecondaryFixedVariant to Color(0xFF46564C),
        M3Role.TertiaryFixed to Color(0xFFD6E2E9),
        M3Role.TertiaryFixedDim to Color(0xFFB4CBD8),
        M3Role.OnTertiaryFixed to Color(0xFF1D2C35),
        M3Role.OnTertiaryFixedVariant to Color(0xFF44545F)
    ),
    semantic = PineDarkSemantic,
)

private val PineTokens = PaletteTokens(light = PineLight, dark = PineDark)

// ------------------------------------------------------------------ 夜航（旧美术 key：夜航蓝）

private val NightLightSemantic = SemanticTokens(
    poAccent = Color(0xFF8D4310),
    subscribed = Color(0xFF0B615C),
    sage = Color(0xFFC62828),
    link = Color(0xFF235B9E),
    quote = Color(0xFF4E651D),
    sageText = Color(0xFFAC2127),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF7F8188)
)

private val NightLight = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFF3D4E8B),
        M3Role.OnPrimary to Color(0xFFFFFFFF),
        M3Role.PrimaryContainer to Color(0xFFDCE2FA),
        M3Role.OnPrimaryContainer to Color(0xFF192452),
        M3Role.Secondary to Color(0xFF525F76),
        M3Role.OnSecondary to Color(0xFFFFFFFF),
        M3Role.SecondaryContainer to Color(0xFFDDE3EF),
        M3Role.OnSecondaryContainer to Color(0xFF202A3B),
        M3Role.Tertiary to Color(0xFF6E4E6D),
        M3Role.OnTertiary to Color(0xFFFFFFFF),
        M3Role.TertiaryContainer to Color(0xFFECD8E9),
        M3Role.OnTertiaryContainer to Color(0xFF351D35),
        M3Role.Error to Color(0xFFB3261E),
        M3Role.OnError to Color(0xFFFFFFFF),
        M3Role.ErrorContainer to Color(0xFFF9DEDC),
        M3Role.OnErrorContainer to Color(0xFF410E0B),
        M3Role.Background to Color(0xFFF3F6FA),
        M3Role.OnBackground to Color(0xFF1B2130),
        M3Role.Surface to Color(0xFFFAFBFE),
        M3Role.OnSurface to Color(0xFF1B2130),
        M3Role.SurfaceVariant to Color(0xFFE5EAF2),
        M3Role.OnSurfaceVariant to Color(0xFF4F586A),
        M3Role.SurfaceContainerLowest to Color(0xFFFFFFFF),
        M3Role.SurfaceContainerLow to Color(0xFFF7F9FD),
        M3Role.SurfaceContainer to Color(0xFFEDF1F7),
        M3Role.SurfaceContainerHigh to Color(0xFFE3E8F1),
        M3Role.SurfaceContainerHighest to Color(0xFFD9E0EB),
        M3Role.SurfaceBright to Color(0xFFFAFBFE),
        M3Role.SurfaceDim to Color(0xFFD1D8E4),
        M3Role.SurfaceTint to Color(0xFF3D4E8B),
        M3Role.Outline to Color(0xFF707A8D),
        M3Role.OutlineVariant to Color(0xFFCBD2DF),
        M3Role.InverseSurface to Color(0xFF303747),
        M3Role.InverseOnSurface to Color(0xFFEDF1FA),
        M3Role.InversePrimary to Color(0xFFBAC7FA),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFDCE2FA),
        M3Role.PrimaryFixedDim to Color(0xFFBAC7FA),
        M3Role.OnPrimaryFixed to Color(0xFF192452),
        M3Role.OnPrimaryFixedVariant to Color(0xFF3D4E8B),
        M3Role.SecondaryFixed to Color(0xFFDDE3EF),
        M3Role.SecondaryFixedDim to Color(0xFFBEC8DC),
        M3Role.OnSecondaryFixed to Color(0xFF202A3B),
        M3Role.OnSecondaryFixedVariant to Color(0xFF475367),
        M3Role.TertiaryFixed to Color(0xFFECD8E9),
        M3Role.TertiaryFixedDim to Color(0xFFD7B7D4),
        M3Role.OnTertiaryFixed to Color(0xFF351D35),
        M3Role.OnTertiaryFixedVariant to Color(0xFF60445F)
    ),
    semantic = NightLightSemantic,
)

private val NightDarkSemantic = SemanticTokens(
    poAccent = Color(0xFFEDB27E),
    subscribed = Color(0xFF8CCFCA),
    sage = Color(0xFFC62828),
    link = Color(0xFFAAC7FF),
    quote = Color(0xFFC2D48D),
    sageText = Color(0xFFFFABA9),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF727680)
)

private val NightDark = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFFBAC7FA),
        M3Role.OnPrimary to Color(0xFF19265C),
        M3Role.PrimaryContainer to Color(0xFF35467D),
        M3Role.OnPrimaryContainer to Color(0xFFE2E7FF),
        M3Role.Secondary to Color(0xFFBEC8DC),
        M3Role.OnSecondary to Color(0xFF303C50),
        M3Role.SecondaryContainer to Color(0xFF46546A),
        M3Role.OnSecondaryContainer to Color(0xFFDEE5F3),
        M3Role.Tertiary to Color(0xFFD7B7D4),
        M3Role.OnTertiary to Color(0xFF432B43),
        M3Role.TertiaryContainer to Color(0xFF5C425B),
        M3Role.OnTertiaryContainer to Color(0xFFF3DFF0),
        M3Role.Error to Color(0xFFF2B8B5),
        M3Role.OnError to Color(0xFF601410),
        M3Role.ErrorContainer to Color(0xFF8C1D18),
        M3Role.OnErrorContainer to Color(0xFFF9DEDC),
        M3Role.Background to Color(0xFF0F141D),
        M3Role.OnBackground to Color(0xFFE0E5F0),
        M3Role.Surface to Color(0xFF141A24),
        M3Role.OnSurface to Color(0xFFE0E5F0),
        M3Role.SurfaceVariant to Color(0xFF202734),
        M3Role.OnSurfaceVariant to Color(0xFFBBC4D4),
        M3Role.SurfaceContainerLowest to Color(0xFF0A0F17),
        M3Role.SurfaceContainerLow to Color(0xFF181F2B),
        M3Role.SurfaceContainer to Color(0xFF222A38),
        M3Role.SurfaceContainerHigh to Color(0xFF2C3545),
        M3Role.SurfaceContainerHighest to Color(0xFF384151),
        M3Role.SurfaceBright to Color(0xFF434D5E),
        M3Role.SurfaceDim to Color(0xFF0F141D),
        M3Role.SurfaceTint to Color(0xFFBAC7FA),
        M3Role.Outline to Color(0xFF96A1B5),
        M3Role.OutlineVariant to Color(0xFF485468),
        M3Role.InverseSurface to Color(0xFFD9E0EB),
        M3Role.InverseOnSurface to Color(0xFF303747),
        M3Role.InversePrimary to Color(0xFF3D4E8B),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFDCE2FA),
        M3Role.PrimaryFixedDim to Color(0xFFBAC7FA),
        M3Role.OnPrimaryFixed to Color(0xFF192452),
        M3Role.OnPrimaryFixedVariant to Color(0xFF3D4E8B),
        M3Role.SecondaryFixed to Color(0xFFDDE3EF),
        M3Role.SecondaryFixedDim to Color(0xFFBEC8DC),
        M3Role.OnSecondaryFixed to Color(0xFF202A3B),
        M3Role.OnSecondaryFixedVariant to Color(0xFF475367),
        M3Role.TertiaryFixed to Color(0xFFECD8E9),
        M3Role.TertiaryFixedDim to Color(0xFFD7B7D4),
        M3Role.OnTertiaryFixed to Color(0xFF351D35),
        M3Role.OnTertiaryFixedVariant to Color(0xFF60445F)
    ),
    semantic = NightDarkSemantic,
)

private val NightTokens = PaletteTokens(light = NightLight, dark = NightDark)

// ------------------------------------------------------------------ 暮紫

private val DuskLightSemantic = SemanticTokens(
    poAccent = Color(0xFF8E4410),
    subscribed = Color(0xFF2F604C),
    sage = Color(0xFFC62828),
    link = Color(0xFF505A9F),
    quote = Color(0xFF52651F),
    sageText = Color(0xFFAC2127),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF868184)
)

private val DuskLight = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFF774663),
        M3Role.OnPrimary to Color(0xFFFFFFFF),
        M3Role.PrimaryContainer to Color(0xFFEDD3E0),
        M3Role.OnPrimaryContainer to Color(0xFF3C172D),
        M3Role.Secondary to Color(0xFF65535E),
        M3Role.OnSecondary to Color(0xFFFFFFFF),
        M3Role.SecondaryContainer to Color(0xFFE6D9E0),
        M3Role.OnSecondaryContainer to Color(0xFF2D2028),
        M3Role.Tertiary to Color(0xFF695A43),
        M3Role.OnTertiary to Color(0xFFFFFFFF),
        M3Role.TertiaryContainer to Color(0xFFE8DDC7),
        M3Role.OnTertiaryContainer to Color(0xFF302719),
        M3Role.Error to Color(0xFFB3261E),
        M3Role.OnError to Color(0xFFFFFFFF),
        M3Role.ErrorContainer to Color(0xFFF9DEDC),
        M3Role.OnErrorContainer to Color(0xFF410E0B),
        M3Role.Background to Color(0xFFFAF5F7),
        M3Role.OnBackground to Color(0xFF2A2126),
        M3Role.Surface to Color(0xFFFFFBFC),
        M3Role.OnSurface to Color(0xFF2A2126),
        M3Role.SurfaceVariant to Color(0xFFF1E7EC),
        M3Role.OnSurfaceVariant to Color(0xFF5F5058),
        M3Role.SurfaceContainerLowest to Color(0xFFFFFFFF),
        M3Role.SurfaceContainerLow to Color(0xFFFCF8FA),
        M3Role.SurfaceContainer to Color(0xFFF5EDF1),
        M3Role.SurfaceContainerHigh to Color(0xFFEEE3E9),
        M3Role.SurfaceContainerHighest to Color(0xFFE6D9E0),
        M3Role.SurfaceBright to Color(0xFFFFFBFC),
        M3Role.SurfaceDim to Color(0xFFDDCDD5),
        M3Role.SurfaceTint to Color(0xFF774663),
        M3Role.Outline to Color(0xFF7E6C77),
        M3Role.OutlineVariant to Color(0xFFD7C5CF),
        M3Role.InverseSurface to Color(0xFF3B2E35),
        M3Role.InverseOnSurface to Color(0xFFF6EAF0),
        M3Role.InversePrimary to Color(0xFFE3B0CA),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFEDD3E0),
        M3Role.PrimaryFixedDim to Color(0xFFE3B0CA),
        M3Role.OnPrimaryFixed to Color(0xFF3C172D),
        M3Role.OnPrimaryFixedVariant to Color(0xFF6A3E58),
        M3Role.SecondaryFixed to Color(0xFFE6D9E0),
        M3Role.SecondaryFixedDim to Color(0xFFD1BCC7),
        M3Role.OnSecondaryFixed to Color(0xFF2D2028),
        M3Role.OnSecondaryFixedVariant to Color(0xFF5A4A54),
        M3Role.TertiaryFixed to Color(0xFFE8DDC7),
        M3Role.TertiaryFixedDim to Color(0xFFD1C09F),
        M3Role.OnTertiaryFixed to Color(0xFF302719),
        M3Role.OnTertiaryFixedVariant to Color(0xFF594C39)
    ),
    semantic = DuskLightSemantic,
)

private val DuskDarkSemantic = SemanticTokens(
    poAccent = Color(0xFFEFB181),
    subscribed = Color(0xFFA5D0B9),
    sage = Color(0xFFC62828),
    link = Color(0xFFB7C5FF),
    quote = Color(0xFFC5D38F),
    sageText = Color(0xFFFFABA9),
    onSage = Color(0xFFFFFFFF),
    disabledInk = Color(0xFF786F75)
)

private val DuskDark = SchemeTokens(
    roles = mapOf(
        M3Role.Primary to Color(0xFFE3B0CA),
        M3Role.OnPrimary to Color(0xFF481C35),
        M3Role.PrimaryContainer to Color(0xFF60314B),
        M3Role.OnPrimaryContainer to Color(0xFFFFDCEA),
        M3Role.Secondary to Color(0xFFD1BCC7),
        M3Role.OnSecondary to Color(0xFF3D2C35),
        M3Role.SecondaryContainer to Color(0xFF57434D),
        M3Role.OnSecondaryContainer to Color(0xFFEEDAE4),
        M3Role.Tertiary to Color(0xFFD1C09F),
        M3Role.OnTertiary to Color(0xFF3C3221),
        M3Role.TertiaryContainer to Color(0xFF554831),
        M3Role.OnTertiaryContainer to Color(0xFFEEE1C5),
        M3Role.Error to Color(0xFFF2B8B5),
        M3Role.OnError to Color(0xFF601410),
        M3Role.ErrorContainer to Color(0xFF8C1D18),
        M3Role.OnErrorContainer to Color(0xFFF9DEDC),
        M3Role.Background to Color(0xFF171116),
        M3Role.OnBackground to Color(0xFFEBDDE4),
        M3Role.Surface to Color(0xFF1C151B),
        M3Role.OnSurface to Color(0xFFEBDDE4),
        M3Role.SurfaceVariant to Color(0xFF2A2028),
        M3Role.OnSurfaceVariant to Color(0xFFD2BEC9),
        M3Role.SurfaceContainerLowest to Color(0xFF100C10),
        M3Role.SurfaceContainerLow to Color(0xFF211922),
        M3Role.SurfaceContainer to Color(0xFF2B222B),
        M3Role.SurfaceContainerHigh to Color(0xFF362B35),
        M3Role.SurfaceContainerHighest to Color(0xFF423640),
        M3Role.SurfaceBright to Color(0xFF4D404A),
        M3Role.SurfaceDim to Color(0xFF171116),
        M3Role.SurfaceTint to Color(0xFFE3B0CA),
        M3Role.Outline to Color(0xFFA895A1),
        M3Role.OutlineVariant to Color(0xFF50414C),
        M3Role.InverseSurface to Color(0xFFE6D9E0),
        M3Role.InverseOnSurface to Color(0xFF3B2E35),
        M3Role.InversePrimary to Color(0xFF774663),
        M3Role.Scrim to Color(0xFF000000),
        M3Role.PrimaryFixed to Color(0xFFEDD3E0),
        M3Role.PrimaryFixedDim to Color(0xFFE3B0CA),
        M3Role.OnPrimaryFixed to Color(0xFF3C172D),
        M3Role.OnPrimaryFixedVariant to Color(0xFF6A3E58),
        M3Role.SecondaryFixed to Color(0xFFE6D9E0),
        M3Role.SecondaryFixedDim to Color(0xFFD1BCC7),
        M3Role.OnSecondaryFixed to Color(0xFF2D2028),
        M3Role.OnSecondaryFixedVariant to Color(0xFF5A4A54),
        M3Role.TertiaryFixed to Color(0xFFE8DDC7),
        M3Role.TertiaryFixedDim to Color(0xFFD1C09F),
        M3Role.OnTertiaryFixed to Color(0xFF302719),
        M3Role.OnTertiaryFixedVariant to Color(0xFF594C39)
    ),
    semantic = DuskDarkSemantic,
)

private val DuskTokens = PaletteTokens(light = DuskLight, dark = DuskDark)

/** 按配色取 token。非法 / 缺失已在 [ThemePalette.fromStored] 回落海青。 */
fun paletteTokens(palette: ThemePalette): PaletteTokens = when (palette) {
    ThemePalette.SEA -> SeaTokens
    ThemePalette.APRICOT -> ApricotTokens
    ThemePalette.PINE -> PineTokens
    ThemePalette.NIGHT -> NightTokens
    ThemePalette.DUSK -> DuskTokens
}

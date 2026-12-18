package com.b8.movietracker.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.b8.movietracker.domain.model.AppTheme

// ============================================================
// B8 色板
//
// 设计基调：以「珊瑚红 + 暖灰」作为品牌色（与分享卡片、桌面小组件同源），
// 深色模式的底色直接沿用分享卡片的 #1C1B29，让 App 内外的视觉语言一致。
//
// 规则：
//   1. 所有颜色只能从这里取，页面里不允许再出现 Color(0xFFxxxxxx) 字面量；
//   2. 语义色（评分、成功、警告、海报占位）走 B8ExtraColors，跟随深浅色切换；
//   3. 深浅两套色板保证正文对比度 ≥ 4.5:1、次要正文 ≥ 3:1。
// ============================================================

// ---------- 品牌基准色 ----------
val BrandCoral = Color(0xFFC6372F)          // 主色（浅色模式按钮/强调）
val BrandCoralLight = Color(0xFFFF6B6B)     // 品牌高亮（分享卡片、图表）
val BrandCoralContainer = Color(0xFFFFDAD5)
val BrandInk = Color(0xFF201A18)            // 暖黑，正文
val BrandPlum = Color(0xFF1C1B29)           // 深色模式表面色

// ---------- 浅色色板 ----------
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFC6372F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD5),
    onPrimaryContainer = Color(0xFF410001),

    secondary = Color(0xFF775651),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDAD5),
    onSecondaryContainer = Color(0xFF2C1512),

    tertiary = Color(0xFF3A6B7E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBEE9F7),
    onTertiaryContainer = Color(0xFF001F28),

    background = Color(0xFFFFF8F6),
    onBackground = Color(0xFF201A18),
    surface = Color(0xFFFFF8F6),
    onSurface = Color(0xFF201A18),
    surfaceVariant = Color(0xFFF3DED9),
    onSurfaceVariant = Color(0xFF53433F),
    surfaceTint = Color(0xFFC6372F),

    inverseSurface = Color(0xFF3A2D2A),
    inverseOnSurface = Color(0xFFFFEDE8),
    inversePrimary = Color(0xFFFFB4A9),

    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    outline = Color(0xFF85736E),
    outlineVariant = Color(0xFFD8C2BC),
    scrim = Color(0xFF000000),

    surfaceBright = Color(0xFFFFF8F6),
    surfaceDim = Color(0xFFE8D6D2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF1EE),
    surfaceContainer = Color(0xFFFCEDEA),
    surfaceContainerHigh = Color(0xFFF6E5E1),
    surfaceContainerHighest = Color(0xFFF0DFDB),
)

// ---------- 深色色板 ----------
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB4A9),
    onPrimary = Color(0xFF690003),
    primaryContainer = Color(0xFF93000A),
    onPrimaryContainer = Color(0xFFFFDAD5),

    secondary = Color(0xFFE7BDB6),
    onSecondary = Color(0xFF442925),
    secondaryContainer = Color(0xFF5D3F3A),
    onSecondaryContainer = Color(0xFFFFDAD5),

    tertiary = Color(0xFFA2CEDF),
    onTertiary = Color(0xFF023641),
    tertiaryContainer = Color(0xFF204D59),
    onTertiaryContainer = Color(0xFFBEE9F7),

    background = Color(0xFF16141C),
    onBackground = Color(0xFFEDE0DE),
    surface = BrandPlum,                    // 与分享卡片同色
    onSurface = Color(0xFFEDE0DE),
    surfaceVariant = Color(0xFF3A2F3D),
    onSurfaceVariant = Color(0xFFD8C2BC),
    surfaceTint = Color(0xFFFFB4A9),

    inverseSurface = Color(0xFFEDE0DE),
    inverseOnSurface = Color(0xFF3A2D2A),
    inversePrimary = Color(0xFFC6372F),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFFA08C87),
    outlineVariant = Color(0xFF53433F),
    scrim = Color(0xFF000000),

    surfaceBright = Color(0xFF3A3842),
    surfaceDim = Color(0xFF16141C),
    surfaceContainerLowest = Color(0xFF101018),
    surfaceContainerLow = Color(0xFF1F1D28),
    surfaceContainer = Color(0xFF232130),
    surfaceContainerHigh = Color(0xFF2D2A3A),
    surfaceContainerHighest = Color(0xFF383545),
)

/**
 * 语义扩展色：Material 色板里没有、但 B8 页面处处要用的颜色。
 *
 * 之所以单独抽出来，是为了让「评分金」「海报占位」「图片遮罩」在深浅色下都能
 * 各自取值，而不是在组件里写死一个 0xFFF57C00 导致深色模式瞎眼。
 */
@Immutable
data class B8ExtraColors(
    /** 评分数字/星星（深色下更亮） */
    val rating: Color,
    /** 评分胶囊底色 */
    val ratingContainer: Color,
    /** 「我的评分」等次级强调色 */
    val userRating: Color,
    /** 成功/已完成 */
    val success: Color,
    /** 警告/待映 */
    val warning: Color,
    /** 海报加载中/失败占位 */
    val posterPlaceholder: Color,
    /** 海报上的图标色 */
    val posterPlaceholderContent: Color,
    /** 图片上的半透明遮罩（返回/分享按钮底） */
    val scrimOverImage: Color,
)

val LightExtraColors = B8ExtraColors(
    rating = Color(0xFFE8A33D),
    ratingContainer = Color(0xFFFFF0D9),
    userRating = Color(0xFF3A6B7E),
    success = Color(0xFF2E7D5B),
    warning = Color(0xFFB26A00),
    posterPlaceholder = Color(0xFFF0E4E1),
    posterPlaceholderContent = Color(0xFFA98C86),
    scrimOverImage = Color(0x66000000),
)

val DarkExtraColors = B8ExtraColors(
    rating = Color(0xFFFFC66B),
    ratingContainer = Color(0xFF3A2E1B),
    userRating = Color(0xFF9FD3E8),
    success = Color(0xFF7BD3A8),
    warning = Color(0xFFFFC66B),
    posterPlaceholder = Color(0xFF2E2A38),
    posterPlaceholderContent = Color(0xFF6F6478),
    scrimOverImage = Color(0x66000000),
)

// ---------- 纯黑深色（OLED 省电） ----------
// 纯黑真黑：背景与 surface 都是 #000000，OLED 屏上黑色像素不发光，深色下最省电。
private val PureBlackColorScheme = darkColorScheme(
    primary = Color(0xFFFFB4A9),
    onPrimary = Color(0xFF690003),
    primaryContainer = Color(0xFF93000A),
    onPrimaryContainer = Color(0xFFFFDAD5),

    secondary = Color(0xFFE7BDB6),
    onSecondary = Color(0xFF442925),
    secondaryContainer = Color(0xFF4A2F2A),
    onSecondaryContainer = Color(0xFFFFDAD5),

    tertiary = Color(0xFFA2CEDF),
    onTertiary = Color(0xFF023641),
    tertiaryContainer = Color(0xFF204D59),
    onTertiaryContainer = Color(0xFFBEE9F7),

    background = Color(0xFF000000),
    onBackground = Color(0xFFF2EFEE),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2EFEE),
    surfaceVariant = Color(0xFF26232A),
    onSurfaceVariant = Color(0xFFCFC4C0),
    surfaceTint = Color(0xFFFFB4A9),

    inverseSurface = Color(0xFFF2EFEE),
    inverseOnSurface = Color(0xFF2A2523),
    inversePrimary = Color(0xFFC6372F),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFF8C7F7B),
    outlineVariant = Color(0xFF3A3336),
    scrim = Color(0xFF000000),

    surfaceBright = Color(0xFF2C2C30),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0B0D),
    surfaceContainer = Color(0xFF121214),
    surfaceContainerHigh = Color(0xFF1A1A1D),
    surfaceContainerHighest = Color(0xFF232327),
)

// ---------- 影院蓝 ----------
// 银幕冷调：深海军蓝底 + 冰蓝主色，接近放映厅的暗场。
private val CinemaBlueColorScheme = darkColorScheme(
    primary = Color(0xFF9CCBFF),
    onPrimary = Color(0xFF00325A),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFCFE6FF),

    secondary = Color(0xFFB8C7DC),
    onSecondary = Color(0xFF22303F),
    secondaryContainer = Color(0xFF37485C),
    onSecondaryContainer = Color(0xFFD6E3F5),

    tertiary = Color(0xFF8FD3E8),
    onTertiary = Color(0xFF00363F),
    tertiaryContainer = Color(0xFF0B4A55),
    onTertiaryContainer = Color(0xFFBEE9F7),

    background = Color(0xFF070B12),
    onBackground = Color(0xFFE6ECF5),
    surface = Color(0xFF0A1119),
    onSurface = Color(0xFFE6ECF5),
    surfaceVariant = Color(0xFF1D2634),
    onSurfaceVariant = Color(0xFFBAC6D6),
    surfaceTint = Color(0xFF9CCBFF),

    inverseSurface = Color(0xFFE6ECF5),
    inverseOnSurface = Color(0xFF22303F),
    inversePrimary = Color(0xFF2E6C99),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFF6B7A8D),
    outlineVariant = Color(0xFF2C3748),
    scrim = Color(0xFF000000),

    surfaceBright = Color(0xFF2C3648),
    surfaceDim = Color(0xFF070B12),
    surfaceContainerLowest = Color(0xFF050810),
    surfaceContainerLow = Color(0xFF0E1621),
    surfaceContainer = Color(0xFF121C29),
    surfaceContainerHigh = Color(0xFF16222F),
    surfaceContainerHighest = Color(0xFF1B2938),
)

// ---------- 焦糖红 ----------
// 暖棕琥珀：像老胶片与焦糖，主色偏橙红，适合夜间长时间浏览。
private val CaramelRedColorScheme = darkColorScheme(
    primary = Color(0xFFFFB68F),
    onPrimary = Color(0xFF5A1E00),
    primaryContainer = Color(0xFF7A2E0B),
    onPrimaryContainer = Color(0xFFFFDBCC),

    secondary = Color(0xFFE7C0AA),
    onSecondary = Color(0xFF42291C),
    secondaryContainer = Color(0xFF5B3F2F),
    onSecondaryContainer = Color(0xFFFFDBC8),

    tertiary = Color(0xFFD8C48A),
    onTertiary = Color(0xFF3A3000),
    tertiaryContainer = Color(0xFF54492A),
    onTertiaryContainer = Color(0xFFF4E4A6),

    background = Color(0xFF120B08),
    onBackground = Color(0xFFF4E4DB),
    surface = Color(0xFF160D09),
    onSurface = Color(0xFFF4E4DB),
    surfaceVariant = Color(0xFF2B1E17),
    onSurfaceVariant = Color(0xFFD9C3B6),
    surfaceTint = Color(0xFFFFB68F),

    inverseSurface = Color(0xFFF4E4DB),
    inverseOnSurface = Color(0xFF42291C),
    inversePrimary = Color(0xFFB4502A),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFF8D7264),
    outlineVariant = Color(0xFF43302A),
    scrim = Color(0xFF000000),

    surfaceBright = Color(0xFF3A2A21),
    surfaceDim = Color(0xFF120B08),
    surfaceContainerLowest = Color(0xFF0C0705),
    surfaceContainerLow = Color(0xFF1B110C),
    surfaceContainer = Color(0xFF21150F),
    surfaceContainerHigh = Color(0xFF271A13),
    surfaceContainerHighest = Color(0xFF2E1F17),
)

/** 主题 → 完整色板（所有页面只从这里取色） */
internal fun colorSchemeFor(theme: AppTheme): ColorScheme = when (theme) {
    AppTheme.LIGHT -> LightColorScheme
    AppTheme.PURE_BLACK -> PureBlackColorScheme
    AppTheme.CINEMA_BLUE -> CinemaBlueColorScheme
    AppTheme.CARAMEL_RED -> CaramelRedColorScheme
}

/** 主题 → 语义扩展色 */
internal fun extraColorsFor(theme: AppTheme): B8ExtraColors = when (theme) {
    AppTheme.LIGHT -> LightExtraColors
    AppTheme.PURE_BLACK, AppTheme.CINEMA_BLUE, AppTheme.CARAMEL_RED -> DarkExtraColors
}

/**
 * 主题的「代表色」——设置页里画色卡预览用（背景 / 主色 / 辅助色 / 文字色）。
 * 不依赖 Compose 环境，单测里也能直接做对比度校验。
 */
data class ThemeSwatch(
    val background: Color,
    val primary: Color,
    val secondary: Color,
    val onBackground: Color,
)

val AppTheme.swatch: ThemeSwatch
    get() = colorSchemeFor(this).let {
        ThemeSwatch(
            background = it.background,
            primary = it.primary,
            secondary = it.secondary,
            onBackground = it.onBackground,
        )
    }

val LocalB8ExtraColors = staticCompositionLocalOf { LightExtraColors }

internal fun b8LightColorScheme() = LightColorScheme

internal fun b8DarkColorScheme() = DarkColorScheme
package com.b8.movietracker.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import com.b8.movietracker.ui.theme.B8Breakpoint

/**
 * 三档宽度断点（与 Material3 WindowSizeClass 对齐）。
 *
 * 用它来做「手机竖屏 / 手机横屏 / 平板」的布局分支，而不是直接读
 * Configuration.screenWidthDp —— 后者在分屏、折叠屏展开时不准确。
 */
enum class WindowWidth {
    /** < 600dp：手机竖屏 */
    COMPACT,

    /** 600 ~ 839dp：手机横屏、小尺寸平板 */
    MEDIUM,

    /** ≥ 840dp：平板/大屏 */
    EXPANDED,
    ;

    val isCompact: Boolean get() = this == COMPACT
    val isExpanded: Boolean get() = this == EXPANDED

    /** 列表类页面用几列展示 */
    val listColumns: Int
        get() = when (this) {
            COMPACT -> 1
            MEDIUM -> 2
            EXPANDED -> 3
        }
}

@Composable
fun rememberWindowWidth(): WindowWidth {
    val width = LocalConfiguration.current.screenWidthDp
    return when {
        width >= B8Breakpoint.EXPANDED_WIDTH -> WindowWidth.EXPANDED
        width >= B8Breakpoint.MEDIUM_WIDTH -> WindowWidth.MEDIUM
        else -> WindowWidth.COMPACT
    }
}

/** 横屏判断：宽度明显大于高度时视为横屏 */
@Composable
fun rememberIsLandscape(): Boolean {
    val config = LocalConfiguration.current
    return config.screenWidthDp > config.screenHeightDp
}

/** 用 BoxWithConstraints 拿到真实可用宽度，便于按容器宽度（而非窗口）做自适应 */
@Composable
fun AdaptiveBox(
    content: @Composable (maxWidth: Dp) -> Unit,
) {
    BoxWithConstraints {
        content(maxWidth)
    }
}
package com.b8.movietracker.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * 是否启用「顶部渐变背景」（设置页开关，全局下发）。
 *
 * 用 staticCompositionLocal 而不是状态流：开关变化时整棵子树重建一次即可，
 * 不影响列表滚动性能。
 */
val LocalGradientBackground = staticCompositionLocalOf { true }

/**
 * 列表滚动视差偏移（像素）。
 *
 * 只取第一项已经露出的那部分：列表没开始滚时是 0，滑到底也不会突然跳变。
 */
@Composable
fun rememberParallaxOffset(state: LazyListState): Float {
    val offset by remember(state) {
        derivedStateOf {
            if (state.firstVisibleItemIndex == 0) {
                state.firstVisibleItemScrollOffset.toFloat()
            } else {
                state.firstVisibleItemScrollOffset.toFloat() + 2000f
            }
        }
    }
    return offset
}

/**
 * 顶部轻量渐变 + 轻微视差。
 *
 * 画在列表下层：颜色取自当前主题的主色/辅助色，低透明度叠在背景上，
 * 列表往上滚时按 0.35 的比例往上漂，形成"内容在动、光在慢慢跟"的层次感。
 * 关掉开关（[LocalGradientBackground] = false）时整块不组合，零开销。
 */
@Composable
fun GradientBackdrop(
    scrollOffset: Float,
    modifier: Modifier = Modifier,
) {
    if (!LocalGradientBackground.current) return
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(300.dp)
            .offset { IntOffset(0, -(scrollOffset * 0.35f).toInt()) }
            .background(
                Brush.verticalGradient(
                    0f to scheme.primary.copy(alpha = 0.16f),
                    0.55f to scheme.tertiary.copy(alpha = 0.07f),
                    1f to Color.Transparent,
                ),
            ),
    )
}
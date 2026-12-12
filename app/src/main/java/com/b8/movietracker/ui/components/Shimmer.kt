package com.b8.movietracker.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.b8.movietracker.ui.common.LocalListScrolling

/**
 * 骨架屏「扫光」效果。
 *
 * 用主题色里的 surfaceContainerHigh → surfaceContainerLowest 做一条斜向渐变，
 * 配合 infiniteRepeatTransition 让它从左扫到右。深色模式下这两档色同样成立，
 * 所以不需要单独为深色写一套参数。
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
) {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerLowest

    // 列表快速滑动时不要跑「无限扫光」动画：
    // 一屏十几个骨架屏各自跑一个 infiniteTransition，每帧都要重绘，
    // 是滑动掉帧的主要来源之一。滑动中改为静态底色，停下来再恢复扫光。
    if (LocalListScrolling.current) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(base),
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerProgress",
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    // 起点随进度右移，形成扫光；颜色区间比控件宽一倍，避免两侧硬边
                    start = Offset(x = progress * 900f - 450f, y = 0f),
                    end = Offset(x = progress * 900f + 450f, y = 320f),
                ),
            ),
    )
}

/** 骨架屏占位条（一行文字的高度），可指定宽度，不指定则由 modifier 决定 */
@Composable
fun SkeletonLine(
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    width: Dp? = null,
) {
    val sized = if (width != null) modifier.width(width) else modifier
    ShimmerBox(
        modifier = sized.height(height),
        shape = RoundedCornerShape(height / 2),
    )
}

/** 骨架屏占位块（矩形，可指定圆角）；width 为 null 时由 modifier 决定宽度 */
@Composable
fun SkeletonBlock(
    height: Dp,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    shape: Shape = MaterialTheme.shapes.small,
) {
    val sized = if (width != null) modifier.width(width) else modifier
    ShimmerBox(modifier = sized.height(height), shape = shape)
}
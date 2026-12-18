package com.b8.movietracker.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 统一的可点击修饰符：水波纹 + 按下轻微缩放。
 *
 * 为什么不用裸 `clickable`：
 * - 裸 clickable 在高版本 Compose 里默认没有水波纹（indication 需要显式给）；
 * - 列表项/卡片点击如果只有颜色变化，反馈偏弱；
 *   加一个 0.97 的缩放 + 弹簧回弹，点击手感更接近系统原生应用。
 *
 * 复用同一个 [interactionSource] 可以让「按下的缩放」与「水波纹」同步触发。
 */
fun Modifier.pressable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    this.pressScale(enabled = enabled, interactionSource = source)
        .clickable(
            interactionSource = source,
            indication = ripple(bounded = true),
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * 只加「按下缩放」，不接管点击（用于 Button 这类自己已经处理点击的组件）。
 *
 * 传入 [interactionSource] 时，Button 自身的按下状态会被读走，缩放即生效。
 */
@Composable
fun Modifier.pressScale(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 卡片点击（不缩放的版本）：只保留水波纹，用于整块卡片 */
@Composable
fun Modifier.rippleClickable(
    onClick: () -> Unit,
    enabled: Boolean = true,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return this.clickable(
        interactionSource = source,
        indication = ripple(bounded = true),
        enabled = enabled,
        onClick = onClick,
    )
}
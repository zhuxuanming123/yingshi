package com.b8.movietracker.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.b8.movietracker.R
import com.b8.movietracker.ui.components.pressScale
import com.b8.movietracker.ui.theme.B8Spacing

// ============================================================
// 统一的状态视图（加载中 / 空 / 错误）
//
// 全 App 只保留这一套视觉：插画图标 + 标题 + 说明 + 最多一个按钮，
// 页面之间不允许再各写一套「📭 暂无数据」。
// ============================================================

/** 加载中：居中转圈 + 一句说明（可作为骨架屏不可用时的兜底） */
@Composable
fun LoadingView(
    modifier: Modifier = Modifier,
    message: String = "正在加载…",
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                modifier = Modifier.size(40.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
            )
            Spacer(Modifier.height(B8Spacing.md))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 空态。
 *
 * @param title 主文案，如「片单还是空的」
 * @param description 补充说明，可为空
 * @param actionLabel / onAction 可选的引导按钮，如「去首页逛逛」
 */
@Composable
fun EmptyView(
    title: String = "暂无内容",
    modifier: Modifier = Modifier,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: Painter = painterResource(R.drawable.ic_film),
) {
    StateScaffold(
        icon = icon,
        iconBackground = MaterialTheme.colorScheme.primary,
        iconTint = MaterialTheme.colorScheme.primary,
        title = title,
        description = description,
        actionLabel = actionLabel,
        onAction = onAction,
        modifier = modifier,
    )
}

/** 错误态：图标 + 中文错误信息 + 重试按钮 */
@Composable
fun ErrorView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "加载失败",
) {
    StateScaffold(
        icon = painterResource(R.drawable.ic_cloud_off),
        iconBackground = MaterialTheme.colorScheme.error,
        iconTint = MaterialTheme.colorScheme.error,
        title = title,
        description = message,
        actionLabel = "点击重试",
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
private fun StateScaffold(
    icon: Painter,
    /** 主题色（主色/错误色），用于生成插画的渐变底 */
    iconBackground: Color,
    iconTint: Color,
    title: String,
    description: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier,
) {
    // 呼吸动画：插画整体 1.0↔1.06 缩放 + 光圈透明度渐变，弱化「死板占位」的感觉
    val breath = rememberInfiniteTransition(label = "stateBreath")
    val scale by breath.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "stateBreathScale",
    )
    val haloAlpha by breath.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "stateBreathHalo",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = B8Spacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // 插画：外层柔光圆 + 内层图标圆，深浅色都靠主题色透明度撑起来
            Box(
                modifier = Modifier
                    .size(128.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                iconBackground.copy(alpha = haloAlpha),
                                iconBackground.copy(alpha = 0f),
                            ),
                        ),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .background(iconBackground.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Spacer(Modifier.height(B8Spacing.md))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (!description.isNullOrBlank()) {
                Spacer(Modifier.height(B8Spacing.xs))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(B8Spacing.lg))
                val interaction = remember { MutableInteractionSource() }
                Button(
                    onClick = onAction,
                    modifier = Modifier.pressScale(interactionSource = interaction),
                    interactionSource = interaction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (iconBackground == MaterialTheme.colorScheme.error) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/**
 * 四态分发器：把 [UiState] 统一映射成骨架屏/空态/错误态/内容。
 *
 * 状态切换时做 240ms 的交叉淡入淡出：骨架屏淡出、内容淡入；
 * 同一类状态（例如 Success 里数据更新、分页追加）不触发动画，避免列表闪一下。
 *
 * @param loading 加载态插槽，默认居中转圈；列表页应传骨架屏（见 Skeletons.kt）
 */
@Composable
fun <T> UiStateView(
    state: UiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyTitle: String = "暂无内容",
    emptyDescription: String? = null,
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null,
    loading: @Composable () -> Unit = { LoadingView() },
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing))
        },
        contentKey = { it::class },
        label = "uiState",
    ) { current ->
        Box(Modifier.fillMaxSize()) {
            when (current) {
                is UiState.Loading -> loading()
                is UiState.Empty -> EmptyView(
                    title = emptyTitle,
                    description = emptyDescription,
                    actionLabel = emptyActionLabel,
                    onAction = onEmptyAction,
                )
                is UiState.Error -> ErrorView(message = current.message, onRetry = onRetry)
                is UiState.Success -> content(current.data)
            }
        }
    }
}

/** 小尺寸文本按钮（用于「清空」「重试」这类低频操作，保持视觉统一） */
@Composable
fun InlineTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}
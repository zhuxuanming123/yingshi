package com.b8.movietracker.ui.common

import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.b8.movietracker.R
import com.b8.movietracker.ui.theme.B8Spacing

// ============================================================
// 统一的三态视图（加载中 / 空 / 错误）
//
// 全 App 只保留这一套视觉：72dp 圆形图标底 + 标题 + 说明 + 最多一个按钮，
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
        // 用低饱和的现实底色 + 主题色图标。之前直接用 primaryContainer，
        // 深色模式下 primaryContainer 是 #93000A 的深红，全屏空态看起来像报错，
        // 视觉重量远超内容本身。
        iconBackground = MaterialTheme.colorScheme.surfaceVariant,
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
        // 半透明错误色而不是 errorContainer：深色下 errorContainer 是整块深红，
        // 面积太大时压迫感过强，错误语义用图标+文案已经足够。
        iconBackground = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
        iconTint = MaterialTheme.colorScheme.error,
        title = title,
        description = message,
        actionLabel = "重试",
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
private fun StateScaffold(
    icon: Painter,
    iconBackground: Color,
    iconTint: Color,
    title: String,
    description: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier,
) {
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
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(iconBackground, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(32.dp),
                )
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
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

/**
 * 三态分发器：把 [UiState] 统一映射成骨架屏/空态/错误态/内容。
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
    Box(modifier.fillMaxSize()) {
        when (state) {
            is UiState.Loading -> loading()
            is UiState.Empty -> EmptyView(
                title = emptyTitle,
                description = emptyDescription,
                actionLabel = emptyActionLabel,
                onAction = onEmptyAction,
            )
            is UiState.Error -> ErrorView(message = state.message, onRetry = onRetry)
            is UiState.Success -> content(state.data)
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
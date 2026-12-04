package com.b8.movietracker.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox as M3PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 下拉刷新容器。
 *
 * Material3 1.3 起官方提供了 `PullToRefreshBox`（内部自带指示器与边缘检测），
 * 早期版本（1.2.x）只有 `PullToRefreshContainer`，需要手动挂 nestedScroll 并自己
 * 控制「progress 为 0 时不要绘制」——这里统一收敛成一层薄封装，页面侧只关心
 * `isRefreshing` 与 `onRefresh`，后续升级 Material3 也不会再影响调用方。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    M3PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        content = content,
    )
}
@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.b8.movietracker.ui.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.ui.common.GradientBackdrop
import com.b8.movietracker.ui.common.ListScrollPerf
import com.b8.movietracker.ui.common.LocalListScrolling
import com.b8.movietracker.ui.common.rememberParallaxOffset
import com.b8.movietracker.ui.common.UiState
import com.b8.movietracker.ui.common.UiStateView
import com.b8.movietracker.ui.common.WindowWidth
import com.b8.movietracker.ui.common.rememberWindowWidth
import com.b8.movietracker.ui.components.HomeSkeleton
import com.b8.movietracker.ui.components.MovieGridSkeleton
import com.b8.movietracker.ui.components.MovieListItem
import com.b8.movietracker.ui.components.edgeStretch
import com.b8.movietracker.ui.components.rememberEdgeStretch
import com.b8.movietracker.ui.components.MoviePosterCard
import com.b8.movietracker.ui.components.PullToRefreshBox
import com.b8.movietracker.ui.components.sharedPosterModifier
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing

/**
 * 首页：为你推荐（横滑）+ 热门/筛选结果列表。
 * 布局响应式：
 *   - 手机竖屏（Compact）→ 单列图文列表，信息密度高。
 *   - 手机横屏/平板（Medium/Expanded）→ 2/3 列海报网格，避免一行只有一条的巨大留白。
 */
@Composable
fun HomeScreen(
    onMovieClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recommended by viewModel.recommendedMovies.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val hasMore by viewModel.hasMore.collectAsStateWithLifecycle()
    val criteria by viewModel.currentCriteria.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()

    // 回到前台时若还停留在错误态（冷启动瞬间网络未就绪等），自动重试，无需手动点「重试」。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.retryIfError()
    }

    var showFilter by remember { mutableStateOf(false) }
    val windowWidth = rememberWindowWidth()
    // 屏幕高度不足（手机横屏）时，竖版海报网格会把一屏塞满半张海报，
    // 反而比单列列表更难浏览，所以短屏一律退回列表形态。
    val isShortScreen = LocalConfiguration.current.screenHeightDp < 500
    val listState = rememberLazyListState()

    // 滑到倒数第 3 条附近就预加载下一页，避免用户滑到底看到空白等待。
    val reachedBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedBottom) {
        if (reachedBottom) viewModel.loadMore()
    }

    Column(modifier.fillMaxSize()) {
        HomeHeader(
            hasFilter = !criteria.isEmpty,
            onFilterClick = { showFilter = true },
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.weight(1f),
        ) {
            UiStateView(
                state = uiState,
                onRetry = viewModel::loadPopularMovies,
                emptyTitle = "没有找到匹配的影片",
                emptyDescription = "试试放宽评分或年份范围，或者重置筛选条件",
                emptyActionLabel = "重置筛选",
                onEmptyAction = viewModel::loadPopularMovies,
                loading = {
                    if (windowWidth == WindowWidth.COMPACT) {
                        HomeSkeleton()
                    } else {
                        MovieGridSkeleton(columns = windowWidth.listColumns)
                    }
                },
            ) { movies ->
                if (windowWidth == WindowWidth.COMPACT || isShortScreen) {
                    MovieList(
                        movies = movies,
                        // 横屏手机不展示推荐横滑区：底部导航 + 推荐区一挤，
                        // 主列表一条都露不出来，等于把主内容藏了。
                        recommendations = if (isShortScreen) emptyList() else recommended,
                        listState = listState,
                        isLoadingMore = isLoadingMore,
                        hasMore = hasMore,
                        onMovieClick = onMovieClick,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                } else {
                    MovieGrid(
                        movies = movies,
                        recommendations = recommended,
                        isLoadingMore = isLoadingMore,
                        hasMore = hasMore,
                        columns = windowWidth.listColumns,
                        onMovieClick = onMovieClick,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
            }
        }
    }

    if (showFilter) {
        FilterSheet(
            genres = genres,
            currentCriteria = criteria,
            onApply = { newCriteria ->
                showFilter = false
                viewModel.applyFilter(newCriteria)
            },
            onDismiss = { showFilter = false },
        )
    }
}

@Composable
private fun HomeHeader(
    hasFilter: Boolean,
    onFilterClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = B8Spacing.md, vertical = B8Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = "热门影视",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (hasFilter) "已应用筛选条件" else "正在热映与高分佳作",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onFilterClick) {
            Text(if (hasFilter) "筛选 ✓" else "筛选")
        }
    }
}

/** 手机竖屏：推荐横滑 + 单列列表 */
@Composable
private fun MovieList(
    movies: List<Movie>,
    recommendations: List<Movie>,
    listState: LazyListState,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onMovieClick: (Long) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    // 滑动中暂停图片加载 / 骨架屏动画（见 ScrollPerf.kt）
    val scrolling = ListScrollPerf(listState)
    // 拖到列表两端时的弹性拉伸（纯绘制期形变，不参与重组）
    val stretch = rememberEdgeStretch()
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // 顶部轻量渐变（设置里可关）
        GradientBackdrop(scrollOffset = rememberParallaxOffset(listState))
        CompositionLocalProvider(LocalListScrolling provides scrolling) {
        LazyColumn(
            state = listState,
            // 横屏时列表铺满 2280px 会一行只有一条、右侧大片空白，
            // 这里限制最大宽度并居中，接近平板的阅读体验。
            modifier = Modifier
                .widthIn(max = B8Size.contentMaxWidth)
                .fillMaxHeight()
                .fillMaxWidth()
                .edgeStretch(stretch),
            contentPadding = PaddingValues(start = B8Spacing.sm, end = B8Spacing.sm, bottom = B8Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(B8Spacing.xs),
        ) {
        if (recommendations.isNotEmpty()) {
            item(key = "recommend_section", contentType = "recommend") {
                RecommendSection(
                    movies = recommendations,
                    onMovieClick = onMovieClick,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                )
            }
        }
        // contentType 让 LazyColumn 把「同一种布局」的条目归到同一个复用槽位，
        // 复用 item 组合时不必丢弃父节点与 LayoutNode，减少 inflate/测量次数。
        items(movies, key = { it.id }, contentType = { "movie" }) { movie ->
            MovieListItem(
                movie = movie,
                onClick = { onMovieClick(movie.id) },
                // 加载更多时新卡片滑入而不是"啪"地出现；已有条目位置变化也走同一动画
                modifier = Modifier.animateItem(),
                posterModifier = sharedPosterModifier(
                    sharedTransitionScope, animatedVisibilityScope, movie.id,
                ),
            )
        }
        item(key = "load_more_footer", contentType = "footer") {
            LoadMoreFooter(isLoadingMore = isLoadingMore, hasMore = hasMore)
        }
        }
        }
    }
}

/** 横屏/平板：海报网格 */
@Composable
private fun MovieGrid(
    movies: List<Movie>,
    recommendations: List<Movie>,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    columns: Int,
    onMovieClick: (Long) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val gridState = rememberLazyGridState()
    val scrolling = ListScrollPerf(gridState)
    val stretch = rememberEdgeStretch()
    CompositionLocalProvider(LocalListScrolling provides scrolling) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .edgeStretch(stretch),
        contentPadding = PaddingValues(
            start = B8Spacing.md,
            end = B8Spacing.md,
            top = B8Spacing.xs,
            bottom = B8Spacing.lg,
        ),
        horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(B8Spacing.md),
    ) {
        if (recommendations.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "recommend") {
                RecommendSection(
                    movies = recommendations,
                    onMovieClick = onMovieClick,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                )
            }
        }
        items(movies, key = { it.id }, contentType = { "grid_movie" }) { movie ->
            MoviePosterCard(
                movie = movie,
                onClick = { onMovieClick(movie.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
                posterModifier = sharedPosterModifier(
                    sharedTransitionScope, animatedVisibilityScope, movie.id,
                ),
                posterHeight = if (columns == 2) 210.dp else 190.dp,
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "footer") {
            LoadMoreFooter(isLoadingMore = isLoadingMore, hasMore = hasMore)
        }
    }
    }
}

/** 为你推荐：横滑海报卡片 */
@Composable
private fun RecommendSection(
    movies: List<Movie>,
    onMovieClick: (Long) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    // 横屏（屏幕高度只有 400dp 左右）时，首页推荐区按竖屏尺寸会吃掉半屏，
    // 下面网格一条都露不出来，所以短屏用缩小版卡片。
    val isShort = LocalConfiguration.current.screenHeightDp < 500
    val cardWidth = if (isShort) 96.dp else B8Size.recommendCardWidth
    val cardPosterHeight = if (isShort) 126.dp else B8Size.recommendCardHeight

    Column(modifier = Modifier.padding(top = B8Spacing.xs, bottom = B8Spacing.xs)) {
        Text(
            text = "为你推荐",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = B8Spacing.md),
        )
        Spacer(Modifier.height(B8Spacing.xs))
        LazyRow(
            contentPadding = PaddingValues(horizontal = B8Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        ) {
            items(movies, key = { "rec_${it.id}" }) { movie ->
                // 推荐卡片不参与共享元素转场：同一部影片很可能同时出现在下方列表/网格，
                // 两处使用同一个 shared key 会互相抢占，导致其中一处海报直接不渲染。
                MoviePosterCard(
                    movie = movie,
                    onClick = { onMovieClick(movie.id) },
                    modifier = Modifier.width(cardWidth),
                    posterHeight = cardPosterHeight,
                )
            }
        }
    }
}

/** 列表底部：加载更多 / 到底提示 */
@Composable
private fun LoadMoreFooter(
    isLoadingMore: Boolean,
    hasMore: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = B8Spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoadingMore -> CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            !hasMore -> Text(
                text = "没有更多了",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
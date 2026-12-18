@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.b8.movietracker.ui.mylist

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import com.b8.movietracker.ui.common.B8Motion
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.b8.movietracker.domain.model.Genre
import com.b8.movietracker.domain.statistics.WatchStatistics
import com.b8.movietracker.ui.common.GradientBackdrop
import com.b8.movietracker.ui.common.ListScrollPerf
import com.b8.movietracker.ui.common.LocalListScrolling
import com.b8.movietracker.ui.common.rememberParallaxOffset
import com.b8.movietracker.ui.common.UiStateView
import com.b8.movietracker.ui.components.MovieListItem
import com.b8.movietracker.ui.components.MyListSkeleton
import com.b8.movietracker.ui.components.sharedPosterModifier
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.ui.theme.b8Colors
import java.util.Locale
import androidx.compose.foundation.layout.Box

/**
 * 我的片单：想看 / 已看两个 Tab，已看 Tab 顶部附带观影统计。
 *
 * 上映提醒的开关**只在设置页**出现，这里只展示当前状态并给出跳转入口，
 * 避免同一条配置出现两个互相矛盾的开关。
 */
@Composable
fun MyListScreen(
    onMovieClick: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAchievements: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: MyListViewModel = hiltViewModel(),
) {
    val wantToWatch by viewModel.wantToWatch.collectAsStateWithLifecycle()
    val watched by viewModel.watched.collectAsStateWithLifecycle()
    val statistics by viewModel.statistics.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val reminderEnabled by viewModel.reminderEnabled.collectAsStateWithLifecycle()
    val reminderTimeLabel by viewModel.reminderTimeLabel.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = B8Spacing.md,
                    end = B8Spacing.md,
                    top = B8Spacing.md,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "我的片单",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "想看与已看，都记在这里",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 成就墙入口：放在标题右侧，与「想看/已看」同一视觉层级
            TextButton(
                onClick = onOpenAchievements,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = B8Spacing.xs,
                ),
            ) {
                Text(text = "🏆 成就", style = MaterialTheme.typography.labelLarge)
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { AnimatedTabLabel(text = "想看", selected = selectedTab == 0) },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { AnimatedTabLabel(text = "已看", selected = selectedTab == 1) },
            )
        }

        val currentState = if (selectedTab == 0) wantToWatch else watched

        UiStateView(
            state = currentState,
            // 响应式数据源：重试即重新订阅，这里直接复用 ViewModel 的空实现
            onRetry = { },
            emptyTitle = if (selectedTab == 0) "还没有想看的影片" else "还没有已看的影片",
            emptyDescription = if (selectedTab == 0) {
                "去首页挑几部，点「想看」就会出现在这里"
            } else {
                "看完一部就在详情页标记「已看」，还能顺手打个分"
            },
            loading = { MyListSkeleton() },
        ) { movies ->
            val listState = rememberLazyListState()
            val scrolling = ListScrollPerf(listState)
            Box(Modifier.fillMaxSize()) {
            // 顶部轻量渐变（设置里可关）
            GradientBackdrop(scrollOffset = rememberParallaxOffset(listState))
            CompositionLocalProvider(LocalListScrolling provides scrolling) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = B8Spacing.sm, end = B8Spacing.sm, bottom = B8Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(B8Spacing.xs),
            ) {
                if (selectedTab == 1) {
                    item(key = "stats", contentType = "stats") {
                        StatsCard(statistics = statistics, genres = genres)
                    }
                }
                item(key = "reminder", contentType = "reminder") {
                    ReminderRow(
                        reminderEnabled = reminderEnabled,
                        reminderTimeLabel = reminderTimeLabel,
                        onOpenSettings = onOpenSettings,
                    )
                }
                items(movies, key = { it.id }, contentType = { "movie" }) { movie ->
                    MovieListItem(
                        movie = movie,
                        onClick = { onMovieClick(movie.id) },
                        posterModifier = sharedPosterModifier(
                            sharedTransitionScope, animatedVisibilityScope, movie.id,
                        ),
                    )
                }
            }
            }
            }
        }
    }
}


@Composable
private fun ReminderRow(
    reminderEnabled: Boolean,
    reminderTimeLabel: String,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = B8Spacing.md, vertical = B8Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (reminderEnabled) {
                "上映提醒已开启 · 每天 $reminderTimeLabel"
            } else {
                "上映提醒未开启"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onOpenSettings) {
            Text("去设置")
        }
    }
}

/** 观影统计卡片 */
@Composable
private fun StatsCard(statistics: WatchStatistics, genres: List<Genre>) {
    val genreNameMap = remember(genres) { genres.associate { it.id to it.name } }
    val extra = b8Colors()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = B8Spacing.md, vertical = B8Spacing.sm),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(B8Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                StatItem(
                    value = "${statistics.totalWatched}",
                    label = "已看总数",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                )
                StatItem(
                    value = String.format(Locale.US, "%.1f", statistics.averageRating),
                    label = "平均评分",
                    valueColor = extra.rating,
                )
                StatItem(
                    value = "${statistics.watchedThisMonth}",
                    label = "本月观影",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (statistics.genreDistribution.isNotEmpty()) {
                Spacer(Modifier.height(B8Spacing.sm))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(B8Spacing.sm))
                Text(
                    text = "类型分布",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(B8Spacing.xxs))
                statistics.genreDistribution.entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .forEach { (genreId, count) ->
                        Text(
                            text = "${genreNameMap[genreId] ?: "其他"}：$count 部",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
            }
        }
    }
}

@Composable
private fun StatItem(value: String, label: String, valueColor: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 页内 Tab 文字：选中放大一点、变实，未选中缩回并变淡。
 *
 * 只动绘制层，文字基线不动，所以切换时不会出现「文字上下跳」。
 */
@Composable
private fun AnimatedTabLabel(text: String, selected: Boolean) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.9f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "tabScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.65f,
        animationSpec = tween(B8Motion.Fast),
        label = "tabAlpha",
    )
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        },
    )
}

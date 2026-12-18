package com.b8.movietracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing

/**
 * 骨架屏与真实内容「同构」：卡片外框、圆角、内边距都复用 [B8Size] 里的令牌，
 * 数据加载完成后布局不会跳变。
 */
private fun skeletonCardShape() = RoundedCornerShape(B8Size.cardCornerRadius)

/** 骨架屏里的「卡片」容器：与 [MoviePosterCard] 相同的悬浮卡片外观 */
@Composable
private fun SkeletonCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = skeletonCardShape(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(B8Size.cardInset)) { content() }
    }
}

/**
 * 首页骨架屏：标题占位 → 推荐横滑占位 → 竖向列表占位。
 */
@Composable
fun HomeSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = B8Spacing.md, vertical = B8Spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonLine(width = 120.dp, height = 20.dp)
            SkeletonLine(width = 72.dp, height = 32.dp)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = B8Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        ) {
            items(4) {
                SkeletonCard(modifier = Modifier.width(B8Size.recommendCardWidth)) {
                    SkeletonBlock(
                        height = B8Size.recommendCardHeight,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(B8Size.cardPosterRadius),
                    )
                    Spacer(Modifier.height(B8Spacing.xs))
                    SkeletonLine(modifier = Modifier.fillMaxWidth(0.9f), height = 12.dp)
                    Spacer(Modifier.height(B8Spacing.xxs))
                    SkeletonLine(modifier = Modifier.fillMaxWidth(0.55f), height = 10.dp)
                }
            }
        }
        Spacer(Modifier.height(B8Spacing.md))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = B8Spacing.sm,
                end = B8Spacing.sm,
                bottom = B8Spacing.lg,
            ),
            verticalArrangement = Arrangement.spacedBy(B8Spacing.xs),
        ) {
            items(6) { MovieRowSkeleton() }
        }
    }
}

/** 列表项骨架（卡片 + 海报 + 四行文字） */
@Composable
fun MovieRowSkeleton(modifier: Modifier = Modifier) {
    SkeletonCard(
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        ) {
            SkeletonBlock(
                width = B8Size.listPosterWidth,
                height = B8Size.listPosterHeight,
                shape = RoundedCornerShape(B8Size.cardPosterRadius),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = B8Spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(B8Spacing.xs),
            ) {
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.72f), height = 18.dp)
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.45f), height = 12.dp)
                Spacer(Modifier.height(B8Spacing.xxs))
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.95f), height = 12.dp)
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.8f), height = 12.dp)
            }
        }
    }
}

/** 网格骨架（平板/横屏的首页、搜索、片单共用） */
@Composable
fun MovieGridSkeleton(
    columns: Int,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(B8Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(B8Spacing.sm),
    ) {
        items(if (columns == 1) 6 else columns * 3) {
            SkeletonCard {
                SkeletonBlock(
                    height = B8Size.recommendCardHeight,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(B8Size.cardPosterRadius),
                )
                Spacer(Modifier.height(B8Spacing.xs))
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.8f), height = 14.dp)
                Spacer(Modifier.height(B8Spacing.xxs))
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.5f), height = 11.dp)
            }
        }
    }
}

/** 详情页骨架：头图 + 标题 + 正文 + 按钮 */
@Composable
fun DetailSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        SkeletonBlock(
            height = B8Size.detailHeroHeight,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(
                bottomStart = B8Spacing.lg,
                bottomEnd = B8Spacing.lg,
            ),
        )
        Column(Modifier.padding(B8Spacing.md)) {
            SkeletonLine(modifier = Modifier.fillMaxWidth(0.6f), height = 26.dp)
            Spacer(Modifier.height(B8Spacing.sm))
            SkeletonLine(modifier = Modifier.fillMaxWidth(0.3f), height = 14.dp)
            Spacer(Modifier.height(B8Spacing.lg))
            repeat(3) {
                SkeletonLine(modifier = Modifier.fillMaxWidth(1f), height = 12.dp)
                Spacer(Modifier.height(B8Spacing.xs))
            }
            Spacer(Modifier.height(B8Spacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm)) {
                SkeletonBlock(
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp),
                )
                SkeletonBlock(
                    height = 44.dp,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp),
                )
            }
        }
    }
}

/** 片单页骨架：Tab 占位 + 统计卡占位 + 列表占位 */
@Composable
fun MyListSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(B8Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(B8Spacing.md),
        ) {
            SkeletonLine(width = 64.dp, height = 20.dp)
            SkeletonLine(width = 64.dp, height = 20.dp)
        }
        SkeletonBlock(
            height = 96.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = B8Spacing.md),
            shape = RoundedCornerShape(B8Size.cardCornerRadius),
        )
        Spacer(Modifier.height(B8Spacing.md))
        LazyColumn(
            contentPadding = PaddingValues(horizontal = B8Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(B8Spacing.xs),
        ) {
            items(4) { MovieRowSkeleton() }
        }
    }
}

/** 搜索页骨架：搜索框 + 结果卡片 */
@Composable
fun SearchSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = B8Spacing.md),
    ) {
        Spacer(Modifier.height(B8Spacing.sm))
        SkeletonBlock(
            height = 52.dp,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
        )
        Spacer(Modifier.height(B8Spacing.md))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(B8Spacing.xs),
        ) {
            items(5) { MovieRowSkeleton() }
        }
    }
}
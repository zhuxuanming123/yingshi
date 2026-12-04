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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing

/**
 * 首页骨架屏：标题占位 → 推荐横滑占位 → 竖向列表占位。
 *
 * 骨架屏只画「和真实内容同构」的占位块，不做假数据，这样加载完成后
 * 布局不会跳变（与真实组件共用同一套尺寸常量）。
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
                Column {
                    SkeletonBlock(
                        width = B8Size.recommendCardWidth,
                        height = B8Size.recommendCardHeight,
                        shape = MaterialTheme.shapes.small,
                    )
                    Spacer(Modifier.height(B8Spacing.xs))
                    SkeletonLine(width = 76.dp, height = 12.dp)
                }
            }
        }
        Spacer(Modifier.height(B8Spacing.lg))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = B8Spacing.lg),
        ) {
            items(6) { MovieRowSkeleton() }
        }
    }
}

/** 列表项骨架（海报 + 四行文字） */
@Composable
fun MovieRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = B8Spacing.md, vertical = B8Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(B8Spacing.md),
    ) {
        SkeletonBlock(
            width = B8Size.listPosterWidth,
            height = B8Size.listPosterHeight,
            shape = MaterialTheme.shapes.small,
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
            Column {
                SkeletonBlock(
                    height = B8Size.recommendCardHeight,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                )
                Spacer(Modifier.height(B8Spacing.xs))
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.8f), height = 14.dp)
                Spacer(Modifier.height(B8Spacing.xxs))
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.5f), height = 11.dp)
            }
        }
    }
}

/** 详情页骨架：大海报 + 标题 + 正文 + 按钮 */
@Composable
fun DetailSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        SkeletonBlock(
            height = B8Size.detailPosterHeight,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraSmall,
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
                SkeletonBlock(height = 44.dp, modifier = Modifier.weight(1f))
                SkeletonBlock(height = 44.dp, modifier = Modifier.weight(1f))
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
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(Modifier.height(B8Spacing.md))
        LazyColumn { items(4) { MovieRowSkeleton() } }
    }
}

/** 搜索页骨架 */
@Composable
fun SearchSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(B8Spacing.md),
    ) {
        SkeletonBlock(
            height = 52.dp,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
        )
        Spacer(Modifier.height(B8Spacing.md))
        LazyColumn { items(5) { MovieRowSkeleton() } }
    }
}
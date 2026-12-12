package com.b8.movietracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.b8.movietracker.R
import com.b8.movietracker.ui.common.LocalListScrolling
import com.b8.movietracker.ui.theme.b8Colors

/**
 * 可复用的海报图片组件。
 *
 * 四种状态都有明确视觉：
 *   1. posterUrl 为空 → 主题占位色 + 胶片图标（不发请求）
 *   2. 加载中        → 主题占位色 + 骨架屏扫光
 *   3. 加载成功      → 图片（可裁剪/圆角由调用方传入的 [shape] 决定）
 *   4. 加载失败      → 主题占位色 + 胶片图标（Coil 已捕获异常，不会崩溃）
 *
 * 颜色全部走主题（[b8Colors]），深色模式下是深灰紫而不是刺眼的浅灰。
 */
@Composable
fun PosterImage(
    posterUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = MaterialTheme.shapes.small,
) {
    val extra = b8Colors()
    // 列表滑动中：不再为新出现的条目发起图片请求（详情页等非列表场景恒为 false）
    val scrolling = LocalListScrolling.current
    var loaded by remember(posterUrl) { mutableStateOf(false) }
    var failed by remember(posterUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(shape)
            .background(extra.posterPlaceholder),
        contentAlignment = Alignment.Center,
    ) {
        when {
            posterUrl.isNullOrBlank() -> PosterFallbackIcon()
            // 滑动中且本次进入组合时还没加载过：只留静态占位，等滑动结束再真正加载
            scrolling && !loaded && !failed -> Unit
            else -> {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale,
                    onState = { state ->
                        when (state) {
                            is AsyncImagePainter.State.Success -> loaded = true
                            is AsyncImagePainter.State.Error -> failed = true
                            else -> Unit
                        }
                    },
                )
                // 加载中盖一层扫光，加载完成/失败后移除
                if (!loaded && !failed) {
                    ShimmerBox(modifier = Modifier.fillMaxSize(), shape = shape)
                }
                if (failed) {
                    PosterFallbackIcon()
                }
            }
        }
    }
}

@Composable
private fun PosterFallbackIcon() {
    Icon(
        painter = painterResource(R.drawable.ic_film),
        contentDescription = null,
        tint = b8Colors().posterPlaceholderContent,
        modifier = Modifier.size(28.dp),
    )
}
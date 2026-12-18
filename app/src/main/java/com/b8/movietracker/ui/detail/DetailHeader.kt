package com.b8.movietracker.ui.detail

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.ui.components.PosterImage
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.ui.theme.PosterPalette

/**
 * 详情页头部：「大图海报 → 顶栏缩略图」的连续折叠。
 *
 * 折叠完全由滚动进度 [progress] 驱动（0 = 展开，1 = 收起），用简单的尺寸/位置插值实现：
 *  - 海报始终是 2:3 竖版，从「居中大图」等比缩到「顶栏 48dp 缩略图」，不会被裁成方形；
 *  - 背景是纯深色渐变（不再铺第二张海报），折叠后整体淡出，不会有「重影/残留」；
 *  - 顶栏标题与评分在 progress > 0.85 后按文字自身透明度淡入，避免和收缩中的海报叠字。
 *
 * 不用 MotionLayout：MotionLayout 对 scale + 固定约束的组合插值在不同设备上表现不一致
 * （模拟器上出现过裁剪与文字被裁），这里改成显式插值，行为完全可预期，也不影响流畅度
 * —— 每帧只是两次 lerp，没有额外动画协程。
 */
@Composable
internal fun DetailHeader(
    movie: Movie,
    trailerKey: String?,
    ratingLabel: String,
    progress: Float,
    posterModifier: Modifier,
    onPlayTrailer: (String) -> Unit,
    modifier: Modifier = Modifier,
    palette: PosterPalette? = null,
) {
    val p = progress.coerceIn(0f, 1f)
    // 顶栏文字在折叠尾声才淡入，避免和还在收缩的大图海报叠字
    val barAlpha = ((p - 0.85f) / 0.15f).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds(),
    ) {
        val heroWidth = maxWidth
        val heroHeight = maxHeight

        // 1) 背景层：海报放大 + 高斯模糊（后台预计算好的 [PosterPalette.backdrop]）+ 取色渐变遮罩，
//    折叠后期整体淡出，露出顶栏实底。取色失败时回退到中性深色渐变。
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 注意顺序：alpha 必须在 background 之前，否则背景不受透明度影响（会留下残留底色）
                .alpha((1f - p * 1.4f).coerceIn(0f, 1f)),
        ) {
            val backdrop = palette?.backdrop
            if (backdrop != null) {
                Image(
                    bitmap = backdrop,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to (palette?.backdropTop ?: Color(0xFF232028)).copy(alpha = 0.72f),
                            1f to (palette?.backdropBottom ?: Color(0xFF121014)).copy(alpha = 0.94f),
                        ),
                    ),
            )
        }

        // 2) 海报层：2:3 竖版，从居中大图等比缩到顶栏缩略图
        val posterWidth = lerp(220.dp, 48.dp, p)
        val posterHeight = posterWidth * 1.5f
        val posterLeft = lerp((heroWidth - posterWidth) / 2f, 72.dp, p)
        val posterTop = lerp((heroHeight - posterHeight) / 2f, 12.dp, p)
        Box(
            modifier = Modifier
                .offset(x = posterLeft, y = posterTop)
                .size(posterWidth, posterHeight)
                .clip(MaterialTheme.shapes.medium),
        ) {
            PosterImage(
                posterUrl = movie.posterUrl,
                contentDescription = "${movie.title} 海报",
                modifier = Modifier
                    .fillMaxSize()
                    .then(posterModifier),
                contentScale = ContentScale.Crop,
                shape = MaterialTheme.shapes.medium,
            )
            // 折叠过半后播放键淡出，避免缩略图里挤一个小圆点
            if (trailerKey != null && p < 0.5f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { onPlayTrailer(trailerKey) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "播放预告片",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }

        // 3) 顶栏文字层：与缩略图垂直居中，靠文字自身 alpha 淡入
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(
                modifier = Modifier.padding(start = 132.dp, end = B8Spacing.md),
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = barAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = ratingLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = barAlpha),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 低配设备判定：低内存机型（isLowRamDevice）或小核数机器上关闭折叠动效与共享元素转场，
 * 只保留静态布局，优先保证滑动流畅。
 */
@Composable
internal fun rememberLowPerformanceDevice(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val lowRam = am?.isLowRamDevice == true
        val cores = Runtime.getRuntime().availableProcessors()
        android.util.Log.d("B8Perf", "lowRam=$lowRam cores=$cores")
        lowRam || cores <= 2
    }
}
package com.b8.movietracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing

/**
 * 海报卡片：竖版海报 + 标题 + 年份，评分以渐变标签压在海报左下角。
 *
 * 交互与动效：
 * - 整卡可点（水波纹 + 按下缩放，见 [pressable]）
 * - 滑入/滑出视口时透明度与缩放轻微过渡（[cardEntrance]）
 * - 滑动时海报做反向慢速偏移，产生视差（[cardParallax]）
 */
@Composable
fun MoviePosterCard(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterModifier: Modifier = Modifier,
    posterHeight: Dp = B8Size.recommendCardHeight,
    showRating: Boolean = true,
) {
    val motion = rememberCardMotion()
    val shape = RoundedCornerShape(B8Size.cardCornerRadius)
    val posterShape = RoundedCornerShape(B8Size.cardPosterRadius)

    Surface(
        onClick = onClick,
        modifier = modifier
            .cardMotion(motion)
            .cardEntrance(motion),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier.padding(B8Spacing.xs + 2.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(posterHeight)
                    .clip(posterShape),
            ) {
                // 视差层比容器略大，偏移时不露边
                PosterImage(
                    posterUrl = movie.posterUrl,
                    contentDescription = movie.title,
                    modifier = posterModifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                        }
                        .cardParallax(motion),
                    shape = posterShape,
                    contentScale = ContentScale.Crop,
                )
                if (showRating) {
                    RatingBadge(
                        voteAverage = movie.voteAverage,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp),
                        compact = true,
                    )
                }
            }
            Spacer(Modifier.height(B8Spacing.xs))
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                // 固定两行高度，保证同一行卡片底部对齐
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val year = movie.releaseDate?.take(4)
            if (year != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = year,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
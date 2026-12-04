package com.b8.movietracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.ui.theme.b8Colors
import com.b8.movietracker.util.RatingFormatter

/**
 * 海报卡片：竖版海报 + 标题 + 评分。
 *
 * 用于「为你推荐」横滑、平板/横屏网格。点击整卡触发 [onClick]（水波纹 + 缩放），
 * 海报可通过 [posterModifier] 接入共享元素转场。
 */
@Composable
fun MoviePosterCard(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterModifier: Modifier = Modifier,
    posterWidth: Dp = B8Size.recommendCardWidth,
    posterHeight: Dp = B8Size.recommendCardHeight,
    showRating: Boolean = true,
) {
    val extra = b8Colors()
    Column(
        modifier = modifier.pressable(onClick = onClick),
        verticalArrangement = Arrangement.Top,
    ) {
        PosterImage(
            posterUrl = movie.posterUrl,
            contentDescription = movie.title,
            modifier = posterModifier
                .fillMaxWidth()
                .height(posterHeight),
            shape = MaterialTheme.shapes.small,
        )
        Spacer(Modifier.height(B8Spacing.xs))
        Text(
            text = movie.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (showRating) {
            Spacer(Modifier.height(B8Spacing.xxs))
            Text(
                text = RatingFormatter.label(movie.voteAverage),
                style = MaterialTheme.typography.labelSmall,
                color = if (RatingFormatter.hasRating(movie.voteAverage)) {
                    extra.rating
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
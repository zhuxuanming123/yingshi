package com.b8.movietracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.ui.theme.B8Size
import com.b8.movietracker.ui.theme.B8Spacing
import com.b8.movietracker.ui.theme.b8Colors
import com.b8.movietracker.util.RatingFormatter
import java.util.Locale

/**
 * 列表中的影片条目：海报 + 标题 + 年份/评分 + 我的评分/短评。
 *
 * 交互：整行可点（水波纹 + 按下缩放），海报可额外传入 [posterModifier] 以支持
 * 「列表 → 详情」的共享元素转场。
 */
@Composable
fun MovieListItem(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterModifier: Modifier = Modifier,
) {
    val extra = b8Colors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(horizontal = B8Spacing.md, vertical = B8Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(B8Spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        PosterImage(
            posterUrl = movie.posterUrl,
            contentDescription = movie.title,
            modifier = posterModifier
                .width(B8Size.listPosterWidth)
                .height(B8Size.listPosterHeight),
            shape = MaterialTheme.shapes.small,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(B8Spacing.xxs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val year = movie.releaseDate?.take(4)
                if (year != null) {
                    Text(
                        text = year,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(B8Spacing.xs))
                }
                Text(
                    text = RatingFormatter.label(movie.voteAverage),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (RatingFormatter.hasRating(movie.voteAverage)) {
                        extra.rating
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.SemiBold,
                )
                if (movie.userRating != null) {
                    Spacer(Modifier.width(B8Spacing.sm))
                    Text(
                        text = "我的 ${String.format(Locale.US, "%.1f", movie.userRating)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.userRating,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // 有短评优先显示短评（用户自己写的更有信息量），否则用简介填充，
            // 避免海报高度带来的右侧大片留白
            val secondary = movie.review?.takeIf { it.isNotBlank() } ?: movie.overview
            if (!secondary.isNullOrBlank()) {
                Spacer(Modifier.height(B8Spacing.xs))
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val statusLabel = when (movie.watchStatus) {
                1 -> "已看"
                0 -> "想看"
                else -> null
            }
            if (statusLabel != null) {
                Spacer(Modifier.height(B8Spacing.xs))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
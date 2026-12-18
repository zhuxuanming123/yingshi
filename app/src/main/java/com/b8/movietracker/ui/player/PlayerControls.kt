package com.b8.movietracker.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToLong

/**
 * 播放器自定义控制条：半透明毛玻璃底 + 渐变进度条（缓冲层 / 播放层分层）。
 *
 * 隐藏说明：显示/隐藏由外层控制，这里只负责「长什么样」与点击回调。
 */
@Composable
fun PlayerControls(
    state: TrailerPlayerState,
    title: String,
    fullscreen: Boolean,
    compact: Boolean,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrim = Brush.verticalGradient(
        0f to Color.Transparent,
        0.45f to Color.Black.copy(alpha = 0.45f),
        1f to Color.Black.copy(alpha = 0.85f),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(scrim)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (compact) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlayPauseButton(state, small = true)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    val pct = progressOf(state)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(pct)
                                .height(3.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary,
                                        ),
                                    ),
                                ),
                        )
                    }
                }
                IconButton(onClick = onToggleFullscreen) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "全屏",
                        tint = Color.White,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭播放器", tint = Color.White)
                }
            }
        } else {
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    maxLines = 1,
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(8.dp))
                GradientProgressBar(state = state)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = timeLabel(state.positionMs),
                        color = Color.White,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "/ " + timeLabel(state.durationMs),
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { state.seekTo(state.positionMs - 10_000L) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "后退 10 秒", tint = Color.White)
                    }
                    PlayPauseButton(state, small = false)
                    IconButton(
                        onClick = { state.seekTo(state.positionMs + 10_000L) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "前进 10 秒", tint = Color.White)
                    }
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = if (fullscreen) "退出全屏" else "全屏",
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭播放器", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayPauseButton(state: TrailerPlayerState, small: Boolean) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = tween(120),
        label = "playScale",
    )
    val size = if (small) 34.dp else 44.dp
    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.05f)),
                ),
                CircleShape,
            )
            .clickable(interactionSource = interaction, indication = null) {
                state.toggle()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (state.isPlaying) "暂停" else "播放",
            tint = Color.White,
            modifier = Modifier.size(if (small) 20.dp else 26.dp),
        )
    }
}

/**
 * 渐变进度条：底层轨道 → 缓冲层（白 28%）→ 播放层（主题色渐变）→ 圆点拖柄。
 * 拖动与点击都映射成按比例 seek。
 */
@Composable
private fun GradientProgressBar(state: TrailerPlayerState) {
    val duration = state.durationMs.coerceAtLeast(1L)
    val progress = (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    val buffered = (state.bufferedMs.toFloat() / duration).coerceIn(0f, 1f)
    val startColor = MaterialTheme.colorScheme.primary
    val endColor = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(duration) {
                detectTapGestures { offset ->
                    state.seekTo((offset.x / size.width * duration).roundToLong())
                }
            }
            .pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { state.isScrubbing = true },
                    onDragEnd = { state.isScrubbing = false },
                    onDragCancel = { state.isScrubbing = false },
                ) { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    state.seekTo((fraction * duration).roundToLong())
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            val trackH = 4.dp.toPx()
            val cy = size.height / 2f
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.30f),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width * buffered, trackH),
                cornerRadius = radius,
            )
            if (progress > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(startColor, endColor)),
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width * progress, trackH),
                    cornerRadius = radius,
                )
            }
            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = Offset(size.width * progress, cy),
            )
            drawCircle(
                color = startColor.copy(alpha = 0.45f),
                radius = 8.dp.toPx(),
                center = Offset(size.width * progress, cy),
            )
        }
    }
}

private fun progressOf(state: TrailerPlayerState): Float {
    val duration = state.durationMs.coerceAtLeast(1L)
    return (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
}

private fun timeLabel(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
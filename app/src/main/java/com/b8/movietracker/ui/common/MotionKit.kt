package com.b8.movietracker.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.IconButton

/**
 * 动效时长令牌：全部落在 200–300ms，跟手、不拖沓。
 *
 * 之所以集中成常量：设计要求"所有动效 200-300ms"，散落在各处的 300/400 容易越写越长。
 */
object B8Motion {
    /** 点按反馈、图标微动 */
    const val Instant = 120
    /** 常规过渡（淡入、位移、星标点亮） */
    const val Fast = 220
    /** 页面/卡片入场 */
    const val Base = 260
    /** 大面板、弹窗 */
    const val Slow = 300

    /** 卡片逐个入场的错峰间隔 */
    const val Stagger = 40
}

// ============================================================
// 收藏心形：弹跳 + 粒子爆开
// ============================================================

/**
 * 心形收藏按钮。
 *
 * 动画分两层：
 *   1. 图标本身：keyframes 1 → 1.35 → 0.92 → 1（约 300ms），"心跳"式弹跳；
 *   2. 粒子：只在「未收藏 → 收藏」那一下触发，8 颗小圆点沿圆周扩散并淡出（220ms）。
 * 两者都是 `Animatable`，不触发重组（读 value 的是 Canvas/graphicsLayer 的绘制期）。
 */
@Composable
fun HeartFavoriteButton(
    liked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    val iconScale = remember { Animatable(1f) }
    val burst = remember { Animatable(0f) }
    var wasLiked by remember { mutableStateOf(liked) }

    // 状态翻转：收藏时弹跳 + 爆开；取消收藏只做轻微回弹
    LaunchedEffect(liked) {
        if (liked == wasLiked) return@LaunchedEffect
        wasLiked = liked
        if (liked) {
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 300
                    1f at 0
                    1.35f at 110
                    0.92f at 200
                    1f at 300
                },
            )
            burst.snapTo(0f)
            burst.animateTo(1f, tween(durationMillis = 220, easing = LinearOutSlowInEasing))
        } else {
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 200
                    1f at 0
                    0.85f at 90
                    1f at 200
                },
            )
        }
    }

    Box(modifier = modifier.size(48.dp), contentAlignment = Alignment.Center) {
        // 粒子层：画在图标下方，爆开后自行消失
        if (burst.value > 0f && burst.value < 1f) {
            Canvas(Modifier.size(48.dp)) {
                val progress = burst.value
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension * 0.22f + size.minDimension * 0.26f * progress
                val alpha = 1f - progress
                repeat(8) { index ->
                    val angle = Math.toRadians((index * 45).toDouble())
                    val dot = Offset(
                        x = center.x + (cos(angle) * radius).toFloat(),
                        y = center.y + (sin(angle) * radius).toFloat(),
                    )
                    drawCircle(
                        color = tint.copy(alpha = alpha),
                        radius = size.minDimension * 0.035f * (1f - progress * 0.5f),
                        center = dot,
                    )
                }
            }
        }
        Icon(
            imageVector = if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (liked) "取消收藏" else "收藏",
            tint = if (liked) tint else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                }
                .clickable(onClick = onToggle)
                .padding(4.dp),
        )
    }
}

// ============================================================
// 星级评分：逐颗点亮
// ============================================================

/**
 * 5 颗星评分（每颗 2 分，对应 0–10 分）。
 *
 * 点第 N 颗时：1..N 颗依次点亮，每颗比前一颗晚 [B8Motion.Stagger] 毫秒，
 * 用 spring 做"弹出 + 填充"，形成逐颗节奏；取消/降分也一样逐颗熄灭。
 */
@Composable
fun AnimatedStarRating(
    score: Int,
    maxScore: Int = 10,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starCount = 5
    val filledStars = (score / 2f).toInt() + if (score % 2 != 0) 1 else 0
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(starCount) { index ->
            val target = if (index < filledStars) 1f else 0f
            // 每颗星延迟一点点，形成"从左边一颗颗亮过去"的感觉
            val fill by animateFloatAsState(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = B8Motion.Fast,
                    delayMillis = index * B8Motion.Stagger,
                    easing = FastOutSlowInEasing,
                ),
                label = "starFill$index",
            )
            val pop by animateFloatAsState(
                targetValue = if (index < filledStars) 1.12f else 1f,
                animationSpec = keyframes {
                    durationMillis = 300
                    1f at 0
                    1.12f at 120
                    1f at 300
                },
                label = "starPop$index",
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable { onRate((index + 1) * (maxScore / starCount)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (fill > 0.5f) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "${index + 1} 星",
                    tint = if (fill > 0.5f) {
                        com.b8.movietracker.ui.theme.b8Colors().rating
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    modifier = Modifier
                        .size(30.dp)
                        .scale(pop)
                        .graphicsLayer { alpha = 0.55f + 0.45f * fill },
                )
            }
        }
        Text(
            text = if (score > 0) "$score 分" else "未评分",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

// ============================================================
// 底部导航：选中项图标放大 + 文字上移
// ============================================================

/** 导航图标：选中时放大并轻微上移，未选中回落到原尺寸。 */
@Composable
fun AnimatedNavIcon(selected: Boolean, content: @Composable () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 620f),
        label = "navIconScale",
    )
    val offset by animateDpAsState(
        targetValue = if (selected) (-1).dp else 0.dp,
        animationSpec = tween(B8Motion.Fast),
        label = "navIconOffset",
    )
    Box(modifier = Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationY = offset.toPx()
    }) {
        content()
    }
}

/** 导航文字：选中时加粗并上移 1dp，切换时有过渡而不是硬跳。 */
@Composable
fun AnimatedNavLabel(selected: Boolean, label: String) {
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.72f,
        animationSpec = tween(B8Motion.Fast),
        label = "navLabelAlpha",
    )
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) {
            androidx.compose.ui.text.font.FontWeight.SemiBold
        } else {
            androidx.compose.ui.text.font.FontWeight.Normal
        },
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
    )
}

// ============================================================
// 入场：错峰淡入 + 上滑
// ============================================================

/**
 * 区块入场修饰符：从下方 16dp 处淡入滑入，按 index 错开 [B8Motion.Stagger]。
 *
 * 只改绘制层（alpha / translationY），不参与测量——所以不会像 AnimatedVisibility
 * 那样在动画期间把布局高度压成 0，导致相邻区块重叠。
 * 只在首次组合时播放一次，返回页面不会重播。
 */
@Composable
fun Modifier.sectionEntrance(index: Int, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(10) * B8Motion.Stagger).toLong())
        progress.animateTo(1f, tween(B8Motion.Base, easing = FastOutSlowInEasing))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 16.dp.toPx()
    }
}

// ============================================================
// 自定义 Toast：圆角卡片 + 阴影 + 淡入淡出
// ============================================================

/**
 * 轻提示条：替代系统 Toast。
 *
 * 位置跟随 Scaffold 底部内容（调用方用 Box 叠在底部），
 * 出现：淡入 + 上移 8dp；消失：淡出；默认 2.2s 自动收起。
 */
@Composable
fun B8Toast(message: String?, onExpired: () -> Unit) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(B8Motion.Fast)) + slideInVertically(tween(B8Motion.Fast)) { it / 2 },
        exit = fadeOut(tween(B8Motion.Fast)) + slideOutVertically(tween(B8Motion.Fast)) { it / 2 },
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
            tonalElevation = 2.dp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
    if (message != null) {
        LaunchedEffect(message) {
            kotlinx.coroutines.delay(2200)
            onExpired()
        }
    }
}
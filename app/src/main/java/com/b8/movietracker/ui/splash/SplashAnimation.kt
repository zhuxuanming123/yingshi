package com.b8.movietracker.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.b8.movietracker.ui.theme.BrandCoralLight
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * 启动动画（品牌开场）。
 *
 * 设计目标：
 *   1. 不拖慢启动：动画作为「覆盖层」画在真实界面上方，首页数据/图片在动画期间照常加载，
 *      动画结束只是把覆盖层淡出，用户感知的是"打开即有内容"，而不是"白屏等动画"。
 *   2. 时长克制：约 1.1s，任意位置点击可立即跳过，录制/截图时也能拿到稳定画面。
 *   3. 与品牌一致：珊瑚红 + 暖灰底色，Logo 用 Canvas 绘制（不额外引入图片资源）。
 *
 * 动画分解（统一由 progress 0→1 驱动）：
 *   - 0.00~0.50：中心光泽脉冲 + 「B8」由 0.6 放大到 1，带透明度淡入；
 *   - 0.15~0.75：外圈弧线边旋转边绘制（扫过 300°），收尾时补满成完整圆环；
 *   - 0.30~0.60：「影视追踪」上移淡入；
 *   - 0.55~0.85：底部口号淡入；
 *   - 1.00：回调 [onFinished]，由外层用 250ms 淡出覆盖层。
 */
@Composable
fun SplashAnimation(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var finished by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = ANIMATION_DURATION_MS, easing = FastOutSlowInEasing),
        )
        if (finished == 0f) {
            finished = 1f
            onFinished()
        }
    }

    val p = progress.value
    val colors = MaterialTheme.colorScheme
    val coral = colors.primary

    // 各元素的分段进度（把线性 progress 映射成带缓动的 0~1）
    val logoIn = easeOutCubic(segment(p, 0.00f, 0.50f))
    val ringIn = easeOutCubic(segment(p, 0.15f, 0.75f))
    val wordIn = easeOutCubic(segment(p, 0.30f, 0.62f))
    val sloganIn = easeOutCubic(segment(p, 0.55f, 0.88f))
    // 光泽呼吸：一个完整正弦周期，避免动画停住时画面"死掉"
    val glow = 0.35f + 0.25f * sin(p * PI.toFloat())

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.background,
                        colors.surfaceContainerLow,
                        colors.background,
                    ),
                ),
            )
            // 点击任意位置立即跳过：动画只是装饰，不应该拦住用户
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (finished == 0f) {
                    finished = 1f
                    onFinished()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // 背景光晕：中心一团珊瑚色柔光，随呼吸轻微起伏
        Box(
            modifier = Modifier
                .size(420.dp)
                .graphicsLayer { alpha = glow * 0.55f }
                .background(
                    Brush.radialGradient(
                        colors = listOf(coral.copy(alpha = 0.35f), Color.Transparent),
                    ),
                ),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // ---------- Logo 组合：环形进度 + 中心 B8 ----------
            Box(
                modifier = Modifier.size(176.dp),
                contentAlignment = Alignment.Center,
            ) {
                // 外圈：先画出 300° 的弧，收尾补满成圆
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 6.dp.toPx()
                    val inset = stroke / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    val topLeft = Offset(inset, inset)
                    // 底环（低透明度），让未扫过的区域也有形状感
                    drawArc(
                        color = coral.copy(alpha = 0.16f * ringIn),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke),
                    )
                    // 旋转弧：从 -90° 起，边转边扫
                    val sweep = 300f * ringIn
                    val start = -90f + 180f * progress.value
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                BrandCoralLight.copy(alpha = 0.9f),
                                coral,
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                        ),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }

                // 中心品牌标：珊瑚红圆角方块 + 白色播放三角（与系统启动画面/应用图标同源）
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .graphicsLayer {
                            scaleX = 0.62f + 0.38f * logoIn
                            scaleY = 0.62f + 0.38f * logoIn
                            alpha = logoIn
                        }
                        .background(coral, MaterialTheme.shapes.extraLarge),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(64.dp)) {
                        val path = Path().apply {
                            moveTo(size.width * 0.12f, size.height * 0.04f)
                            lineTo(size.width * 0.98f, size.height * 0.5f)
                            lineTo(size.width * 0.12f, size.height * 0.96f)
                            close()
                        }
                        drawPath(path, Color.White)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // ---------- 应用名 ----------
            Text(
                text = "影视追踪",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp,
                color = colors.onSurface,
                modifier = Modifier.graphicsLayer {
                    alpha = wordIn
                    translationY = (1f - wordIn) * 14.dp.toPx()
                },
            )

            Spacer(Modifier.height(10.dp))

            // ---------- 底部口号 ----------
            Text(
                text = "TMDB 片库 · 发现你的下一部好片",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = sloganIn },
            )
        }
    }
}

/** 截取 [progress] 在 [from]~[to] 区间内的局部进度，并夹到 0~1 */
private fun segment(progress: Float, from: Float, to: Float): Float =
    ((progress - from) / (to - from)).coerceIn(0f, 1f)

/** 三次缓出：前段快、后段稳，适合"出现"类动画 */
private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

/** 动画总时长（毫秒）。覆盖层淡出另算，整体控制在 1.3s 以内 */
private const val ANIMATION_DURATION_MS = 1_100
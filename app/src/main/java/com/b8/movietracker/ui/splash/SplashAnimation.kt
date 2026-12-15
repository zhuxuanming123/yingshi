package com.b8.movietracker.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.b8.movietracker.ui.theme.BrandCoral
import com.b8.movietracker.ui.theme.BrandCoralLight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * 品牌启动动画（影院开场版）。
 *
 * 视觉概念：把「打开 App」做成一次小型放映 ——
 *   1. 深色影院幕布：极深紫黑渐变 + 两道斜向投影光束缓慢漂移 + 星尘上浮；
 *   2. Logo 就位：品牌标带弹性放大入画，外圈虚线环与渐变弧反向旋转，背后珊瑚光晕呼吸；
 *   3. 冲击波：标识锁定瞬间炸开一圈白色光波，同时一道高光扫过品牌标；
 *   4. 片名登场：「影视追踪」逐字从下浮起，一道流光从左到右扫过文字；
 *   5. 收尾：整体轻微推近（1→1.06）+ 口号淡入，随后覆盖层淡出，露出已加载好的首页。
 *
 * 工程约束（与上一版一致）：
 *   - 覆盖层绘制在真实界面之上，动画期间首页照常加载数据，结束即"有内容"；
 *   - 全程可点击跳过；由外层 rememberSaveable 控制，只在冷启动播一次；
 *   - 无新增依赖，全部用 Canvas + Compose 动画完成。
 */
@Composable
fun SplashAnimation(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = DURATION_MS, easing = LinearEasing),
        )
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    val p = progress.value

    // 无限旋转：虚线外环与渐变弧各自以不同速度反向转，画面"活着"但存在感克制
    val infinite = rememberInfiniteTransition(label = "splash-spin")
    val slowSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing)),
        label = "slow-spin",
    )
    val fastSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(tween(7_000, easing = LinearEasing)),
        label = "fast-spin",
    )

    // 结尾整体推近：制造"镜头推入正文"的衔接感
    val pushIn = 1f + 0.06f * segment(p, 0.86f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0B0714),
                        Color(0xFF1A1226),
                        Color(0xFF09060F),
                    ),
                ),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!finished) {
                    finished = true
                    onFinished()
                }
            },
    ) {
        // ---------- 背景：投影光束 + 星尘 ----------
        BeamLayer(progress = p)
        StarDust(progress = p)

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = pushIn
                    scaleY = pushIn
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LogoStage(
                progress = p,
                slowSpin = slowSpin,
                fastSpin = fastSpin,
            )

            Spacer(Modifier.height(30.dp))

            Wordmark(progress = p)

            Spacer(Modifier.height(14.dp))

            Tagline(progress = p)
        }

        // ---------- 冲击闪光：只在品牌标锁定的一瞬出现 ----------
        val flash = max(0f, 0.5f - abs(p - 0.46f) * 9f) * 0.22f
        if (flash > 0.001f) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Color.White.copy(alpha = flash))
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Logo 组合：双环 + 光晕 + 品牌标 + 高光扫过 + 冲击波                 */
/* ------------------------------------------------------------------ */

@Composable
private fun LogoStage(
    progress: Float,
    slowSpin: Float,
    fastSpin: Float,
) {
    val enter = springOut(segment(progress, 0.05f, 0.42f))
    val ringIn = easeOutCubic(segment(progress, 0.18f, 0.55f))
    val glow = 0.30f + 0.25f * sin(progress * PI.toFloat()).coerceAtLeast(0f)
    val burst = segment(progress, 0.42f, 0.66f)
    val shine = segment(progress, 0.44f, 0.62f)

    Box(
        modifier = Modifier.size(268.dp),
        contentAlignment = Alignment.Center,
    ) {
        // 外圈虚线环（慢速顺时针）
        Canvas(Modifier.fillMaxSize()) {
            rotate(slowSpin) {
                drawCircle(
                    color = BrandCoralLight.copy(alpha = 0.16f * ringIn),
                    radius = size.minDimension / 2f - 3.dp.toPx(),
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 9.dp.toPx()),
                        ),
                    ),
                )
            }
        }

        // 渐变弧（快速逆时针，只画 130°）
        Canvas(Modifier.fillMaxSize()) {
            rotate(fastSpin) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            BrandCoralLight,
                            BrandCoral,
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                    ),
                    startAngle = -90f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(10.dp.toPx(), 10.dp.toPx()),
                    size = Size(size.width - 20.dp.toPx(), size.height - 20.dp.toPx()),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        // 背后呼吸光晕
        Box(
            modifier = Modifier
                .size(236.dp)
                .graphicsLayer { alpha = glow * enter }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            BrandCoral.copy(alpha = 0.42f),
                            BrandCoral.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        // 冲击波：从品牌标边缘炸开的光圈
        if (burst > 0f && burst < 1f) {
            Canvas(Modifier.fillMaxSize()) {
                val r = (92.dp.toPx() + burst * 150.dp.toPx())
                drawCircle(
                    color = Color.White.copy(alpha = (1f - burst) * 0.30f),
                    radius = r,
                    style = Stroke(width = (3f - burst * 2f).dp.toPx()),
                )
                drawCircle(
                    color = BrandCoralLight.copy(alpha = (1f - burst) * 0.25f),
                    radius = r * 0.82f,
                    style = Stroke(width = (2f - burst).dp.toPx()),
                )
            }
        }

        // 品牌标本体
        val markSize = 128.dp
        Box(
            modifier = Modifier
                .size(markSize)
                .graphicsLayer {
                    scaleX = 0.55f + 0.45f * enter
                    scaleY = 0.55f + 0.45f * enter
                    alpha = easeOutCubic(segment(progress, 0.05f, 0.28f))
                    rotationZ = (1f - enter) * -12f
                }
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(BrandCoralLight, BrandCoral),
                        start = Offset(0f, 0f),
                        end = Offset(markSize.value, markSize.value),
                    ),
                    shape = RoundedCornerShape(30.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(62.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.06f, size.height * 0.02f)
                    lineTo(size.width * 0.98f, size.height * 0.5f)
                    lineTo(size.width * 0.06f, size.height * 0.98f)
                    close()
                }
                drawPath(path, Color.White)
            }

            // 高光扫过：一条斜向白光带从左侧扫到右侧
            if (shine > 0f && shine < 1f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(30.dp))
                        .graphicsLayer { translationX = (shine * 3f - 1f) * markSize.value }
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.55f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* 应用名：逐字浮起 + 流光扫过                                          */
/* ------------------------------------------------------------------ */

@Composable
private fun Wordmark(progress: Float) {
    val chars = "影视追踪"
    val sheen = segment(progress, 0.62f, 0.86f)

    Box {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            chars.forEachIndexed { index, ch ->
                val start = 0.50f + index * 0.045f
                val t = easeOutCubic(segment(progress, start, start + 0.22f))
                Text(
                    text = ch.toString(),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF6EFEA),
                    modifier = Modifier.graphicsLayer {
                        alpha = t
                        translationY = (1f - t) * 26.dp.toPx()
                    },
                )
            }
        }

        // 流光：用文字作遮罩之外的整体高光，扫过时文字更"亮"
        if (sheen > 0f && sheen < 1f) {
            Row(
                modifier = Modifier
                    .graphicsLayer { translationX = (sheen * 2f - 0.5f) * 220.dp.toPx() }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.30f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .height(40.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                chars.forEach { ch ->
                    Text(
                        text = ch.toString(),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Transparent,
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* 口号                                                               */
/* ------------------------------------------------------------------ */

@Composable
private fun Tagline(progress: Float) {
    val t = easeOutCubic(segment(progress, 0.74f, 0.92f))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(width = 26.dp, height = 1.dp)
                .background(BrandCoralLight.copy(alpha = 0.5f * t)),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "TMDB 片库 · 发现你的下一部好片",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFB9AEA8),
            letterSpacing = 1.5.sp,
            modifier = Modifier.graphicsLayer { alpha = t },
        )
    }
}

/* ------------------------------------------------------------------ */
/* 背景：投影光束 + 星尘                                               */
/* ------------------------------------------------------------------ */

@Composable
private fun BeamLayer(progress: Float) {
    val drift = sin(progress * PI.toFloat() * 1.4f)
    Canvas(Modifier.fillMaxSize()) {
        val beamHeight = size.height * 0.34f
        // 左上的宽光束
        rotate(degrees = -16f + drift * 2f, pivot = Offset(size.width * 0.3f, 0f)) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        BrandCoralLight.copy(alpha = 0f),
                        BrandCoralLight.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = beamHeight * 2f,
                ),
                topLeft = Offset(-size.width * 0.2f, 0f),
                size = Size(size.width * 0.7f, beamHeight * 2f),
            )
        }
        // 右下的反向冷光束，制造层次
        rotate(degrees = 14f - drift * 2f, pivot = Offset(size.width * 0.75f, size.height)) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF5B8DEF).copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    startY = size.height - beamHeight * 2f,
                    endY = size.height,
                ),
                topLeft = Offset(size.width * 0.45f, size.height - beamHeight * 2f),
                size = Size(size.width * 0.75f, beamHeight * 2f),
            )
        }
    }
}

@Composable
private fun StarDust(progress: Float) {
    val particles = remember { buildDust() }
    Canvas(Modifier.fillMaxSize()) {
        particles.forEach { dust ->
            val y = ((dust.startY - progress * dust.speed) % 1f + 1f) % 1f
            val twinkle = 0.35f + 0.65f * abs(sin(progress * 7f + dust.phase))
            drawCircle(
                color = Color.White.copy(alpha = 0.16f * twinkle * dust.alpha),
                radius = dust.radius * size.minDimension,
                center = Offset(dust.x * size.width, y * size.height),
            )
        }
    }
}

/** 星尘数据：用固定种子生成，保证每次启动一致（不引入 Random 抖动） */
private fun buildDust(): List<Dust> {
    var seed = 0x5DEECE66DL
    fun next(): Float {
        seed = (seed * 0x5DEECE66DL + 0xBL) and 0xFFFFFFFFFFFFL
        return ((seed ushr 17) and 0xFFF).toFloat() / 0xFFF
    }
    return List(34) {
        Dust(
            x = next(),
            startY = next(),
            speed = 0.10f + next() * 0.25f,
            radius = 0.6f + next() * 2.2f,
            alpha = 0.4f + next() * 0.6f,
            phase = next() * 6.28f,
        )
    }
}

private data class Dust(
    val x: Float,
    val startY: Float,
    val speed: Float,
    val radius: Float,
    val alpha: Float,
    val phase: Float,
)

/* ------------------------------------------------------------------ */
/* 缓动工具                                                            */
/* ------------------------------------------------------------------ */

/** 截取 [progress] 在 [from]~[to] 区间内的局部进度，并夹到 0~1 */
private fun segment(progress: Float, from: Float, to: Float): Float =
    ((progress - from) / (to - from)).coerceIn(0f, 1f)

private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

/** 带轻微回弹的入场：先冲过 1，再回落，末尾收敛到 1 */
private fun springOut(t: Float): Float {
    val c = 1.70158f
    return 1f + (c + 1f) * (t - 1f).pow(3) + c * (t - 1f).pow(2)
}

/** 动画总时长（毫秒），覆盖层淡出另算 */
private const val DURATION_MS = 1_450

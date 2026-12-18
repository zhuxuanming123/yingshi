package com.b8.movietracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.b8.movietracker.ui.theme.b8Colors
import com.b8.movietracker.util.RatingFormatter
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 卡片在列表视口里的位置状态。
 *
 * 位移/透明度/缩放全部在 [graphicsLayer] 的绘制阶段读取（lambda 里读 state），
 * 滑动时只触发重绘、不触发重组，这是保持 60 帧的关键。
 */
@Stable
class CardMotion {
    /** 0 = 完全在视口内，1 = 完全滑出视口（上/下都算）。 */
    var overflow by mutableFloatStateOf(0f)
        internal set

    /** -1 = 视口顶部，0 = 视口中央，1 = 视口底部。 */
    var centerFraction by mutableFloatStateOf(0f)
        internal set
}

@Composable
fun rememberCardMotion(): CardMotion = remember { CardMotion() }

/** 让卡片把自身在视口中的位置写进 [motion]，供入场动画与视差读取。 */
fun Modifier.cardMotion(motion: CardMotion): Modifier = onGloballyPositioned { coordinates ->
    val viewport = coordinates.parentLayoutCoordinates?.size?.height?.toFloat() ?: 0f
    if (viewport <= 0f) return@onGloballyPositioned
    val top = coordinates.positionInParent().y
    val height = coordinates.size.height.toFloat().coerceAtLeast(1f)
    val outBottom = ((top + height) - viewport) / height
    val outTop = -top / height
    motion.overflow = maxOf(outBottom, outTop).coerceIn(0f, 1f)
    motion.centerFraction = ((top + height / 2f) - viewport / 2f) / (viewport / 2f)
}

/** 进/出屏的透明度 + 缩放过渡（只看 [CardMotion.overflow]，纯绘制期）。 */
fun Modifier.cardEntrance(motion: CardMotion, maxFade: Float = 0.55f, maxShrink: Float = 0.06f): Modifier =
    graphicsLayer {
        val overflow = motion.overflow
        alpha = 1f - overflow * maxFade
        val shrink = 1f - overflow * maxShrink
        scaleX = shrink
        scaleY = shrink
    }

/**
 * 海报视差：卡片在视口中越靠上，海报越向下偏移；越靠下越向上偏移。
 *
 * 配合海报层 `scale` 略大于容器，偏移时不会露出边缘。
 */
fun Modifier.cardParallax(motion: CardMotion, strength: Float = 0.12f): Modifier =
    graphicsLayer {
        translationY = -motion.centerFraction * size.height * strength
    }

/**
 * 边界弹性拉伸：拖到列表两端时把剩余的拖动位移变成一点「橡皮筋」形变，松手 spring 弹回。
 */
@Stable
class EdgeStretchState internal constructor(private val scope: CoroutineScope) {
    val pull = Animatable(0f)

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.Drag || available.y == 0f) return Offset.Zero
            val next = (pull.value + available.y * 0.18f).coerceIn(-48f, 48f)
            if (next != pull.value) {
                scope.launch { pull.snapTo(next) }
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            pull.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberEdgeStretch(): EdgeStretchState {
    val scope = rememberCoroutineScope()
    return remember(scope) { EdgeStretchState(scope) }
}

fun Modifier.edgeStretch(state: EdgeStretchState): Modifier = this
    .nestedScroll(state.connection)
    .graphicsLayer {
        val pull = state.pull.value
        translationY = -pull
        scaleY = 1f + abs(pull) / 800f
        scaleX = 1f - abs(pull) / 2400f
    }

/**
 * 评分标签：渐变圆角底 + 文字阴影描边，保证在亮/暗海报上都可读。
 */
@Composable
fun RatingBadge(
    voteAverage: Double,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (!RatingFormatter.hasRating(voteAverage)) return
    val base = b8Colors().rating
    val shape = RoundedCornerShape(if (compact) 6.dp else 8.dp)
    Box(
        modifier = modifier
            .graphicsLayer { shadowElevation = 2.dp.toPx() }
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(base.copy(alpha = 0.96f), base.copy(alpha = 0.70f)),
                ),
                shape = shape,
            )
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 2.dp else 3.dp),
    ) {
        Text(
            text = RatingFormatter.label(voteAverage),
            color = Color.White,
            fontSize = if (compact) 10.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            style = TextStyle(
                shadow = Shadow(color = Color.Black.copy(alpha = 0.55f), blurRadius = 3f),
            ),
        )
    }
}
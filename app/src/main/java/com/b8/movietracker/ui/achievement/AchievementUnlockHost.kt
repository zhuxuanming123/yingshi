package com.b8.movietracker.ui.achievement

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.b8.movietracker.data.achievement.AchievementTracker
import com.b8.movietracker.domain.achievement.Achievement
import com.b8.movietracker.ui.theme.B8Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject

/**
 * 只暴露解锁事件的轻量 ViewModel（给全局提示条用）。
 */
@HiltViewModel
class AchievementFeedViewModel @Inject constructor(tracker: AchievementTracker) : ViewModel() {
    val unlocks: SharedFlow<Achievement> = tracker.unlocks
}

/**
 * 全局成就解锁提示：从顶部弹入一枚「点亮」卡片，逐个排队展示，每个停留 2.4 秒。
 *
 * 与成就墙的静态状态互补——用户即使停留在首页/详情页，也能立刻知道解锁了什么。
 * 系统通知由 AchievementTracker 在落库成功后单独发出。
 */
@Composable
fun AchievementUnlockHost(
    unlocks: SharedFlow<Achievement>,
    modifier: Modifier = Modifier,
) {
    var current by remember { mutableStateOf<Achievement?>(null) }
    // 一次操作可能同时解锁多个成就：用通道排队，避免后一个把前一个直接顶掉
    val queue = remember { Channel<Achievement>(Channel.BUFFERED) }

    LaunchedEffect(unlocks) {
        unlocks.collect { queue.trySend(it) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val next = queue.receive()
            current = next
            delay(2_400)
            current = null
            delay(220)
        }
    }

    val visible = current != null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { -it } + fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
            exit = slideOutVertically(tween(220)) { -it } + fadeOut(tween(180)),
        ) {
            current?.let { achievement ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 10.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .padding(horizontal = B8Spacing.md, vertical = B8Spacing.xs)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                                    ),
                                ),
                            )
                            .padding(horizontal = B8Spacing.sm, vertical = B8Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = achievement.emoji, fontSize = 24.sp)
                        }
                        Spacer(Modifier.width(B8Spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "解锁成就",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = achievement.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = achievement.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(text = "✨", fontSize = 18.sp)
                    }
                }
            }
        }
    }
}
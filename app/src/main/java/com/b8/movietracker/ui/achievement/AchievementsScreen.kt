package com.b8.movietracker.ui.achievement

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.b8.movietracker.domain.achievement.AchievementCategory
import com.b8.movietracker.domain.achievement.AchievementProgress
import com.b8.movietracker.ui.theme.B8Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 成就墙：按维度分组展示 10 枚徽章。
 *
 * 已解锁 → 点亮（彩色渐变 + 发光边框），点击查看解锁时间；
 * 未解锁 → 灰化 + 进度条 + 条件说明，让用户知道「还差多少」。
 */
@Composable
fun AchievementsScreen(
    onBack: () -> Unit,
    viewModel: AchievementsViewModel = hiltViewModel(),
) {
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<AchievementUi?>(null) }

    val unlockedCount = achievements.count { it.isUnlocked }
    val total = achievements.size.coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = B8Spacing.xs, end = B8Spacing.md, top = B8Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "成就墙",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "已点亮 $unlockedCount / ${achievements.size} 枚徽章",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(text = "🏆", fontSize = 26.sp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = B8Spacing.md,
                end = B8Spacing.md,
                top = B8Spacing.sm,
                bottom = B8Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(B8Spacing.sm),
        ) {
            item {
                OverallProgressCard(
                    unlocked = unlockedCount,
                    total = total,
                )
            }
            viewModel.grouped(achievements).forEach { (category, items) ->
                item(key = "header_${category.name}") {
                    SectionHeader(category = category, count = items.size)
                }
                item(key = "row_${category.name}") {
                    // 两列徽章：10 枚以内用普通 Row 分块即可，不必嵌套 LazyVerticalGrid
                    Column(verticalArrangement = Arrangement.spacedBy(B8Spacing.sm)) {
                        items.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(B8Spacing.sm)) {
                                pair.forEach { item ->
                                    BadgeCard(
                                        item = item,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selected = item },
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { item ->
        AchievementDetailDialog(item = item, onDismiss = { selected = null })
    }
}

/** 总进度卡片：整体点亮进度 */
@Composable
private fun OverallProgressCard(unlocked: Int, total: Int) {
    val progress by animateFloatAsState(
        targetValue = unlocked.toFloat() / total,
        label = "overallProgress",
    )
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(B8Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "观影成就", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "$unlocked / $total",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(B8Spacing.sm))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                // 去掉右侧的「停止指示点」：整体进度用圆头长条更干净
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(B8Spacing.xs))
            Text(
                text = if (unlocked == 0) {
                    "看电影、打分、收藏，点亮你的第一枚徽章"
                } else {
                    "继续观影，解锁更多徽章"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionHeader(category: AchievementCategory, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = B8Spacing.sm, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(B8Spacing.xs))
        Text(
            text = category.label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(B8Spacing.xs))
        Text(
            text = "$count 枚",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 单枚徽章卡片 */
@Composable
private fun BadgeCard(
    item: AchievementUi,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val unlocked = item.isUnlocked
    val shape = RoundedCornerShape(18.dp)

    val background = if (unlocked) {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            ),
        )
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(background)
            .then(
                if (unlocked) {
                    Modifier.border(
                        width = 1.2.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(B8Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = item.achievement.emoji,
                fontSize = 34.sp,
                modifier = if (unlocked) Modifier else Modifier.alpha(0.35f),
            )
            if (!unlocked) {
                Text(text = "🔒", fontSize = 14.sp, modifier = Modifier.padding(top = 26.dp))
            }
        }
        Spacer(Modifier.height(B8Spacing.xs))
        Text(
            text = item.achievement.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (unlocked) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        if (unlocked) {
            Text(
                text = "已点亮",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            Text(
                text = "${item.progress.current}/${item.progress.target}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { item.progress.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                drawStopIndicator = {},
            )
        }
    }
}

/** 点击徽章后的详情弹窗 */
@Composable
private fun AchievementDetailDialog(item: AchievementUi, onDismiss: () -> Unit) {
    val achievement = item.achievement
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        },
        icon = {
            Text(text = achievement.emoji, fontSize = 42.sp)
        },
        title = {
            Text(
                text = achievement.title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = achievement.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(B8Spacing.sm))
                if (item.isUnlocked) {
                    Text(
                        text = "解锁于 ${formatUnlockTime(item.unlocked?.unlockedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    ProgressRow(item.progress)
                }
            }
        },
    )
}

@Composable
private fun ProgressRow(progress: AchievementProgress) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "当前进度 ${progress.current} / ${progress.target}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress.fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            drawStopIndicator = {},
        )
    }
}

private fun formatUnlockTime(timestamp: Long?): String {
    if (timestamp == null) return "—"
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))
}
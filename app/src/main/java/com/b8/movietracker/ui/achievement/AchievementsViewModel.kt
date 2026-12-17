package com.b8.movietracker.ui.achievement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.b8.movietracker.data.achievement.AchievementTracker
import com.b8.movietracker.domain.achievement.Achievement
import com.b8.movietracker.domain.achievement.AchievementCatalog
import com.b8.movietracker.domain.achievement.AchievementCategory
import com.b8.movietracker.domain.achievement.AchievementEngine
import com.b8.movietracker.domain.achievement.AchievementProgress
import com.b8.movietracker.domain.achievement.UnlockedAchievement
import com.b8.movietracker.domain.repository.AchievementRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 成就墙的单条展示数据。
 *
 * @param achievement 成就感定义
 * @param unlocked 已解锁记录；null 表示未解锁
 * @param progress 当前进度（未解锁时展示 x/y）
 */
data class AchievementUi(
    val achievement: Achievement,
    val unlocked: UnlockedAchievement?,
    val progress: AchievementProgress,
) {
    val isUnlocked: Boolean get() = unlocked != null
}

/**
 * 成就墙 ViewModel：把「已解锁记录」与「实时用户画像」组合成徽章状态。
 *
 * 已解锁列表来自 Room（响应式），画像来自 AchievementTracker，
 * 因此用户在别处写库后回到成就墙，进度与点亮状态会自动刷新。
 */
@HiltViewModel
class AchievementsViewModel @Inject constructor(
    tracker: AchievementTracker,
    achievementRepository: AchievementRepository,
) : ViewModel() {

    private val engine = AchievementEngine()

    val achievements: StateFlow<List<AchievementUi>> =
        combine(tracker.stats, achievementRepository.observeUnlocked()) { snapshot, unlocked ->
            val unlockedMap = unlocked.associateBy { it.achievement.id }
            AchievementCatalog.ALL.map { achievement ->
                AchievementUi(
                    achievement = achievement,
                    unlocked = unlockedMap[achievement.id],
                    progress = engine.progress(achievement, snapshot),
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** 按维度分组（保持目录顺序） */
    fun grouped(items: List<AchievementUi>): List<Pair<AchievementCategory, List<AchievementUi>>> =
        AchievementCategory.entries.map { category ->
            category to items.filter { it.achievement.category == category }
        }.filter { it.second.isNotEmpty() }
}
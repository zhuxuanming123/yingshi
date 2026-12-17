package com.b8.movietracker.data.repository

import com.b8.movietracker.data.local.dao.AchievementDao
import com.b8.movietracker.data.local.entity.UnlockedAchievementEntity
import com.b8.movietracker.domain.achievement.AchievementCatalog
import com.b8.movietracker.domain.achievement.UnlockedAchievement
import com.b8.movietracker.domain.repository.AchievementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * 成就解锁记录的 Room 实现。
 *
 * 解耦点：只认识「成就 id + 时间戳」，不解释规则；
 * 规则判定在 [com.b8.movietracker.domain.achievement.AchievementEngine]。
 */
class RoomAchievementRepository @Inject constructor(
    private val achievementDao: AchievementDao,
) : AchievementRepository {

    override fun observeUnlocked(): Flow<List<UnlockedAchievement>> =
        achievementDao.observeUnlocked().map { entities ->
            entities.mapNotNull { entity ->
                val achievement = AchievementCatalog.byId(entity.achievementId) ?: return@mapNotNull null
                UnlockedAchievement(achievement, entity.unlockedAt)
            }
        }

    override suspend fun unlockedIds(): Set<String> =
        achievementDao.getAll().mapTo(mutableSetOf()) { it.achievementId }

    override suspend fun unlock(achievementId: String, unlockedAt: Long): Boolean =
        achievementDao.insert(
            UnlockedAchievementEntity(achievementId = achievementId, unlockedAt = unlockedAt),
        ) != -1L
}
package com.b8.movietracker.domain.repository

import com.b8.movietracker.domain.achievement.UnlockedAchievement
import kotlinx.coroutines.flow.Flow

/**
 * 成就解锁记录的本地持久化接口（Room）。
 */
interface AchievementRepository {

    /** 观察已解锁成就（时间倒序），成就墙实时刷新 */
    fun observeUnlocked(): Flow<List<UnlockedAchievement>>

    /** 已解锁 id 集合（判定「重复解锁拦截」用） */
    suspend fun unlockedIds(): Set<String>

    /**
     * 解锁一条成就。
     *
     * @return true 表示本次写入成功（首次解锁）；false 表示此前已解锁（重复触发被拦截）
     */
    suspend fun unlock(achievementId: String, unlockedAt: Long): Boolean
}
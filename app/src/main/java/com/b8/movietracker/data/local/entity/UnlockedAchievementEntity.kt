package com.b8.movietracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 成就解锁记录表（任务7：成就数据持久化）。
 *
 * 以成就 id 为主键：同一枚徽章只会有一条记录，
 * 配合 DAO 的 IGNORE 插入即可天然实现「重复解锁拦截」。
 */
@Entity(tableName = "unlocked_achievements")
data class UnlockedAchievementEntity(
    /** 成就 id（见 AchievementCatalog） */
    @PrimaryKey val achievementId: String,

    /** 解锁时间戳（毫秒） */
    val unlockedAt: Long,
)
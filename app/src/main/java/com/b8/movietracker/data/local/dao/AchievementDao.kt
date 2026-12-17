package com.b8.movietracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.b8.movietracker.data.local.entity.UnlockedAchievementEntity
import kotlinx.coroutines.flow.Flow

/**
 * 已解锁成就 DAO。
 *
 * 插入使用 IGNORE：主键（成就 id）冲突时返回 -1 而不是覆盖，
 * 因此「重复解锁拦截」由数据库本身保证，不需要先查后写（避免并发竞态）。
 */
@Dao
interface AchievementDao {

    /** 观察全部已解锁记录，按解锁时间倒序 */
    @Query("SELECT * FROM unlocked_achievements ORDER BY unlockedAt DESC")
    fun observeUnlocked(): Flow<List<UnlockedAchievementEntity>>

    /** 全部已解锁记录（判定前读取一次性快照） */
    @Query("SELECT * FROM unlocked_achievements")
    suspend fun getAll(): List<UnlockedAchievementEntity>

    /**
     * 插入解锁记录。
     *
     * @return 新行 id；若该成就已存在（冲突被忽略）返回 -1
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: UnlockedAchievementEntity): Long
}
package com.b8.movietracker.domain.achievement

/**
 * 已解锁成就（成就墙 / 解锁提示使用的展示模型）。
 *
 * @param achievement 成就定义
 * @param unlockedAt 解锁时间戳（毫秒）
 */
data class UnlockedAchievement(
    val achievement: Achievement,
    val unlockedAt: Long,
)
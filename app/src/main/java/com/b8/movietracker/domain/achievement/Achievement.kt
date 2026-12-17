package com.b8.movietracker.domain.achievement

/**
 * 成就维度（用于成就墙分组与视觉区分）。
 */
enum class AchievementCategory(val label: String) {
    /** 基础类：首次观影、收藏、评分 */
    BASIC("基础"),

    /** 数量类：单月观影量 */
    COUNT("数量"),

    /** 偏好类：类型偏好、高分品鉴 */
    PREFERENCE("偏好"),

    /** 连续类：连续打卡 */
    STREAK("连续"),
}

/**
 * 一条成就的静态定义。
 *
 * 只描述「是什么」和「用什么规则判定」，不含任何 Android / 数据层类型，
 * 因此可以脱离 UI 与数据库单独做单元测试。
 *
 * @param id 稳定标识（持久化键，一旦发布不要修改）
 * @param title 徽章名
 * @param description 解锁条件（成就墙展示）
 * @param emoji 徽章图标（用 emoji 避免额外图片资源与包体积）
 * @param category 维度
 * @param rule 判定规则
 */
data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String,
    val category: AchievementCategory,
    val rule: AchievementRule,
)

/**
 * 成就进度（用于「未解锁」徽章上的进度条与文字）。
 *
 * @param current 当前值
 * @param target 目标值
 */
data class AchievementProgress(
    val current: Int,
    val target: Int,
) {
    /** 0f~1f 的完成度 */
    val fraction: Float
        get() = if (target <= 0) 1f else (current.toFloat() / target).coerceIn(0f, 1f)

    /** 是否已达成 */
    val isReached: Boolean
        get() = current >= target
}
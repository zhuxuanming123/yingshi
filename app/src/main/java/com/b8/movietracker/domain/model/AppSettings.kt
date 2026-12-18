package com.b8.movietracker.domain.model

import java.util.Locale

/**
 * 应用主题（阶段：多主题）。
 *
 * 四套完整色板，每套都包含 主色 / 辅助色 / 背景色 / 文字色：
 *   - LIGHT：默认浅色（珍珠红 + 暖白）
 *   - PURE_BLACK：纯黑深色（OLED 省电，背景 #000000）
 *   - CINEMA_BLUE：影院蓝（银幕冷调深底）
 *   - CARAMEL_RED：焦糖红（暖棕琥珀）
 *
 * 深浅不再跟随系统：主题本身就是用户明确选择的视觉方案，避免"系统深色 + 用户选浅色"打架。
 */
enum class AppTheme(
    val label: String,
    val description: String,
    val isDark: Boolean,
) {
    LIGHT("默认浅色", "珍珠红 · 暖白底", false),
    PURE_BLACK("纯黑深色", "纯黑底 · OLED 省电", true),
    CINEMA_BLUE("影院蓝", "银幕蓝 · 冷调深底", true),
    CARAMEL_RED("焦糖红", "暖棕底 · 琥珀红", true);

    companion object {
        /** 反序列化：兼容旧版本存过的 SYSTEM/LIGHT/DARK，非法值回落到默认浅色 */
        fun fromName(name: String?): AppTheme = when (name) {
            "SYSTEM", "LIGHT" -> LIGHT
            "DARK" -> PURE_BLACK
            else -> entries.firstOrNull { it.name == name } ?: LIGHT
        }
    }
}

/**
 * 全局配置项（全部持久化在 Jetpack DataStore 中）。
 *
 * 设计要点：
 *   - 这是纯 Kotlin 数据类，不含任何 Android 依赖，方便单测；
 *   - 字段全部给默认值，DataStore 首次读写（键不存在）时即为"出厂设置"；
 *   - [defaultFilter] 把"默认筛选偏好"转成首页可直接使用的 [FilterCriteria]。
 */
data class AppSettings(
    /** 应用主题 */
    val theme: AppTheme = AppTheme.LIGHT,
    /** 首页/我的页顶部渐变背景（关闭更省电，低端机可关） */
    val gradientBackground: Boolean = true,
    /** 上映提醒总开关 */
    val reminderEnabled: Boolean = false,
    /** 每日提醒时间（时） */
    val reminderHour: Int = DEFAULT_REMINDER_HOUR,
    /** 每日提醒时间（分） */
    val reminderMinute: Int = DEFAULT_REMINDER_MINUTE,
    /** 默认筛选：排序方式 */
    val defaultSortBy: SortOption = SortOption.POPULARITY_DESC,
    /** 默认筛选：最低评分（null = 不限） */
    val defaultMinVote: Double? = null,
    /** 默认筛选：影片类型 id 集合（空 = 不限） */
    val defaultGenreIds: List<Int> = emptyList(),
) {

    /** 默认筛选偏好 → 首页筛选条件（不含年份范围，年份属于临时筛选） */
    val defaultFilter: FilterCriteria
        get() = FilterCriteria(
            genreIds = defaultGenreIds,
            minVote = defaultMinVote,
            yearRange = null,
            sortBy = defaultSortBy,
        )

    /** 形如 "20:00" 的提醒时间文案 */
    val reminderTimeLabel: String
        get() = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)

    companion object {
        const val DEFAULT_REMINDER_HOUR = 20
        const val DEFAULT_REMINDER_MINUTE = 0

        /** 出厂默认配置（DataStore 无数据时使用） */
        val DEFAULT = AppSettings()
    }
}
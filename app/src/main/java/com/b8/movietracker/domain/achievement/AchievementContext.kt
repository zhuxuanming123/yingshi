package com.b8.movietracker.domain.achievement

/**
 * 成就判定所需的「用户画像快照」。
 *
 * 由数据层从 Room 中聚合出来，引擎自身不访问数据库、不读时间，
 * 保证规则可复现、可单测（同样的快照一定得到同样的判定结果）。
 */
data class AchievementContext(
    /** 「已看」的影片数 */
    val totalWatched: Int = 0,

    /** 片单总数（想看 + 已看） */
    val totalFavorites: Int = 0,

    /** 已评分的影片数（userRating 非空） */
    val totalRated: Int = 0,

    /** 当月（自然月）标记为「已看」的影片数 */
    val currentMonthWatched: Int = 0,

    /** 各类型（TMDB genreId）的已看数量 */
    val genreWatchCounts: Map<Long, Int> = emptyMap(),

    /** 用户评分均值（无评分时为 0） */
    val averageUserRating: Double = 0.0,

    /** 历史最长「连续打卡」天数（相邻两天都有观影记录） */
    val longestWatchStreak: Int = 0,
)
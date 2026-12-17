package com.b8.movietracker.domain.achievement

/**
 * 成就徽章目录（规则配置集中在这里，改阈值只动这个文件）。
 *
 * 共 10 枚，覆盖四个维度：
 *  - 基础：首次观影 / 收藏家 / 影评人
 *  - 数量：月度观影 3 / 5 / 10
 *  - 偏好：科幻发烧友 / 喜剧爱好者 / 高分品鉴师
 *  - 连续：连续 7 天打卡
 */
object AchievementCatalog {

    /** TMDB 类型 id（与联网接口返回一致） */
    private const val GENRE_SCI_FI = 878L
    private const val GENRE_COMEDY = 35L

    val ALL: List<Achievement> = listOf(
        Achievement(
            id = "first_watch",
            title = "初次观影",
            description = "写下第一条观影记录",
            emoji = "🎬",
            category = AchievementCategory.BASIC,
            rule = AchievementRule.WatchedAtLeast(1),
        ),
        Achievement(
            id = "collector_10",
            title = "收藏家",
            description = "片单累计收藏 10 部",
            emoji = "📚",
            category = AchievementCategory.BASIC,
            rule = AchievementRule.FavoritesAtLeast(10),
        ),
        Achievement(
            id = "reviewer_5",
            title = "影评人",
            description = "为 5 部影片打出评分",
            emoji = "⭐",
            category = AchievementCategory.BASIC,
            rule = AchievementRule.RatedAtLeast(5),
        ),
        Achievement(
            id = "month_watch_3",
            title = "月度观影·三连",
            description = "单月看完 3 部影片",
            emoji = "🍿",
            category = AchievementCategory.COUNT,
            rule = AchievementRule.MonthlyWatched(3),
        ),
        Achievement(
            id = "month_watch_5",
            title = "月度观影·五连",
            description = "单月看完 5 部影片",
            emoji = "🎫",
            category = AchievementCategory.COUNT,
            rule = AchievementRule.MonthlyWatched(5),
        ),
        Achievement(
            id = "month_watch_10",
            title = "月度观影·十全",
            description = "单月看完 10 部影片",
            emoji = "🏆",
            category = AchievementCategory.COUNT,
            rule = AchievementRule.MonthlyWatched(10),
        ),
        Achievement(
            id = "sci_fi_fan",
            title = "科幻发烧友",
            description = "看完 3 部科幻片",
            emoji = "🚀",
            category = AchievementCategory.PREFERENCE,
            rule = AchievementRule.GenreWatched(GENRE_SCI_FI, 3),
        ),
        Achievement(
            id = "comedy_lover",
            title = "喜剧爱好者",
            description = "看完 3 部喜剧片",
            emoji = "😄",
            category = AchievementCategory.PREFERENCE,
            rule = AchievementRule.GenreWatched(GENRE_COMEDY, 3),
        ),
        Achievement(
            id = "high_score_critic",
            title = "高分品鉴师",
            description = "评分均值 ≥ 8.0（至少评 3 部）",
            emoji = "💎",
            category = AchievementCategory.PREFERENCE,
            rule = AchievementRule.AverageRatingAtLeast(rating = 8.0, minRated = 3),
        ),
        Achievement(
            id = "streak_7",
            title = "连续七天打卡",
            description = "连续 7 天都有观影记录",
            emoji = "🔥",
            category = AchievementCategory.STREAK,
            rule = AchievementRule.WatchStreak(7),
        ),
    )

    /** 按 id 查定义 */
    fun byId(id: String): Achievement? = ALL.firstOrNull { it.id == id }
}
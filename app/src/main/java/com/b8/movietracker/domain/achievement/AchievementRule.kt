package com.b8.movietracker.domain.achievement

import kotlin.math.roundToInt

/**
 * 成就规则：可配置的判定条件。
 *
 * 每条规则同时提供「是否达成」与「进度」，成就墙的未解锁徽章据此显示 x/y 进度；
 * 规则只依赖 [AchievementContext]，不依赖时间、数据库或 Android API。
 */
sealed interface AchievementRule {

    /** 是否达成 */
    fun isSatisfied(context: AchievementContext): Boolean

    /** 当前进度（current 已达到的目标值即视为达成） */
    fun progress(context: AchievementContext): AchievementProgress

    /** 基础类：累计看过 N 部 */
    data class WatchedAtLeast(val count: Int) : AchievementRule {
        override fun isSatisfied(context: AchievementContext) = context.totalWatched >= count
        override fun progress(context: AchievementContext) =
            AchievementProgress(context.totalWatched, count)
    }

    /** 基础类：片单累计收藏 N 部（含想看） */
    data class FavoritesAtLeast(val count: Int) : AchievementRule {
        override fun isSatisfied(context: AchievementContext) = context.totalFavorites >= count
        override fun progress(context: AchievementContext) =
            AchievementProgress(context.totalFavorites, count)
    }

    /** 基础类：累计评分 N 部 */
    data class RatedAtLeast(val count: Int) : AchievementRule {
        override fun isSatisfied(context: AchievementContext) = context.totalRated >= count
        override fun progress(context: AchievementContext) =
            AchievementProgress(context.totalRated, count)
    }

    /** 数量类：本月观影达到 N 部 */
    data class MonthlyWatched(val count: Int) : AchievementRule {
        override fun isSatisfied(context: AchievementContext) =
            context.currentMonthWatched >= count

        override fun progress(context: AchievementContext) =
            AchievementProgress(context.currentMonthWatched, count)
    }

    /**
     * 偏好类：某个类型的已看数量达到 N 部。
     *
     * @param genreId TMDB 类型 id（科幻 878 / 喜剧 35 ...）
     */
    data class GenreWatched(val genreId: Long, val count: Int) : AchievementRule {
        override fun isSatisfied(context: AchievementContext) =
            (context.genreWatchCounts[genreId] ?: 0) >= count

        override fun progress(context: AchievementContext) =
            AchievementProgress(context.genreWatchCounts[genreId] ?: 0, count)
    }

    /**
     * 偏好类：评分均值不低于 [rating]，且至少评过 [minRated] 部。
     *
     * 加 [minRated] 门槛是为了避免「只评了一部 10 分」就拿到品鉴师徽章。
     * 进度用「已评部数」表示，达成后视作满进度。
     */
    data class AverageRatingAtLeast(
        val rating: Double,
        val minRated: Int,
    ) : AchievementRule {
        override fun isSatisfied(context: AchievementContext) =
            context.totalRated >= minRated && context.averageUserRating >= rating

        override fun progress(context: AchievementContext): AchievementProgress {
            val ratedPart = AchievementProgress(context.totalRated, minRated)
            if (!ratedPart.isReached) return ratedPart
            // 评够了：进度按「距离目标分差」折算，方便 UI 显示还差多少
            val current = context.averageUserRating.roundToInt().coerceIn(0, 10)
            return AchievementProgress(current, rating.roundToInt())
        }
    }

    /** 连续类：历史最长连续打卡达到 N 天 */
    data class WatchStreak(val days: Int) : AchievementRule {
        override fun isSatisfied(context: AchievementContext) =
            context.longestWatchStreak >= days

        override fun progress(context: AchievementContext) =
            AchievementProgress(context.longestWatchStreak, days)
    }
}
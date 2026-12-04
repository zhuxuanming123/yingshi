package com.b8.movietracker.util

import java.util.Locale

/**
 * 评分展示的统一出口。
 *
 * TMDB 对「尚未上映 / 无人评分」的影片返回 vote_average = 0.0，
 * 直接显示「★ 0.0」会被误读成「这部片烂到 0 分」，故统一改为「暂无评分」。
 */
object RatingFormatter {

    /** 是否有真实评分（0.0 视为没有评分）。 */
    fun hasRating(vote: Double): Boolean = vote > 0.0

    /** 纯数字分数，如 "7.7"；无评分时返回「暂无评分」。 */
    fun score(vote: Double): String =
        if (hasRating(vote)) String.format(Locale.US, "%.1f", vote) else "暂无评分"

    /** 带星标的分数，如 "★ 7.7"；无评分时返回「暂无评分」。 */
    fun label(vote: Double): String =
        if (hasRating(vote)) "★ ${score(vote)}" else "暂无评分"
}
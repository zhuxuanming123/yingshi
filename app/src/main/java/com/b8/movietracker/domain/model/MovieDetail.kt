package com.b8.movietracker.domain.model

import androidx.compose.runtime.Immutable

/**
 * 详情页展示模型：在 [Movie] 基础上补齐「让简介更饱满」的信息。
 *
 * 详情接口一次 append_to_response 就把演职员、相似影片带回来，
 * 因此这里做成一个不可变聚合对象，UI 层直接消费，不必再拼状态。
 */
@Immutable
data class MovieDetail(
    /** 基础字段（海报、简介、评分、收藏状态都在这里） */
    val movie: Movie,

    /** 片长（分钟），TMDB 偶尔返回 0，此时视为未知 */
    val runtimeMinutes: Int?,

    /** 宣传语（tagline） */
    val tagline: String?,

    /** 类型名称列表，如「科幻 / 冒险」 */
    val genres: List<String>,

    /** 导演（crew 中 job=Director 的第一位） */
    val director: String?,

    /** 主要演员（按 TMDB 排序，已截断到前若干位） */
    val cast: List<CastMember>,

    /** 相似影片（用于详情页底部「相似推荐」横滑） */
    val similar: List<Movie>,
)

/**
 * 演员卡片数据。
 *
 * @Immutable：头像 URL 与文字在构造后不变，避免详情页滚动时多余重组。
 */
@Immutable
data class CastMember(
    val id: Long,
    val name: String,
    /** 饰演角色，可能为空（如配音、旁白） */
    val character: String?,
    /** 头像地址，为空时 UI 显示姓名首字占位 */
    val profileUrl: String?,
)

/** 片长格式化为「2 小时 15 分钟」/「45 分钟」 */
fun MovieDetail.runtimeLabel(): String? = runtimeMinutes
    ?.takeIf { it > 0 }
    ?.let { minutes ->
        val hours = minutes / 60
        val rest = minutes % 60
        when {
            hours <= 0 -> "${rest} 分钟"
            rest == 0 -> "${hours} 小时"
            else -> "${hours} 小时 ${rest} 分钟"
        }
    }
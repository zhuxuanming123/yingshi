package com.b8.movietracker.domain.repository

import com.b8.movietracker.domain.model.FilterCriteria
import com.b8.movietracker.domain.model.Genre
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.domain.model.MovieDetail
import kotlinx.coroutines.flow.Flow

/**
 * 影片网络数据源接口（只负责从 TMDB 获取数据）。
 *
 * 收藏相关职责已拆到 FavoriteRepository，这里不再包含，
 * 体现「单一职责」：网络数据源与本地数据源分离。
 *
 * 返回 Flow 的意义：响应式，数据源变化自动推送；异常由调用方 catch 处理。
 */
interface MovieRepository {

    /** 获取热门影片列表（page 从 1 开始，用于首页分页加载） */
    fun getPopularMovies(page: Int = 1): Flow<List<Movie>>

    /** 获取影片详情（含演职员、相似推荐等详情页扩展信息） */
    fun getMovieDetail(movieId: Long): Flow<MovieDetail>

    /** 按关键词搜索影片 */
    fun searchMovies(query: String): Flow<List<Movie>>

    /** 获取影片官方预告片（返回 YouTube 的 video key，无预告片返回 null） */
    fun getMovieTrailer(movieId: Long): Flow<String?>

    /** 获取影片类型字典（任务1：筛选） */
    fun getMovieGenres(): Flow<List<Genre>>

    /** 按筛选条件发现影片（任务1：组合筛选；page 从 1 开始，用于分页） */
    fun discoverMovies(criteria: FilterCriteria, page: Int = 1): Flow<List<Movie>>
}

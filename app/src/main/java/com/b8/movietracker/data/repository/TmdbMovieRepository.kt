package com.b8.movietracker.data.repository

import com.b8.movietracker.data.remote.ApiException
import com.b8.movietracker.data.remote.MovieMapper
import com.b8.movietracker.data.remote.TmdbApiService
import com.b8.movietracker.data.remote.safeApiCall
import com.b8.movietracker.domain.filter.FilterEngine
import com.b8.movietracker.domain.model.FilterCriteria
import com.b8.movietracker.domain.model.Genre
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.domain.model.MovieDetail
import com.b8.movietracker.domain.repository.MovieRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/**
 * TMDB 网络数据仓库（任务1/4：对接真实 API，替换假数据）。
 *
 * 设计要点：
 *   - 用 safeApiCall 统一捕获异常，网络失败会抛出带友好提示的 ApiException，
 *     由 ViewModel 的 catch 转为 Error 状态展示（任务5）。
 *   - .flowOn(Dispatchers.IO)：整个 flow 在 IO 线程执行，绝不阻塞主线程。
 *   - 通过 MovieMapper 把 DTO 映射成领域模型 Movie（任务3）。
 */
class TmdbMovieRepository @Inject constructor(
    private val apiService: TmdbApiService,
) : MovieRepository {

    /** 热门电影（支持分页：首页每次滑到底部加载下一页） */
    override fun getPopularMovies(page: Int): Flow<List<Movie>> = flow {
        val response = safeApiCall { apiService.getPopularMovies(page = page) }
        emit(response.results.mapNotNull(MovieMapper::toMovie))
    }.flowOn(Dispatchers.IO)

    /** 电影详情（含演职员、相似推荐，一次请求拿全详情页数据） */
    override fun getMovieDetail(movieId: Long): Flow<MovieDetail> = flow {
        val detail = safeApiCall { apiService.getMovieDetail(movieId) }
        // 详情主字段非法（id/标题缺失）时转成友好错误，而不是把空壳详情塞给页面
        val mapped = MovieMapper.toMovieDetail(detail)
            ?: throw ApiException("影片数据异常，请稍后重试")
        emit(mapped)
    }.flowOn(Dispatchers.IO)

    /** 搜索电影 */
    override fun searchMovies(query: String): Flow<List<Movie>> = flow {
        val response = safeApiCall { apiService.searchMovies(query = query) }
        emit(response.results.mapNotNull(MovieMapper::toMovie))
    }.flowOn(Dispatchers.IO)

    /**
     * 获取影片官方预告片（任务1）。
     * 筛选 type=Trailer 且 site=YouTube 的预告片，返回其 YouTube key（无则 null）。
     */
    override fun getMovieTrailer(movieId: Long): Flow<String?> = flow {
        val response = safeApiCall { apiService.getMovieVideos(movieId) }
        val trailer = response.results.firstOrNull {
            it.type == "Trailer" && it.site == "YouTube"
        }
        emit(trailer?.key)
    }.flowOn(Dispatchers.IO)

    /** 获取类型字典（任务1：筛选） */
    override fun getMovieGenres(): Flow<List<Genre>> = flow {
        val response = safeApiCall { apiService.getMovieGenres() }
        emit(response.genres.map { Genre(it.id, it.name) })
    }.flowOn(Dispatchers.IO)

    /** 按筛选条件发现影片（任务1：组合筛选，条件由 FilterEngine 组装；支持分页） */
    override fun discoverMovies(criteria: FilterCriteria, page: Int): Flow<List<Movie>> = flow {
        val query = FilterEngine.buildQuery(criteria)
        val response = safeApiCall {
            apiService.discoverMovies(
                withGenres = query["with_genres"],
                minVote = query["vote_average.gte"]?.toDoubleOrNull(),
                fromDate = query["primary_release_date.gte"],
                toDate = query["primary_release_date.lte"],
                sortBy = query["sort_by"] ?: "popularity.desc",
                page = page,
            )
        }
        emit(response.results.mapNotNull(MovieMapper::toMovie))
    }.flowOn(Dispatchers.IO)
}

package com.b8.movietracker.data.remote

import com.b8.movietracker.data.remote.dto.MovieDetailDto
import com.b8.movietracker.data.remote.dto.MovieDto
import com.b8.movietracker.domain.model.CastMember
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.domain.model.MovieDetail
import com.b8.movietracker.util.ImageUrlBuilder

/**
 * DTO → 领域模型 映射器。
 *
 * 数据异常兜底（边界场景任务 3）：
 *   - TMDB 偶尔会返回 id 缺失/标题为空的脏数据（尤其是合集、占位条目），
 *     这类数据映射出来会变成"空白卡片"，点进去还会 404；
 *   - 所以 [toMovie] 返回可空：id 非正或标题为空一律丢弃，
 *     由调用方 `mapNotNull` 过滤，而不是让脏数据进入列表或触发异常。
 */
object MovieMapper {

    /** 演员最多展示 12 位，再多横滑列表也翻不完，反而拖慢首帧 */
    private const val MAX_CAST = 12

    /** 相似推荐最多 10 部 */
    private const val MAX_SIMILAR = 10

    /** 列表项 DTO → Movie（热门/搜索/发现共用的列表结构）；脏数据返回 null */
    fun toMovie(dto: MovieDto): Movie? {
        // Gson 可能把缺失字段置为 null（Kotlin 非空类型在运行时挡不住），orEmpty 兜底
        val title = dto.title.orEmpty().trim()
        if (dto.id <= 0L || title.isBlank()) return null
        return Movie(
            id = dto.id,
            title = title,
            posterUrl = ImageUrlBuilder.buildPosterUrl(dto.posterPath),
            overview = dto.overview,
            releaseDate = dto.releaseDate,
            voteAverage = dto.voteAverage,
            isFavorite = false,
            genreIds = dto.genreIds, // 列表接口返回 genre_ids
        )
    }

    /** 详情 DTO → Movie（详情接口的 genres 是完整类型对象，取 id）；脏数据返回 null */
    fun toMovie(dto: MovieDetailDto): Movie? {
        val title = dto.title.orEmpty().trim()
        if (dto.id <= 0L || title.isBlank()) return null
        return Movie(
            id = dto.id,
            title = title,
            posterUrl = ImageUrlBuilder.buildPosterUrl(dto.posterPath),
            overview = dto.overview,
            releaseDate = dto.releaseDate,
            voteAverage = dto.voteAverage,
            isFavorite = false,
            genreIds = dto.genres.map { it.id },
        )
    }

    /**
     * 详情 DTO → 详情页聚合模型；基础字段非法时返回 null（由仓库转成友好错误提示）。
     *
     * credits / similar 是 append_to_response 附加的，字段可能缺失：
     * 缺失时各自退化为空列表，详情页照常展示基础信息，不因附属数据缺失而报错。
     */
    fun toMovieDetail(dto: MovieDetailDto): MovieDetail? {
        val movie = toMovie(dto) ?: return null
        return MovieDetail(
            movie = movie,
            runtimeMinutes = dto.runtime.takeIf { it > 0 },
            tagline = dto.tagline?.trim()?.takeIf { it.isNotEmpty() },
            genres = dto.genres.map { it.name },
            director = dto.credits?.crew
                ?.firstOrNull { it.job == "Director" }
                ?.name,
            cast = dto.credits?.cast
                ?.take(MAX_CAST)
                ?.filter { it.name.isNotBlank() }
                ?.map { cast ->
                    CastMember(
                        id = cast.id,
                        name = cast.name,
                        character = cast.character?.takeIf { it.isNotBlank() },
                        profileUrl = ImageUrlBuilder.buildProfileUrl(cast.profilePath),
                    )
                }
                ?: emptyList(),
            similar = dto.similar?.results
                ?.take(MAX_SIMILAR)
                ?.mapNotNull(::toMovie)
                ?: emptyList(),
        )
    }
}
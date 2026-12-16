package com.b8.movietracker.data.repository

import com.b8.movietracker.data.local.dao.LineMemoDao
import com.b8.movietracker.data.local.entity.LineMemoEntity
import com.b8.movietracker.domain.model.LineMemo
import com.b8.movietracker.domain.repository.LinesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * 台词本仓库的 Room 实现。
 *
 * 纯本地数据：不做网络请求，写入/删除都在 Room 自己的后台线程池执行（suspend DAO），
 * 不会占用主线程。
 */
class RoomLinesRepository @Inject constructor(
    private val dao: LineMemoDao,
) : LinesRepository {

    override fun observeLines(): Flow<List<LineMemo>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(line: LineMemo): Long = dao.insert(line.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)
}

private fun LineMemoEntity.toDomain() = LineMemo(
    id = id,
    movieId = movieId,
    movieTitle = movieTitle,
    posterUrl = posterUrl,
    content = content,
    imagePath = imagePath,
    createdAt = createdAt,
)

private fun LineMemo.toEntity() = LineMemoEntity(
    id = id,
    movieId = movieId,
    movieTitle = movieTitle,
    posterUrl = posterUrl,
    content = content,
    imagePath = imagePath,
    createdAt = createdAt,
)
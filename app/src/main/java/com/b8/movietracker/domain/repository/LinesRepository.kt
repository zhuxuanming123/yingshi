package com.b8.movietracker.domain.repository

import com.b8.movietracker.domain.model.LineMemo
import kotlinx.coroutines.flow.Flow

/**
 * 台词本仓库接口（领域层只依赖接口，实现可替换）。
 */
interface LinesRepository {

    /** 全部台词，按创建时间倒序 */
    fun observeLines(): Flow<List<LineMemo>>

    /** 新增一条台词，返回新 id */
    suspend fun add(line: LineMemo): Long

    /** 按 id 删除 */
    suspend fun delete(id: Long)
}
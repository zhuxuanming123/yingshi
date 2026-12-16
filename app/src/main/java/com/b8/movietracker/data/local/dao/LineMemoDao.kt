package com.b8.movietracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.b8.movietracker.data.local.entity.LineMemoEntity
import kotlinx.coroutines.flow.Flow

/**
 * 台词本 DAO。
 *
 * 关键词/影片筛选放在 ViewModel 里做内存过滤：台词本规模是「个人手账」级别（几十~几百条），
 * 一次全量 Flow + 内存过滤比每次输入关键词都发一条 SQL 更简单，也不会因为 LIKE 查询抖动。
 */
@Dao
interface LineMemoDao {

    /** 新增一条台词，返回自增 id */
    @Insert
    suspend fun insert(line: LineMemoEntity): Long

    /** 全部台词，按创建时间倒序（Flow：增删后列表自动刷新） */
    @Query("SELECT * FROM line_memos ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<LineMemoEntity>>

    /** 按 id 删除 */
    @Query("DELETE FROM line_memos WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 清空（调试/重置用） */
    @Query("DELETE FROM line_memos")
    suspend fun deleteAll()
}
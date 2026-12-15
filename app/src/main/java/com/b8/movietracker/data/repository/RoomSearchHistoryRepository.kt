package com.b8.movietracker.data.repository

import com.b8.movietracker.core.error.LocalDataException
import com.b8.movietracker.core.ui.AppEvents
import com.b8.movietracker.data.local.dao.SearchHistoryDao
import com.b8.movietracker.data.local.entity.SearchHistoryEntity
import com.b8.movietracker.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * 搜索历史的 Room 实现（任务3）。
 *
 * 边界兜底：历史读写失败不能影响主流程（搜索本身是网络功能），
 * 因此读失败转错误态、写失败只弹吐司。
 */
class RoomSearchHistoryRepository @Inject constructor(
    private val searchHistoryDao: SearchHistoryDao,
) : SearchHistoryRepository {

    override fun getSearchHistory(): Flow<List<String>> =
        searchHistoryDao.getRecentHistory().map { list ->
            list.map { it.keyword }
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            throw LocalDataException("搜索历史读取失败", throwable)
        }

    override suspend fun addSearchHistory(keyword: String) {
        try {
            searchHistoryDao.insert(
                SearchHistoryEntity(keyword = keyword, timestamp = System.currentTimeMillis())
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppEvents.toast("搜索历史保存失败，本次搜索不受影响")
        }
    }

    override suspend fun clearSearchHistory() {
        try {
            searchHistoryDao.clearAll()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppEvents.toast("搜索历史清空失败，请稍后重试")
        }
    }
}
package com.b8.movietracker.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.domain.repository.MovieRepository
import com.b8.movietracker.domain.repository.SearchHistoryRepository
import com.b8.movietracker.ui.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 搜索 ViewModel：关键词搜索 + 搜索历史（任务3）。
 */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: MovieRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** 搜索结果状态 */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<List<Movie>>> = _query
        .debounce(300)
        .distinctUntilChanged()
        .flatMapLatest { keyword -> searchFlow(keyword) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    /** 最近搜索历史（关键词列表，响应式） */
    val searchHistory: StateFlow<List<String>> = searchHistoryRepository.getSearchHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** 供输入框 onValueChange 调用 */
    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    init {
        // 搜索历史单独用更长的 debounce 记录：结果要「边输入边出」，历史则要「停稳了才算一次搜索」。
        // 之前历史跟着 300ms 的结果流走，逐字删除/输入时会攒下 "D"、"Du" 这类半截关键词。
        viewModelScope.launch {
            _query
                .debounce(HISTORY_RECORD_DELAY_MS)
                .map { it.trim() }
                .distinctUntilChanged()
                .filter { it.isNotEmpty() }
                .collect { keyword -> searchHistoryRepository.addSearchHistory(keyword) }
        }
    }

    /** 清空搜索历史 */
    fun clearHistory() {
        viewModelScope.launch {
            searchHistoryRepository.clearSearchHistory()
        }
    }

    /** 一次搜索：请求结果（历史记录由 init 中独立的 debounce 流负责） */
    private fun searchFlow(keyword: String): Flow<UiState<List<Movie>>> = flow {
        val trimmed = keyword.trim()
        // 空关键词直接进入空态：不发请求、不记录历史。
        // 之前这里会拿着空串去调 TMDB，接口把空关键词当「匹配全部」，导致刚进搜索页就
        // 显示一整屏热门影片，看起来像搜索结果，实际是脏数据。
        if (trimmed.isEmpty()) {
            emit(UiState.Empty)
            return@flow
        }
        emit(UiState.Loading)
        val result = repository.searchMovies(trimmed).first()
        emit(if (result.isEmpty()) UiState.Empty else UiState.Success(result))
    }.catch { error ->
        emit(UiState.Error(error.message ?: "搜索失败"))
    }

    private companion object {
        /** 输入停止多久才把关键词记进搜索历史（比结果 debounce 长，避免记录半截词）。 */
        const val HISTORY_RECORD_DELAY_MS = 900L
    }
}

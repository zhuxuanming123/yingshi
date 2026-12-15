package com.b8.movietracker.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.b8.movietracker.core.error.userMessage
import com.b8.movietracker.core.network.NetworkMonitor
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
import kotlinx.coroutines.flow.combine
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
 *
 * 边界场景（任务 5）：输入长度与特殊字符在这里统一净化，
 * 无论从键盘、粘贴板还是历史记录点选进入，都不会把超长/控制字符送到请求与数据库。
 */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: MovieRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    private val networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** 重试触发器：网络恢复/点重试时 +1，绕过 debounce 立即重查当前关键词 */
    private val _retryTrigger = MutableStateFlow(0)

    /** 搜索结果状态 */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<List<Movie>>> = combine(
        _query.debounce(300).distinctUntilChanged(),
        _retryTrigger,
    ) { keyword, _ -> keyword }
        .flatMapLatest { keyword -> searchFlow(keyword) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading,
        )

    /** 最近搜索历史（关键词列表，响应式） */
    val searchHistory: StateFlow<List<String>> = searchHistoryRepository.getSearchHistory()
        .catch { emit(emptyList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /**
     * 供输入框 onValueChange 调用。
     *
     * - 截断到 [MAX_QUERY_LENGTH]：超长串会拖慢请求与搜索历史索引；
     * - 过滤 ISO 控制字符：粘贴多行文本时换行/制表符会导致 URL 参数异常，
     *   历史上出现过把整个剪贴板粘进来导致搜索报错的情况。
     */
    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
            .take(MAX_QUERY_LENGTH)
            .filterNot { it.isISOControl() }
    }

    /** 错误态下点「重试」或网络恢复时调用 */
    fun retry() {
        _retryTrigger.value += 1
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

        // 网络恢复：当前是错误态才自动重查（边界场景任务 1）
        viewModelScope.launch {
            var wasOnline = networkMonitor.isOnline.value
            networkMonitor.onlineChanges.collect { online ->
                if (online && !wasOnline && uiState.value is UiState.Error) {
                    // 网络刚恢复时给底层一点时间，避免立即重试又失败
                    kotlinx.coroutines.delay(NETWORK_RECOVERY_DELAY_MS)
                    retry()
                }
                wasOnline = online
            }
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
        emit(UiState.Error(error.userMessage(networkMonitor.isOnline.value)))
    }

    companion object {
        /** 网络恢复后等待这么久再自动重查（给底层网络栈一点时间） */
        const val NETWORK_RECOVERY_DELAY_MS = 1_200L

        /** 搜索关键词最大长度；超长输入直接截断，避免拖垮请求与历史表 */
        const val MAX_QUERY_LENGTH = 60

        /** 输入停止多久才把关键词记进搜索历史（比结果 debounce 长，避免记录半截词）。 */
        private const val HISTORY_RECORD_DELAY_MS = 900L
    }
}
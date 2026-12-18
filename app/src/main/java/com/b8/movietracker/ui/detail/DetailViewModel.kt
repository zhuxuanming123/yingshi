package com.b8.movietracker.ui.detail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import com.b8.movietracker.core.error.userMessage
import com.b8.movietracker.core.network.NetworkMonitor
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.domain.model.MovieDetail
import com.b8.movietracker.domain.repository.FavoriteRepository
import com.b8.movietracker.domain.repository.MovieRepository
import com.b8.movietracker.ui.common.UiState
import com.b8.movietracker.ui.theme.PosterPalette
import com.b8.movietracker.ui.theme.extractPosterPalette
import com.b8.movietracker.util.GallerySaver
import com.b8.movietracker.util.ShareCardGenerator
import com.b8.movietracker.util.ShareCardStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/**
 * 详情 ViewModel：详情 + 收藏状态（想看/已看）+ 预告片 + 观影记录 + 分享卡片。
 */
@HiltViewModel
class DetailViewModel @Inject constructor(
    private val movieRepository: MovieRepository,
    private val favoriteRepository: FavoriteRepository,
    private val networkMonitor: NetworkMonitor,
    @ApplicationContext private val context: Context,
    private val imageLoader: ImageLoader,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val movieId: Long = savedStateHandle.get<Long>("movieId") ?: -1L

    /** 详情数据状态 */
    private val _uiState = MutableStateFlow<UiState<MovieDetail>>(UiState.Loading)
    val uiState: StateFlow<UiState<MovieDetail>> = _uiState.asStateFlow()

    /** 是否在「想看」列表 */
    private val _isWantToWatch = MutableStateFlow(false)
    val isWantToWatch: StateFlow<Boolean> = _isWantToWatch.asStateFlow()

    /** 是否在「已看」列表 */
    private val _isWatched = MutableStateFlow(false)
    val isWatched: StateFlow<Boolean> = _isWatched.asStateFlow()

    /** 预告片 YouTube key */
    private val _trailerKey = MutableStateFlow<String?>(null)
    val trailerKey: StateFlow<String?> = _trailerKey.asStateFlow()

    /** 海报取色结果（动态配色），null 表示还没算完或取色失败（回退主题色） */
    private val _palette = MutableStateFlow<PosterPalette?>(null)
    val palette: StateFlow<PosterPalette?> = _palette.asStateFlow()

    /** 分享卡片状态（Idle / Generating / Ready / Error） */
    private val _shareCardState = MutableStateFlow<ShareCardState>(ShareCardState.Idle)
    val shareCardState: StateFlow<ShareCardState> = _shareCardState.asStateFlow()

    /** 一次性的用户提示（保存结果等），显示后由界面层调 [clearUserMessage] 清空 */
    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    /** 是否正在生成，避免连点生成多张 */
    private val isGenerating: Boolean
        get() = _shareCardState.value is ShareCardState.Generating

    /** 详情已加载成功时返回其中的基础影片信息 */
    private fun currentMovie(): Movie? =
        (_uiState.value as? UiState.Success)?.data?.movie

    /**
     * 分享卡片生成任务。
     *
     * 单独持有引用，是为了能在「用户关掉预览」或「页面销毁」时 cancel：
     * 否则合成一张 1080×1440 的 Bitmap 会一直跑完（即使没人要了），
     * 白白占用 CPU 与堆内存，属于典型的后台任务泄漏。
     */
    private var shareJob: Job? = null

    /** 海报取色任务：页面销毁时随 viewModelScope 取消即可，这里单独持有便于重载时替换 */
    private var paletteJob: Job? = null

    init {
        loadDetail()
        observeWatchStatus()
        loadTrailer()
        observeNetworkRecovery()
    }

    /** 网络恢复：详情处于错误态时自动重载（边界场景任务 1） */
    private fun observeNetworkRecovery() {
        viewModelScope.launch {
            var wasOnline = networkMonitor.isOnline.value
            networkMonitor.onlineChanges.collect { online ->
                if (online && !wasOnline && _uiState.value is UiState.Error) {
                    // 网络刚恢复时给底层一点时间，避免立即重试又失败
                    kotlinx.coroutines.delay(1_200L)
                    loadDetail()
                }
                wasOnline = online
            }
        }
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            movieRepository.getMovieDetail(movieId)
                .catch { error ->
                    _uiState.value = UiState.Error(
                        error.userMessage(networkMonitor.isOnline.value),
                    )
                }
                .collect { movie ->
                    _uiState.value = UiState.Success(movie)
                    refreshPalette(movie)
                }
        }
    }

    /**
     * 海报取色：数据到位后再后台算一次，算完才推给界面，避免首帧抖动。
     * 详情重载（下拉/网络恢复）时取消上一次取色，防止旧海报的配色覆盖新海报。
     */
    private fun refreshPalette(movie: MovieDetail) {
        paletteJob?.cancel()
        paletteJob = viewModelScope.launch {
            _palette.value = extractPosterPalette(
                imageLoader = imageLoader,
                context = context,
                url = movie.movie.posterUrl,
            )
        }
    }

    /** 观察「想看」「已看」两个列表，更新按钮状态 */
    private fun observeWatchStatus() {
        viewModelScope.launch {
            favoriteRepository.getMoviesByStatus(FavoriteRepository.STATUS_WANT_TO_WATCH)
                .collect { list -> _isWantToWatch.value = list.any { it.id == movieId } }
        }
        viewModelScope.launch {
            favoriteRepository.getMoviesByStatus(FavoriteRepository.STATUS_WATCHED)
                .collect { list -> _isWatched.value = list.any { it.id == movieId } }
        }
    }

    private fun loadTrailer() {
        viewModelScope.launch {
            // 预告片属于次要信息：断网时不应让整个 ViewModel 崩溃（会直接把进程带崩），
            // 失败就静默降级为「暂无预告片」。
            movieRepository.getMovieTrailer(movieId)
                .catch { _trailerKey.value = null }
                .collect { key ->
                    _trailerKey.value = key
                }
        }
    }

    /** 切换「想看」 */
    fun toggleWantToWatch() {
        val movie = currentMovie() ?: return
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(movie)
        }
    }

    /** 标记「已看」：写入评分 + 短评 + 观影日期 */
    fun markWatched(rating: Double?, review: String?) {
        val movie = currentMovie() ?: return
        viewModelScope.launch {
            favoriteRepository.markWatched(
                movie.copy(
                    userRating = rating,
                    watchedDate = System.currentTimeMillis(),
                    review = review,
                )
            )
        }
    }

    // ===================== 分享卡片 =====================

    /**
     * 生成分享卡片。
     *
     * 合成与写文件都在 [viewModelScope] 的后台线程执行（生成器内部已切到 Default/IO），
     * 界面只通过 [shareCardState] 展示 Generating 加载态，主线程不做任何重活。
     */
    fun generateShareCard() {
        if (isGenerating) return
        val movie = currentMovie() ?: return

        // 前一次生成若还在跑（例如用户连点），先取消，避免并发合成两张大图
        shareJob?.cancel()
        shareJob = viewModelScope.launch {
            _shareCardState.value = ShareCardState.Generating
            runCatching {
                val bitmap = ShareCardGenerator.generate(context, movie)
                // 生成过程中用户可能已经关掉预览 / 退出页面，及时止损
                coroutineContext.ensureActive()
                val file = ShareCardStore.newCacheFile(context, movie.id)
                ShareCardStore.write(bitmap, file)
                ShareCardState.Ready(bitmap, file)
            }.onSuccess { ready ->
                _shareCardState.value = ready
            }.onFailure { error ->
                // CancellationException 不当作错误提示（用户主动关闭时属正常路径）
                if (error is kotlinx.coroutines.CancellationException) throw error
                _shareCardState.value = ShareCardState.Error(
                    error.message?.takeIf { it.isNotBlank() } ?: "分享卡片生成失败，请重试",
                )
            }
        }
    }

    /** 关闭预览 / 取消生成 */
    fun dismissShareCard() {
        shareJob?.cancel()
        shareJob = null
        _shareCardState.value = ShareCardState.Idle
    }

    /**
     * 保存当前卡片到相册。
     *
     * 只有界面层已经确认权限（Android 9 及以下）时才会调用；
     * 保存失败只提示，不影响卡片预览与系统分享。
     */
    fun saveShareCard() {
        val ready = _shareCardState.value as? ShareCardState.Ready ?: return
        viewModelScope.launch {
            val displayName = String.format(
                Locale.US,
                "B8_%d_%d.png",
                movieId,
                System.currentTimeMillis(),
            )
            val saved = GallerySaver.save(context, ready.bitmap, displayName)
            _userMessage.value = if (saved) "已保存到相册" else "保存失败，请检查存储空间后重试"
        }
    }

    /** 存储权限被拒绝时的降级提示：分享照常可用 */
    fun notifyStoragePermissionDenied() {
        _userMessage.value = "未授予存储权限，已跳过保存；仍可通过「分享」发送卡片"
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }

    /**
     * 页面销毁时的统一清理（内存泄漏治理）。
     *
     * viewModelScope 会随 ViewModel 自动取消，但分享任务持有的 Bitmap 引用
     * 需要主动断开，否则大图会一直被 ShareCardState 引着，直到 GC 被动回收。
     */
    override fun onCleared() {
        shareJob?.cancel()
        shareJob = null
        _shareCardState.value = ShareCardState.Idle
        super.onCleared()
    }
}

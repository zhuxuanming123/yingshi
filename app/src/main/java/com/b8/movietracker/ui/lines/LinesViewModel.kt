package com.b8.movietracker.ui.lines

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.b8.movietracker.core.ui.AppEvents
import com.b8.movietracker.domain.model.LineMemo
import com.b8.movietracker.domain.model.Movie
import com.b8.movietracker.domain.repository.FavoriteRepository
import com.b8.movietracker.domain.repository.LinesRepository
import com.b8.movietracker.util.LineTextRecognizer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

/** 台词本列表中的一个「影片筛选」选项 */
data class MovieFilterOption(
    val movieId: Long,
    val title: String,
    val count: Int,
)

/**
 * 「添加台词」流程的状态机。
 *
 * 四段式：SOURCE（选来源）→ RECOGNIZING（识别中）→ EDITING（校对/编辑）→ 保存。
 * 识别与「选图/拍照」解耦：相机/相册只管拿到 Uri，识别进度由这里驱动，
 * 所以权限被拒绝时不用改状态机，直接从 SOURCE 进 EDITING（手动输入）即可。
 */
data class AddLineUiState(
    val visible: Boolean = false,
    val stage: Stage = Stage.SOURCE,
    val draft: String = "",
    /** 已识别/拍摄的截图在私有目录里的文件名 */
    val imageName: String? = null,
    /** 当前关联的影片（从详情页进入时已预填） */
    val movieId: Long? = null,
    val movieTitle: String? = null,
    val posterUrl: String? = null,
    /** 从台词本页进入时，供用户挑选关联影片 */
    val candidateMovies: List<Movie> = emptyList(),
    val error: String? = null,
) {
    enum class Stage { SOURCE, RECOGNIZING, EDITING }

    /** 是否已经选好影片（保存按钮是否可点） */
    val canSave: Boolean get() = draft.isNotBlank() && movieId != null && movieTitle != null
}

/**
 * 台词本 ViewModel。
 *
 * 数据流：
 * - 仓库的 Flow（全部台词）与 query / 影片筛选两个 StateFlow 做 combine，得到展示列表；
 * - 筛选与搜索都在内存里做（个人手账量级），不额外查库，输入时零延迟。
 */
@HiltViewModel
class LinesViewModel @Inject constructor(
    private val repository: LinesRepository,
    private val favoriteRepository: FavoriteRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val movieFilter = MutableStateFlow<Long?>(null)

    private val _addState = MutableStateFlow(AddLineUiState())
    val addState: StateFlow<AddLineUiState> = _addState.asStateFlow()

    private val allLines = repository.observeLines()

    /** 展示列表（已按搜索词 + 影片筛选过滤） */
    val lines: StateFlow<List<LineMemo>> = combine(allLines, query, movieFilter) { list, q, movieId ->
        list.filter { line ->
            (movieId == null || line.movieId == movieId) &&
                (q.isBlank() || line.content.contains(q, ignoreCase = true) ||
                    line.movieTitle.contains(q, ignoreCase = true))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 影片筛选选项（从已有台词里聚合，按条数倒序） */
    val movieOptions: StateFlow<List<MovieFilterOption>> = allLines
        .map { list ->
            list.groupBy { it.movieId }
                .map { (id, items) -> MovieFilterOption(id, items.first().movieTitle, items.size) }
                .sortedByDescending { it.count }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 台词总数（空态与标题副文案用） */
    val totalCount: StateFlow<Int> = allLines
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** 当前搜索词（UI 双向绑定） */
    val searchQuery: StateFlow<String> = query.asStateFlow()

    /** 当前影片筛选（null=全部） */
    val selectedMovie: StateFlow<Long?> = movieFilter.asStateFlow()

    fun setQuery(value: String) {
        query.value = value
    }

    fun setMovieFilter(movieId: Long?) {
        movieFilter.value = movieId
    }

    // ==================== 添加台词 ====================

    /** 从「我的台词本」页打开：需要用户自己挑一部影片 */
    fun openAdd() {
        viewModelScope.launch {
            val candidates = runCatching { favoriteRepository.getAllMovies().first() }
                .getOrDefault(emptyList())
            _addState.value = AddLineUiState(visible = true, candidateMovies = candidates)
        }
    }

    /** 从详情页打开：影片已确定，直接进来源选择 */
    fun openAddFor(movieId: Long, title: String, posterUrl: String?) {
        _addState.value = AddLineUiState(
            visible = true,
            movieId = movieId,
            movieTitle = title,
            posterUrl = posterUrl,
        )
    }

    /** 在台词本页里手动指定关联影片 */
    fun selectMovie(movie: Movie) {
        _addState.update {
            it.copy(movieId = movie.id, movieTitle = movie.title, posterUrl = movie.posterUrl)
        }
    }

    fun dismissAdd() {
        _addState.value = AddLineUiState()
    }

    /** 跳过识别，直接手写 */
    fun startManualInput() {
        _addState.update { it.copy(stage = AddLineUiState.Stage.EDITING) }
    }

    fun updateDraft(text: String) {
        _addState.update { it.copy(draft = text) }
    }

    /**
     * 对相册/相机拿到的图片做 OCR。
     *
     * 全过程在 [viewModelScope] 的协程里：识别在 ML Kit 后台线程、图片拷贝在 IO 线程，
     * 主线程只接收状态变化，所以 UI 不会卡。
     */
    fun recognizeImage(uri: Uri) {
        _addState.update { it.copy(stage = AddLineUiState.Stage.RECOGNIZING, error = null) }
        viewModelScope.launch {
            val imageName = persistImage(uri)
            if (imageName == null) {
                _addState.update {
                    it.copy(
                        stage = AddLineUiState.Stage.EDITING,
                        error = "图片读取失败，请重新选择，或手动输入台词",
                    )
                }
                return@launch
            }

            val text = runCatching { LineTextRecognizer.recognize(context, uri) }
                .onFailure { error -> LineTextRecognizer.notifyFailure(error) }
                .getOrNull()

            _addState.update {
                it.copy(
                    stage = AddLineUiState.Stage.EDITING,
                    draft = text.orEmpty(),
                    imageName = imageName,
                    error = if (text.isNullOrBlank()) "没有识别到文字，可以手动补充" else null,
                )
            }
        }
    }

    /** 保存台词（校验 + 写库 + 提示） */
    fun save() {
        val state = _addState.value
        val movieId = state.movieId ?: return
        val title = state.movieTitle ?: return
        val content = state.draft.trim()
        if (content.isEmpty()) {
            _addState.update { it.copy(error = "台词不能为空") }
            return
        }

        viewModelScope.launch {
            runCatching {
                repository.add(
                    LineMemo(
                        movieId = movieId,
                        movieTitle = title,
                        posterUrl = state.posterUrl,
                        content = content,
                        imagePath = state.imageName,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }.onSuccess {
                _addState.value = AddLineUiState()
                AppEvents.toast("已保存到台词本")
            }.onFailure { error ->
                _addState.update { it.copy(error = error.message ?: "保存失败，请重试") }
            }
        }
    }

    fun delete(lineId: Long) {
        viewModelScope.launch {
            runCatching { repository.delete(lineId) }
                .onFailure { AppEvents.toast("删除失败：${it.message ?: "未知错误"}") }
        }
    }

    /** 把截图拷进私有目录（filesDir/lines），返回文件名；失败返回 null */
    private suspend fun persistImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "lines").apply { mkdirs() }
            val file = File(dir, "line_${UUID.randomUUID()}.jpg")
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
                true
            } ?: false
            if (copied) file.name else null
        }.getOrNull()
    }
}
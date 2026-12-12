package com.b8.movietracker.ui.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * 列表滑动性能治理：滑动中暂停「新图片的加载与解码」。
 *
 * 背景：
 *   Compose 的 LazyColumn 在快速滑动时每帧都会组合新 item，
 *   每个新 item 里的 AsyncImage 都会触发一次「网络/磁盘读取 + Bitmap 解码 + GPU 上传」，
 *   这些工作虽然不在主线程做，但解码结果回填、图片上传纹理、以及骨架屏的无限扫光动画
 *   都会抢主线程的帧时间，表现为滑动掉帧（jank）。
 *
 * 做法（等价于 RecyclerView 时代的 pause-on-scroll）：
 *   1. [ListScrollPerf] 把 LazyListState.isScrollInProgress 变成 CompositionLocal；
 *   2. PosterImage / ShimmerBox 在「滑动中」只渲染静态占位：
 *      - 不发起新的图片请求（不 decode、不占带宽）；
 *      - 停掉骨架屏的无限动画；
 *   3. 手指离开、惯性滚动结束后 isScrollInProgress=false，
 *      占位自然替换成真实图片（之前看过的图直接命中 Coil 内存缓存，无闪烁）。
 *
 * 已经加载完成的图片由于状态还留在组合里（或内存缓存命中），
 * 不会因为滑动而消失，用户不会看到「划过去又划回来图没了」。
 */
object ImageLoadGate {

    private val scrolling = MutableStateFlow(false)

    /** 当前是否处于列表滑动中（供非 Compose 的图片加载器读取） */
    val isScrolling: StateFlow<Boolean> = scrolling.asStateFlow()

    fun setScrolling(value: Boolean) {
        scrolling.value = value
    }

    /** 挂起直到滑动停止（给需要等待的后台加载使用） */
    suspend fun awaitIdle() {
        if (scrolling.value) scrolling.first { !it }
    }
}

/** 由列表页提供：列表当前是否在滑动中 */
val LocalListScrolling = compositionLocalOf { false }

/**
 * 在列表页调用一次：返回「是否滑动中」，并把状态同步到 [ImageLoadGate]。
 *
 * 用 derivedStateOf 包一层，避免 LazyListState 的每一像素偏移都触发调用方重组，
 * 只在 isScrollInProgress 真正翻转时才重组。
 */
@Composable
fun ListScrollPerf(state: LazyListState): Boolean {
    val scrolling by remember(state) { derivedStateOf { state.isScrollInProgress } }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }
            .distinctUntilChanged()
            .collect { ImageLoadGate.setScrolling(it) }
    }
    // 页面销毁（切 Tab / 返回）时把门闩复位，避免影响其它页面的图片加载
    DisposableEffect(state) {
        onDispose { ImageLoadGate.setScrolling(false) }
    }
    return scrolling
}

/** 网格版（LazyVerticalGrid）的同一套逻辑 */
@Composable
fun ListScrollPerf(state: LazyGridState): Boolean {
    val scrolling by remember(state) { derivedStateOf { state.isScrollInProgress } }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }
            .distinctUntilChanged()
            .collect { ImageLoadGate.setScrolling(it) }
    }
    DisposableEffect(state) {
        onDispose { ImageLoadGate.setScrolling(false) }
    }
    return scrolling
}
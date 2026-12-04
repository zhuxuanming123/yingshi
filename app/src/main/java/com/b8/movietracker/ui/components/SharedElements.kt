package com.b8.movietracker.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 共享元素工具。
 *
 * 「列表海报 → 详情大海报」的转场需要一个稳定的 key（同一部影片在前后两个页面
 * 用同一个 key 才能被识别成同一个元素）。这里统一生成 key，避免各处手写
 * "poster_$id" 导致一处写错就整段动画失效。
 *
 * 两个 scope 可以为 null：那样退化成普通 Modifier，页面在没有外层
 * SharedTransitionLayout 时（例如 Compose Preview）也能正常渲染。
 */
object SharedKeys {
    fun poster(movieId: Long): String = "poster-$movieId"
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun sharedPosterModifier(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    movieId: Long,
): Modifier {
    if (sharedTransitionScope == null || animatedVisibilityScope == null) return Modifier
    // sharedElement / rememberSharedContentState 都是 SharedTransitionScope 的成员扩展，
    // 必须在 scope 内部调用（with(scope) { ... }），不能写成 Modifier 的普通扩展调用。
    return with(sharedTransitionScope) {
        Modifier.sharedElement(
            state = rememberSharedContentState(key = SharedKeys.poster(movieId)),
            animatedVisibilityScope = animatedVisibilityScope,
        )
    }
}
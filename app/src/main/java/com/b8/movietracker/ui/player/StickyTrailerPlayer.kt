package com.b8.movietracker.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

/**
 * 详情页内的预告片播放器：同一块 WebView 在「页内 / 吸顶紧凑 / 全屏」三种形态间复用。
 *
 * 位置和尺寸由调用方通过 [modifier] 决定，这一层只负责画面、加载态、控制条与自动隐藏，
 * 因此切换形态不会重建 WebView，播放不会中断。
 */
@Composable
fun StickyTrailerPlayer(
    videoKey: String,
    title: String,
    modifier: Modifier = Modifier,
    fullscreen: Boolean,
    compact: Boolean,
    playerHeight: Dp = 0.dp,
    fullHeight: Dp = 0.dp,
    cornerRadius: Dp = 14.dp,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember(videoKey) { TrailerPlayerState(context, videoKey) }

    DisposableEffect(state) {
        state.startPolling(scope)
        onDispose { state.release() }
    }

    // 全屏时按返回键先退全屏，而不是直接退出页面
    BackHandler(enabled = fullscreen) { onToggleFullscreen() }

    var controlsVisible by remember(fullscreen) { mutableStateOf(!compact) }

    // 播放中 3s 无操作自动隐藏控制条；暂停或全屏刚进入时保持可见
    LaunchedEffect(controlsVisible, state.isPlaying, fullscreen, compact) {
        if (controlsVisible && state.isPlaying) {
            delay(3000)
            controlsVisible = false
        }
    }

    Box(
        modifier = modifier
            .then(
                if (fullscreen) Modifier.zIndex(30f) else Modifier,
            )
            .clip(RoundedCornerShape(if (fullscreen) 0.dp else cornerRadius))
            .background(Color.Black),
    ) {
        // 吸顶后容器只有 88dp 高，WebView 按原始（16:9）尺寸排版再整体缩放，
        // 否则页面按 88dp 重排会把画面裁掉一大块。
        val mediaScale = if (compact && fullHeight > 0.dp && playerHeight > 0.dp) {
            playerHeight.value / fullHeight.value
        } else {
            1f
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact && fullHeight > 0.dp) fullHeight else Dp.Unspecified)
                .graphicsLayer {
                    scaleX = mediaScale
                    scaleY = mediaScale
                    transformOrigin = TransformOrigin(0f, 0f)
                },
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { state.webView },
            )
        }

        // WebView 会吞掉触摸事件，这里用一层透明点击层接管「显示/隐藏控制条」
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures {
                        controlsVisible = !controlsVisible
                    }
                },
        )

        if (!state.isReady && !state.hasError) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (state.hasError) {
            Text(
                text = "预告片加载失败，可点右上角在浏览器打开",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PlayerControls(
                state = state,
                title = title,
                fullscreen = fullscreen,
                compact = compact,
                onToggleFullscreen = onToggleFullscreen,
                onClose = onClose,
            )
        }
    }
}
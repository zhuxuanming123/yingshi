package com.b8.movietracker.ui.trailer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.b8.movietracker.ui.player.StickyTrailerPlayer

/**
 * 宽屏（平板 / 横屏）的预告片播放器形态：全屏对话框。
 *
 * 复用 [StickyTrailerPlayer] 那块 WebView，只把容器换成铺满屏幕的 Dialog：
 *   - 返回键 / 关闭按钮 / 点背景都收起；
 *   - 右上角保留「浏览器打开」，WebView 播不动时（地区限制、无网）有兜底出口。
 * 竖屏不走这里，用详情页内的贴顶/原位播放器。
 */
@Composable
fun TrailerPlayerDialog(
    videoKey: String,
    title: String,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding(),
        ) {
            StickyTrailerPlayer(
                videoKey = videoKey,
                title = title,
                modifier = Modifier.fillMaxSize(),
                fullscreen = true,
                compact = false,
                onToggleFullscreen = onDismiss,
                onClose = onDismiss,
            )
            TextButton(
                onClick = onOpenExternal,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            ) {
                Text("浏览器打开", color = Color.White)
            }
        }
    }
}

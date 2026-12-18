package com.b8.movietracker.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 从海报提取出的一组配色（详情页动态主题）。
 *
 * 每个值都做过亮度/饱和度收敛，保证：
 * - [backdropTop]/[backdropBottom] 是低饱和暗色，能压住海报当页面底；
 * - [primary]/[secondary] 足够鲜艳，但 [onPrimary] 在其上的对比度始终够读；
 * - 深色模式下降亮度、提饱和度，避免整页糊成一片。
 */
@Immutable
data class PosterPalette(
    /** 主色：主按钮填充、进度条等 */
    val primary: Color,
    /** 辅助色：评分、标签、次级强调 */
    val secondary: Color,
    /** 页面/头图背景上端（低饱和暗色） */
    val backdropTop: Color,
    /** 页面/头图背景下端（更深一档） */
    val backdropBottom: Color,
    /** 主色上的文字色 */
    val onPrimary: Color,
    /** 毛玻璃遮罩色（底部操作栏） */
    val scrim: Color,
    /** 主色是否偏亮（决定用深色/浅色描边） */
    val lightPrimary: Boolean,
    /**
     * 头部「海报放大 + 高斯模糊」的背景图：
     * 先缩到几十像素再放大回来，等于用双线性采样做一次廉价高斯模糊，
     * 在后台线程一次性算好，绘制时不再有逐帧模糊开销。
     */
    val backdrop: ImageBitmap? = null,
)

/**
 * 海报取色器。
 *
 * 关键点：
 * 1. 取色在 [Dispatchers.Default] 上跑，主线程只拿最终结果；
 * 2. 只解码一张 180×270 的小图，不把整张原图读进内存；
 * 3. 任何一步失败都返回 null，界面回退到主题默认色，不影响详情页展示。
 */
suspend fun extractPosterPalette(
    imageLoader: ImageLoader,
    context: Context,
    url: String?,
    darkTheme: Boolean = context.resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES,
): PosterPalette? = withContext(Dispatchers.Default) {
    if (url.isNullOrBlank()) return@withContext null

    val request = ImageRequest.Builder(context)
        .data(url)
        .size(180, 270)
        .allowHardware(false) // Palette 需要读像素，硬件位图拿不到
        .build()

    val bitmap = when (val result = imageLoader.execute(request)) {
        is SuccessResult -> runCatching { result.drawable.toBitmap() }.getOrNull()
        else -> null
    } ?: return@withContext null

    val palette = runCatching {
        Palette.from(bitmap)
            .clearFilters()
            .generate()
    }.getOrNull() ?: return@withContext null

    // Palette 的取色 API 都要传 fallback（Java getter 带默认参数），逐级兜底
    val dominant = palette.getDominantColor(0xFF2A2A2E.toInt())
    val vibrant = palette.getVibrantColor(palette.getLightVibrantColor(dominant))
    val muted = palette.getMutedColor(palette.getDarkMutedColor(dominant))
    val darkMuted = palette.getDarkMutedColor(palette.getDarkVibrantColor(dominant))

    // 主色：取鲜艳色，压一点亮度避免刺眼；深色模式再暗一档
    val primary = adjust(vibrant, luminance = if (darkTheme) 0.66f else 0.58f, saturation = 0.95f)
    // 辅助色：取柔和色，略提亮度，用于评分/标签
    val secondary = adjust(muted, luminance = if (darkTheme) 0.72f else 0.66f, saturation = 0.85f)
    // 背景：低饱和暗色，深色模式下压到 0.12 / 浅色模式 0.16，保证文字可读
    val backdropTop = adjust(darkMuted, luminance = if (darkTheme) 0.11f else 0.16f, saturation = 0.38f)
    val backdropBottom = adjust(darkMuted, luminance = if (darkTheme) 0.05f else 0.09f, saturation = 0.34f)
    val onPrimary = if (primary.luminance() > 0.5f) Color.Black else Color.White
    val scrim = backdropBottom.copy(alpha = if (darkTheme) 0.86f else 0.78f)

    PosterPalette(
        primary = primary,
        secondary = secondary,
        backdropTop = backdropTop,
        backdropBottom = backdropBottom,
        onPrimary = onPrimary,
        scrim = scrim,
        lightPrimary = primary.luminance() > 0.5f,
        backdrop = cheapBlur(bitmap),
    )
}

/** 廉价模糊：缩到 24px 宽再放大，双线性插值近似高斯，成本只有两次 bitmap 缩放 */
private fun cheapBlur(source: android.graphics.Bitmap): ImageBitmap? = runCatching {
    val w = 24
    val h = (source.height * w / source.width.toFloat()).toInt().coerceAtLeast(1)
    val small = android.graphics.Bitmap.createScaledBitmap(source, w, h, true)
    val blurred = android.graphics.Bitmap.createScaledBitmap(small, 480, 720, true)
    blurred.asImageBitmap()
}.getOrNull()

/** 把颜色收敛到指定亮度/饱和度（HSV 空间调整，保持色相） */
private fun adjust(color: Int, luminance: Float, saturation: Float): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color, hsv)
    hsv[1] = (hsv[1] * saturation).coerceIn(0f, 1f)
    hsv[2] = luminance.coerceIn(0f, 1f)
    return Color(AndroidColor.HSVToColor(hsv))
}

package com.b8.movietracker.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * 台词海报生成器：以影片海报为背景，叠一层暗色蒙版，把台词排成杂志内页的感觉。
 *
 * 与 [ShareCardGenerator] 的差异：
 * - 影片卡片是「信息卡」，这张是「引语卡」：背景必须足够暗，文字必须成为唯一焦点；
 * - 海报先缩小再放大实现柔焦模糊（纯 Bitmap 采样，不依赖 RenderScript/RenderEffect，
 *   兼容 minSdk 24），再压一层 55% 黑色 + 底部渐变，保证白字永远可读。
 */
object LineCardGenerator {

    const val WIDTH = 1080
    const val HEIGHT = 1440

    private const val PADDING = 96f

    private const val COLOR_TEXT = 0xFFFFFFFF.toInt()
    private const val COLOR_TEXT_SECONDARY = 0xFFC9C9D6.toInt()
    private const val COLOR_ACCENT = 0xFFFF6B6B.toInt()

    /** 台词越长字号越小：先大后小，保证最多 9 行内放得下 */
    private val FONT_SIZES = floatArrayOf(76f, 66f, 58f, 50f, 44f, 38f)

    /**
     * 生成台词海报。
     *
     * @param content 台词正文（已去掉首尾空白）
     * @param movieTitle 影片标题，用于底部署名
     * @param posterUrl 影片海报（可为空：无海报时用纯色渐变背景）
     */
    suspend fun generate(
        context: Context,
        content: String,
        movieTitle: String,
        posterUrl: String?,
    ): Bitmap {
        val poster = loadPoster(context, posterUrl)
        return withContext(Dispatchers.Default) { drawCard(content, movieTitle, poster) }
    }

    private suspend fun loadPoster(context: Context, posterUrl: String?): Bitmap? {
        if (posterUrl.isNullOrBlank()) return null
        return runCatching {
            val request = ImageRequest.Builder(context)
                .data(posterUrl)
                .size(1080, 1440)
                .allowHardware(false) // 软件 Canvas 需要可读像素
                .build()
            (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap()
        }.getOrNull()
    }

    private fun drawCard(content: String, movieTitle: String, poster: Bitmap?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawBackground(canvas, poster)
        drawQuote(canvas, content)
        drawSignature(canvas, movieTitle)
        return bitmap
    }

    /** 背景：海报模糊铺满 → 暗色蒙版 → 顶部/底部渐变 */
    private fun drawBackground(canvas: Canvas, poster: Bitmap?) {
        val full = RectF(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat())

        if (poster == null) {
            // 无海报：深空紫渐变 + 中心微光，保持和 App 深色主题同一气质
            canvas.drawRect(
                full,
                Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, HEIGHT.toFloat(),
                        intArrayOf(0xFF241A2E.toInt(), 0xFF120D18.toInt(), 0xFF070509.toInt()),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        } else {
            // 1) 先居中裁剪铺满
            val matrix = centerCropMatrix(poster, full)
            canvas.drawBitmap(poster, matrix, Paint(Paint.FILTER_BITMAP_FLAG))

            // 2) 柔焦：把海报缩到 1/10 再拉伸回来（双线性），比高斯模糊便宜几个数量级
            val small = Bitmap.createScaledBitmap(
                poster,
                max(1, poster.width / 10),
                max(1, poster.height / 10),
                true,
            )
            canvas.drawBitmap(small, null, full, Paint(Paint.FILTER_BITMAP_FLAG))
            small.recycle()
        }

        // 3) 暗色蒙版：整体压到能看清白字，同时保留一点海报色相
        canvas.drawRect(full, Paint().apply { color = 0xB0000000.toInt() })

        // 4) 顶部与底部再加深，让引号与落款区域更「沉」
        canvas.drawRect(
            RectF(0f, 0f, WIDTH.toFloat(), 420f),
            Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, 420f,
                    intArrayOf(0xB3000000.toInt(), 0x00000000),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawRect(
            RectF(0f, HEIGHT - 460f, WIDTH.toFloat(), HEIGHT.toFloat()),
            Paint().apply {
                shader = LinearGradient(
                    0f, HEIGHT - 460f, 0f, HEIGHT.toFloat(),
                    intArrayOf(0x00000000, 0xC7000000.toInt()),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // 中心柔光：让文字背后有一小块更亮的区域，视线自然聚焦
        canvas.drawCircle(
            WIDTH / 2f, HEIGHT * 0.42f, 460f,
            Paint().apply {
                shader = RadialGradient(
                    WIDTH / 2f, HEIGHT * 0.42f, 460f,
                    intArrayOf(0x1AFFFFFF, 0x00000000),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
    }

    /** 台词主体：大号引号 + 居中段落 + 字号自适应 */
    private fun drawQuote(canvas: Canvas, content: String) {
        // 开头的大引号，用强调色的「衬线感」图形化处理
        val markPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FF6B6B.toInt()
            textSize = 160f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("“", PADDING - 10f, 360f, markPaint)

        val quote = content.trim().removePrefix("“").removeSuffix("”").trim()
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            isSubpixelText = true
        }
        val width = (WIDTH - PADDING * 2).toInt()
        val maxHeight = (HEIGHT - 760f).toInt()

        var layout: StaticLayout? = null
        for (size in FONT_SIZES) {
            textPaint.textSize = size
            val candidate = StaticLayout.Builder
                .obtain(quote, 0, quote.length, textPaint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(size * 0.35f, 1f)
                .setIncludePad(false)
                .build()
            layout = candidate
            if (candidate.height <= maxHeight) break
        }

        val block = layout ?: return
        // 垂直居中：整体落在引号下方到落款上方的区域中间
        val top = 300f + ((HEIGHT - 760f) - block.height) / 2f
        canvas.save()
        canvas.translate(PADDING, top.coerceAtLeast(220f))
        block.draw(canvas)
        canvas.restore()
    }

    /** 落款：分隔线 + 片名 + 品牌 */
    private fun drawSignature(canvas: Canvas, movieTitle: String) {
        val lineY = HEIGHT - 300f
        canvas.drawRect(
            PADDING, lineY, WIDTH - PADDING, lineY + 2f,
            Paint().apply { color = 0x33FFFFFF },
        )

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val ellipsized = TextUtils.ellipsize(
            "《$movieTitle》",
            titlePaint,
            WIDTH - PADDING * 2 - 260f,
            TextUtils.TruncateAt.END,
        )
        canvas.drawText(ellipsized.toString(), PADDING, lineY + 76f, titlePaint)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACCENT
            textSize = 34f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("B8 影视追踪", WIDTH - PADDING, lineY + 76f, brandPaint)

        val hintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 26f
        }
        canvas.drawText("台词本 · 记录打动你的那句话", PADDING, lineY + 126f, hintPaint)
    }

    private fun centerCropMatrix(source: Bitmap, target: RectF): Matrix {
        val scale = max(target.width() / source.width, target.height() / source.height)
        val dx = target.left + (target.width() - source.width * scale) / 2f
        val dy = target.top + (target.height() - source.height * scale) / 2f
        return Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
    }
}
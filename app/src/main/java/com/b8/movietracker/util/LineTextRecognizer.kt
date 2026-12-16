package com.b8.movietracker.util

import android.content.Context
import android.net.Uri
import com.b8.movietracker.core.ui.AppEvents
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 台词截图文字识别（ML Kit Text Recognition v2，中文模型）。
 *
 * 线程模型：
 * - 图片解码（[InputImage.fromFilePath] 会读文件）放 IO 线程，避免大图解码卡主线程；
 * - 识别本身由 ML Kit 在自己的后台线程执行，这里用 [suspendCancellableCoroutine]
 *   把 Task 回调桥接成挂起函数；协程取消后回调被 isActive 拦住，不会回到已销毁的界面。
 *
 * 识别结果按「行」拼接：ML Kit 的 TextBlock 已经按版面聚成段，行内空格交给原样输出，
 * 空行丢弃——台词通常是一句一行，拼出来可直接编辑。
 */
object LineTextRecognizer {

    /** 单例 recognizer：ML Kit 建议复用，重复创建会反复加载模型 */
    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    /**
     * 识别图片中的文字。
     *
     * @return 识别出的文本（可能为空串：图里没有文字或全是噪点）
     * @throws Exception 图片无法读取时抛出，调用方负责提示「换一张/手动输入」
     */
    suspend fun recognize(context: Context, uri: Uri): String {
        val image = withContext(Dispatchers.IO) {
            InputImage.fromFilePath(context, uri)
        }

        val result = suspendCancellableCoroutine { continuation ->
            val task = recognizer.process(image)
            task.addOnSuccessListener { text ->
                if (continuation.isActive) continuation.resume(text)
            }
            task.addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
            // 协程取消（退出页面）后 continuation 不再 active，回调会被上面的 isActive 拦掉；
            // ML Kit 的 Task 不提供公开的 cancel()，识别本身很快，留它跑完不会泄漏引用。
            continuation.invokeOnCancellation { }
        }

        return result.textBlocks
            .flatMap { it.lines }
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    /**
     * 识别失败时的统一提示：对外只暴露「能不能用」，异常细节写日志。
     * 这里用 AppEvents 让界面层统一弹 Toast，不打断正在编辑的流程。
     */
    fun notifyFailure(error: Throwable) {
        AppEvents.toast("文字识别失败，请换一张更清晰的截图，或直接手动输入")
        error.printStackTrace()
    }
}
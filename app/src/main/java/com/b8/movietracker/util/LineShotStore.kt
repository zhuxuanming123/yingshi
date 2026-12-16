package com.b8.movietracker.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * 拍照截图的临时存储。
 *
 * 相机 App（通过 [android.provider.MediaStore.ACTION_IMAGE_CAPTURE] / TakePicture 契约）
 * 需要先拿到一个「要写到哪」的 URI，且必须由 FileProvider 授权。
 * 放在 cache/shots/ 下：拍完读取识别，原图随后由系统缓存清理回收，不占用户空间。
 * 识别成功后，副本会由 ViewModel 拷进 filesDir/lines/ 长期保存。
 */
object LineShotStore {

    private const val AUTHORITY_SUFFIX = ".fileprovider"
    private const val SHOT_DIR = "shots"

    /** 创建一个新的拍摄目标文件（同名会覆盖，所以用时间戳） */
    fun newCameraFile(context: Context): File {
        val dir = File(context.cacheDir, SHOT_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "shot_${System.currentTimeMillis()}.jpg")
    }

    /** FileProvider URI（与 AndroidManifest 的 provider authorities 对应） */
    fun uri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, file)
}
package com.b8.movietracker.core.crash

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.widget.Toast
import com.b8.movietracker.MainActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 全局崩溃兜底（边界场景任务 4：UncaughtExceptionHandler）。
 *
 * 行为：
 *   1. 把崩溃信息（时间/线程/异常栈/机型/系统版本）写入 `files/crash/last_crash.txt`；
 *   2. 弹一条友好 Toast，避免"啪一下没了"；
 *   3. 自动重启到首页；但如果 30 秒内刚崩过一次（疑似启动循环崩溃），
 *      则不再重启，直接交给系统默认处理器，防止无限重启。
 *
 * 注意：这里拿到的 Context 必须是 Application，不能持有 Activity。
 */
class CrashHandler(
    private val app: Application,
    private val fallbackHandler: Thread.UncaughtExceptionHandler? = null,
) : Thread.UncaughtExceptionHandler {

    /** 安装前系统已有的处理器：崩溃循环时交还给它，由系统正常结束进程 */
    private val defaultHandler: Thread.UncaughtExceptionHandler? =
        fallbackHandler ?: Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        val crashFile = CrashLogStore.file(app)
        // 先判断"是否是刚崩过"再写日志，否则本次写入会覆盖上次的时间戳
        val crashedRecently =
            crashFile.exists() && System.currentTimeMillis() - crashFile.lastModified() < 30_000L

        runCatching { CrashLogStore.record(app, thread, throwable) }
        runCatching { showFriendlyToast() }

        if (crashedRecently) {
            // 疑似启动即崩的循环：不再重启，交给系统处理
            SystemClock.sleep(300)
            defaultHandler?.uncaughtException(thread, throwable)
            return
        }

        // 留出 Toast 展示时间，再拉起首页并结束当前进程
        SystemClock.sleep(1200)
        runCatching {
            app.startActivity(
                Intent(app, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
                ),
            )
        }
        Process.killProcess(Process.myPid())
        kotlin.system.exitProcess(10)
    }

    private fun showFriendlyToast() {
        val toast = Toast.makeText(app, "应用出了点问题，已记录日志，正在重新打开…", Toast.LENGTH_LONG)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            toast.show()
        } else {
            Handler(Looper.getMainLooper()).post { toast.show() }
        }
    }
}

/**
 * 崩溃日志读写：落盘到 `files/crash/last_crash.txt`，供「设置 - 崩溃日志」查看/清空。
 */
object CrashLogStore {

    private const val DIR = "crash"
    private const val FILE = "last_crash.txt"

    fun file(context: Context): File = File(File(context.filesDir, DIR), FILE)

    fun record(context: Context, thread: Thread, throwable: Throwable) {
        val file = file(context)
        file.parentFile?.mkdirs()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            .format(Date())
        file.writeText(
            buildString {
                appendLine("时间：$time")
                appendLine("线程：${thread.name}")
                appendLine("机型：${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("系统：Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("异常：${throwable.javaClass.name}: ${throwable.message}")
                appendLine("堆栈：")
                appendLine(throwable.stackTraceToString())
            },
            Charsets.UTF_8,
        )
    }

    /** 读取最近一次崩溃日志；没有则返回 null */
    fun latest(context: Context): String? =
        file(context).takeIf { it.exists() }?.readText(Charsets.UTF_8)

    fun clear(context: Context) {
        file(context).delete()
    }
}
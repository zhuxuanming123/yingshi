package com.b8.movietracker

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.b8.movietracker.domain.model.ThemeMode
import com.b8.movietracker.ui.navigation.MovieTrackerApp
import com.b8.movietracker.ui.splash.SplashAnimation
import com.b8.movietracker.ui.theme.B8MovieTrackerTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * 主入口 Activity。
 *
 * 职责：
 *   1. 处理通知/桌面小组件点击跳转（EXTRA_MOVIE_ID），App 在前台时走 onNewIntent；
 *   2. 启动时先读 DataStore 配置，配置就绪后再结束启动画面 —— 保证深色模式
 *      "首帧即深色"，不会先闪一下浅色界面；
 *   3. 把主题模式交给 Compose 主题，后续在设置页切换时实时重组。
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        /** 通知/小组件点击跳转详情页时传递的影片 ID key */
        const val EXTRA_MOVIE_ID = "movie_id"
        /** 未携带影片 ID 的启动 */
        private const val NO_MOVIE_ID = -1L
        /** 自定义深链 scheme：b8://mylist、b8://detail/{id} */
        private const val DEEPLINK_SCHEME = "b8"
    }

    private val viewModel: MainViewModel by viewModels()

    /** 待跳转的影片 id；null 表示普通启动 */
    private val pendingMovieId = MutableStateFlow<Long?>(null)

    /**
     * 跳转请求序号：同一部影片被连续点击时 movieId 不变，
     * 靠这个自增的序号让 Compose 侧的 LaunchedEffect 再次触发。
     */
    private val navigationRequest = MutableStateFlow(0)

    /**
     * 外部 DeepLink（b8://mylist、b8://detail/{id}）。
     * 桌面小组件用 URI 点击而不是 extra，这样即使从浏览器/其他 App 打开也能工作；
     * 消费后置回 null，避免屏幕旋转等重组时重复跳转。
     */
    private val deepLink = MutableStateFlow<Uri?>(null)

    /**
     * 系统启动画面是否已让位。
     * 系统 SplashScreen 窗口会盖在 Activity 之上，应用内动画必须等它退场，
     * 否则会在下面"空播"完；这里在退场回调里立即移除 splash，再开始播放。
     */
    private val splashExited = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // 必须在 super.onCreate() 之前安装，才能接管启动画面
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // 系统启动画面退场后立刻通知 Compose 开始播放应用内开场动画
        splashScreen.setOnExitAnimationListener { provider ->
            provider.remove()
            splashExited.value = true
        }
        // 兜底：部分设备/模拟器不回调退场，超时后强制开始播放，避免动画被系统画面吞掉
        window.decorView.postDelayed({ splashExited.value = true }, 600L)

        // 冷启动：读取通知/小组件传来的 movieId 或 deep link
        pendingMovieId.value = intent.readMovieId()
        deepLink.value = intent.readDeepLink()

        setContent {
            // 配置未就绪时不渲染内容（此时启动画面还在），就绪后按真实主题渲染首帧
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val movieId by pendingMovieId.collectAsStateWithLifecycle()
            val requestId by navigationRequest.collectAsStateWithLifecycle()
            val link by deepLink.collectAsStateWithLifecycle()
            // 系统启动画面退场后才开始播应用内动画
            val systemSplashExited by splashExited.collectAsStateWithLifecycle()

            // 启动动画只出现在「冷启动且没有直达目标」时：
            //  - 深链/小组件直达详情页时跳过，避免多一步等待；
            //  - rememberSaveable 让旋转屏幕、切后台回来都不会重播。
            var showSplash by rememberSaveable {
                mutableStateOf(savedInstanceState == null && movieId == null && link == null)
            }

            B8MovieTrackerTheme(themeMode = settings?.themeMode ?: ThemeMode.SYSTEM) {
                Box(Modifier.fillMaxSize()) {
                    // 真实界面先渲染：启动动画播放期间首页照常拉数据/图片，结束即"有内容"
                    MovieTrackerApp(
                        initialMovieId = movieId,
                        navigationRequest = requestId,
                        deepLink = link,
                        onDeepLinkHandled = { deepLink.value = null },
                    )
                    // 覆盖层只负责淡出，不参与入场动画（首帧就要盖住内容，不能从透明开始）
                    AnimatedVisibility(
                        visible = showSplash && systemSplashExited,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(durationMillis = 240)),
                    ) {
                        SplashAnimation(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }

    /**
     * App 已经在运行（例如从桌面小组件点进来）时不会重建 Activity，
     * 只会回调这里；必须在这里接管新的 movieId，否则会停留在原来的页面。
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val movieId = intent.readMovieId()
        if (movieId != null) {
            pendingMovieId.value = movieId
            navigationRequest.value += 1
        }
        // 外部 DeepLink（小组件/浏览器）：交给 NavHost 按 uriPattern 匹配路由
        deepLink.value = intent.readDeepLink()
    }

    private fun Intent.readMovieId(): Long? =
        getLongExtra(EXTRA_MOVIE_ID, NO_MOVIE_ID).takeIf { it != NO_MOVIE_ID }

    /** VIEW + 自定义 scheme 的 Intent 才是深链，其余（如普通启动）返回 null */
    private fun Intent.readDeepLink(): Uri? =
        takeIf { it.action == Intent.ACTION_VIEW && it.data?.scheme == DEEPLINK_SCHEME }?.data
}
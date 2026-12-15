package com.b8.movietracker.ui.navigation

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.b8.movietracker.ui.detail.DetailScreen
import com.b8.movietracker.ui.home.HomeScreen
import com.b8.movietracker.ui.mylist.MyListScreen
import com.b8.movietracker.ui.search.SearchScreen
import com.b8.movietracker.ui.settings.SettingsScreen

/**
 * 路由常量集中定义（避免手写字符串散落各处导致拼写错误）。
 */
object Routes {
    const val HOME = "home"                 // 首页
    const val SEARCH = "search"             // 搜索页
    const val MY_LIST = "my_list"           // 我的片单
    const val SETTINGS = "settings"         // 设置中心
    const val DETAIL = "detail/{movieId}"   // 详情页（带路径参数）

    /** 生成详情页路由，如 detail/3 */
    fun detail(movieId: Long): String = "detail/$movieId"

    /** DeepLink：打开「我的片单」（桌面小组件点击整块时使用） */
    const val DEEPLINK_MY_LIST = "b8://mylist"

    /** DeepLink：打开详情页（桌面小组件点击单条影片时使用） */
    const val DEEPLINK_DETAIL = "b8://detail/{movieId}"
}

/** 页面转场时长：够看出层次，又不至于让人等 */
private const val TRANSITION_MS = 260
private const val EXIT_MS = 180

/**
 * 应用根组件：底部导航（4 个 Tab：首页 / 搜索 / 我的片单 / 设置）+ NavHost 页面容器。
 *
 * @param initialMovieId 非空时表示"从通知/桌面小组件进入"，启动后自动导航到对应详情页
 * @param navigationRequest 跳转请求序号，同一部影片被重复点击时靠它再次触发导航
 * @param deepLink 来自外部（桌面小组件 / 浏览器）的 b8:// 链接：
 *        b8://mylist 打开我的片单，b8://detail/{id} 打开详情页
 * @param onDeepLinkHandled 深链消费完回调，清空状态，避免旋转屏幕后重复跳转
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MovieTrackerApp(
    initialMovieId: Long? = null,
    navigationRequest: Int = 0,
    deepLink: Uri? = null,
    onDeepLinkHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    // 全局错误提示（限流/服务端异常/本地写失败等）：仓储层或网络层统一投递到这里，
    // 避免各个页面重复弹 Toast，也保证任何页面都不会因错误静默而"看起来没反应"（边界场景任务 1/3）。
    LaunchedEffect(Unit) {
        com.b8.movietracker.core.ui.AppEvents.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // 通知/小组件点击跳转：有 movieId 时导航到详情页（App 在前台时由 onNewIntent 递增序号触发）
    LaunchedEffect(navigationRequest, initialMovieId) {
        if (initialMovieId != null) {
            navController.navigate(Routes.detail(initialMovieId))
        }
    }

    // 外部 DeepLink：交给 NavController 按 NavHost 里声明的 uriPattern 匹配路由
    LaunchedEffect(deepLink) {
        val uri = deepLink ?: return@LaunchedEffect
        val intent = Intent(Intent.ACTION_VIEW, uri).setPackage(context.packageName)
        navController.handleDeepLink(intent)
        onDeepLinkHandled()
    }

    // 监听当前导航栈顶，用于判断底部栏显示与选中项
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 详情页不显示底部导航栏（只在四个主页面显示）
    val showBottomBar = currentRoute in setOf(
        Routes.HOME, Routes.SEARCH, Routes.MY_LIST, Routes.SETTINGS,
    )

    // 底部 Tab 切换的通用逻辑：避免重复入栈，并保留各 Tab 的状态
    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // SharedTransitionLayout 必须包住 NavHost：列表与详情页是两棵不同的组合树，
    // 只有同一个 SharedTransitionScope 才能把「海报」识别成同一个共享元素。
    SharedTransitionLayout {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentRoute == Routes.HOME,
                            onClick = { navigateToTab(Routes.HOME) },
                            icon = { Icon(Icons.Filled.Home, contentDescription = "首页") },
                            label = { Text("首页") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.SEARCH,
                            onClick = { navigateToTab(Routes.SEARCH) },
                            icon = { Icon(Icons.Filled.Search, contentDescription = "搜索") },
                            label = { Text("搜索") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.MY_LIST,
                            onClick = { navigateToTab(Routes.MY_LIST) },
                            icon = {
                                Icon(
                                    Icons.AutoMirrored.Filled.List,
                                    contentDescription = "我的片单",
                                )
                            },
                            label = { Text("我的片单") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.SETTINGS,
                            onClick = { navigateToTab(Routes.SETTINGS) },
                            icon = { Icon(Icons.Filled.Settings, contentDescription = "设置") },
                            label = { Text("设置") },
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(innerPadding),
                // 进入：淡入 + 轻微上移；退出：只淡出（避免两层同时位移显得晃）
                enterTransition = {
                    fadeIn(tween(TRANSITION_MS)) +
                        slideInVertically(tween(TRANSITION_MS)) { it / 16 }
                },
                exitTransition = { fadeOut(tween(EXIT_MS)) },
                popEnterTransition = { fadeIn(tween(TRANSITION_MS)) },
                popExitTransition = {
                    fadeOut(tween(EXIT_MS)) +
                        slideOutVertically(tween(TRANSITION_MS)) { it / 16 }
                },
            ) {
                // 首页
                composable(Routes.HOME) {
                    HomeScreen(
                        onMovieClick = { movieId ->
                            navController.navigate(Routes.detail(movieId))
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                    )
                }
                // 搜索页
                composable(Routes.SEARCH) {
                    SearchScreen(
                        onMovieClick = { movieId ->
                            navController.navigate(Routes.detail(movieId))
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                    )
                }
                // 我的片单（支持 b8://mylist 深链：桌面小组件点整块时进入这里）
                composable(
                    route = Routes.MY_LIST,
                    deepLinks = listOf(navDeepLink { uriPattern = Routes.DEEPLINK_MY_LIST }),
                ) {
                    MyListScreen(
                        onMovieClick = { movieId ->
                            navController.navigate(Routes.detail(movieId))
                        },
                        onOpenSettings = { navigateToTab(Routes.SETTINGS) },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                    )
                }
                // 设置中心
                composable(Routes.SETTINGS) {
                    SettingsScreen()
                }
                // 详情页（列表 → 详情 导航；同时支持 b8://detail/{id} 深链）
                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("movieId") { type = NavType.LongType }),
                    deepLinks = listOf(navDeepLink { uriPattern = Routes.DEEPLINK_DETAIL }),
                ) {
                    DetailScreen(
                        onBack = { navController.popBackStack() },
                        onMovieClick = { movieId ->
                            // 相似推荐点进去：压一层新详情页，返回时回到上一部
                            navController.navigate(Routes.detail(movieId))
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                    )
                }
            }
        }
    }
}
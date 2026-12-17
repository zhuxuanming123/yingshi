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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.b8.movietracker.ui.achievement.AchievementFeedViewModel
import com.b8.movietracker.ui.achievement.AchievementUnlockHost
import com.b8.movietracker.ui.achievement.AchievementsScreen
import com.b8.movietracker.ui.detail.DetailScreen
import com.b8.movietracker.ui.home.HomeScreen
import com.b8.movietracker.ui.lines.LinesScreen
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
    const val LINES = "lines"               // 我的台词本
    const val SETTINGS = "settings"         // 设置中心
    const val DETAIL = "detail/{movieId}"   // 详情页（带路径参数）

    /** 台词本路由（带「从详情页直接添加」的预置影片参数，全部有默认值，Tab 可直接跳 lines） */
    const val LINES_ARGS =
        "lines?addId={addId}&addTitle={addTitle}&addPoster={addPoster}"

    /** 生成详情页路由，如 detail/3 */
    fun detail(movieId: Long): String = "detail/$movieId"

    /** 生成「台词本 + 预置影片」路由：详情页「添加台词」直接落到添加弹窗 */
    fun linesWithAdd(movieId: Long, title: String, posterUrl: String?): String =
        "lines?addId=$movieId" +
            "&addTitle=${Uri.encode(title)}" +
            "&addPoster=${Uri.encode(posterUrl.orEmpty())}"

    /** DeepLink：打开「我的片单」（桌面小组件点击整块时使用） */
    const val DEEPLINK_MY_LIST = "b8://mylist"

    /** DeepLink：打开详情页（桌面小组件点击单条影片时使用） */
    const val DEEPLINK_DETAIL = "b8://detail/{movieId}"

    /** DeepLink：打开成就墙（成就解锁通知点击时使用） */
    const val DEEPLINK_ACHIEVEMENTS = "b8://achievements"

    /** 成就墙（从「我的片单」头部进入，或点成就通知直达） */
    const val ACHIEVEMENTS = "achievements"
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
    val achievementFeedViewModel: AchievementFeedViewModel = hiltViewModel()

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

    // 详情页不显示底部导航栏（只在五个主页面显示）
    val isLinesRoute = currentRoute?.startsWith(Routes.LINES) == true
    val showBottomBar = currentRoute in setOf(
        Routes.HOME, Routes.SEARCH, Routes.MY_LIST, Routes.SETTINGS,
    ) || isLinesRoute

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
        Box(modifier = Modifier.fillMaxSize()) {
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
                            label = { Text("片单") },
                        )
                        NavigationBarItem(
                            selected = isLinesRoute,
                            onClick = { navigateToTab(Routes.LINES) },
                            icon = {
                                Icon(Icons.Filled.Edit, contentDescription = "我的台词本")
                            },
                            label = { Text("台词本") },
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
                        onOpenAchievements = { navController.navigate(Routes.ACHIEVEMENTS) },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                    )
                }
                // 我的台词本（Tab 进入；从详情页进入时带预置影片，直接弹出添加弹窗）
                composable(
                    route = Routes.LINES_ARGS,
                    arguments = listOf(
                        navArgument("addId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                        navArgument("addTitle") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("addPoster") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                    ),
                ) { entry ->
                    LinesScreen(
                        initialAddMovieId = entry.arguments?.getLong("addId") ?: -1L,
                        initialAddTitle = entry.arguments?.getString("addTitle").orEmpty(),
                        initialAddPoster = entry.arguments
                            ?.getString("addPoster")
                            ?.takeIf { it.isNotBlank() },
                    )
                }
                // 成就墙（我的片单头部 / 成就通知深链进入）
                composable(
                    route = Routes.ACHIEVEMENTS,
                    deepLinks = listOf(navDeepLink { uriPattern = Routes.DEEPLINK_ACHIEVEMENTS }),
                ) {
                    AchievementsScreen(onBack = { navController.popBackStack() })
                }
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
                        onAddLine = { movie ->
                            navController.navigate(
                                Routes.linesWithAdd(movie.id, movie.title, movie.posterUrl),
                            )
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                    )
                }
            }
        }

        // 全局成就解锁提示：盖在 Scaffold 之上，任何页面都能看到「点亮」动效
        AchievementUnlockHost(
            unlocks = achievementFeedViewModel.unlocks,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
    }
}
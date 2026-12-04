package com.b8.movietracker.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.b8.movietracker.domain.model.ThemeMode

/**
 * B8 全局主题。
 *
 * 三件事：
 *   1. 按用户设置（跟随系统/浅色/深色）选择色板，并下发 Typography / Shapes；
 *   2. 把 Material 色板之外的语义色（评分金、海报占位等）通过 [LocalB8ExtraColors] 下发；
 *   3. 同步系统状态栏/导航栏颜色与图标明暗，避免「App 深色 + 系统浅色」时顶部留白边。
 */
@Composable
fun B8MovieTrackerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) b8DarkColorScheme() else b8LightColorScheme()
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    val view = LocalView.current
    // 缓存「上一次设置过的系统栏背景色」，只有变化时才重新设置 Window
    val appliedBarColor = remember { IntArray(1) { Int.MIN_VALUE } }
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val background = colorScheme.background.toArgb()
            if (appliedBarColor[0] != background) {
                appliedBarColor[0] = background
                activity.applySystemBarBackground(background)
            }
            WindowCompat.getInsetsController(activity.window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalB8ExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = B8Typography,
            shapes = B8Shapes,
            content = content,
        )
    }
}

/** 便捷访问语义扩展色（评分金、海报占位等）：`b8Colors().rating` */
@Composable
fun b8Colors(): B8ExtraColors = LocalB8ExtraColors.current

/**
 * 从任意 Context 找到宿主 Activity（Compose 里拿到的可能是 ContextThemeWrapper）。
 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
private fun Activity.applySystemBarBackground(background: Int) {
    window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(background))
    // statusBarColor / navigationBarColor 在 API 35 起被系统忽略（强制 edge-to-edge），
    // 低版本仍然依赖它给系统栏上色，因此保留并抑制弃用警告。
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        window.statusBarColor = background
        window.navigationBarColor = background
    }
}
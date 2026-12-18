package com.b8.movietracker.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.b8.movietracker.domain.model.AppTheme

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
    theme: AppTheme = AppTheme.LIGHT,
    content: @Composable () -> Unit,
) {
    val darkTheme = theme.isDark
    // 目标色板 → 逐色插值：切主题时颜色是「渐变过去」的，不会整屏闪一下
    val colorScheme = animatedColorScheme(colorSchemeFor(theme))
    val extraColors = extraColorsFor(theme)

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
/**
 * 颜色过渡：把目标色板里所有「会大面积出现」的颜色做成 340ms 的平滑插值。
 *
 * 只动颜色、不动布局，所以切换主题时不会闪白/闪黑；首帧时动画从同值开始，等于没有额外开销。
 */
@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 340, easing = FastOutSlowInEasing)

    @Composable
    fun animate(color: Color, label: String): Color =
        animateColorAsState(targetValue = color, animationSpec = spec, label = label).value

    return target.copy(
        primary = animate(target.primary, "primary"),
        onPrimary = animate(target.onPrimary, "onPrimary"),
        primaryContainer = animate(target.primaryContainer, "primaryContainer"),
        onPrimaryContainer = animate(target.onPrimaryContainer, "onPrimaryContainer"),
        secondary = animate(target.secondary, "secondary"),
        onSecondary = animate(target.onSecondary, "onSecondary"),
        secondaryContainer = animate(target.secondaryContainer, "secondaryContainer"),
        onSecondaryContainer = animate(target.onSecondaryContainer, "onSecondaryContainer"),
        tertiary = animate(target.tertiary, "tertiary"),
        onTertiary = animate(target.onTertiary, "onTertiary"),
        background = animate(target.background, "background"),
        onBackground = animate(target.onBackground, "onBackground"),
        surface = animate(target.surface, "surface"),
        onSurface = animate(target.onSurface, "onSurface"),
        surfaceVariant = animate(target.surfaceVariant, "surfaceVariant"),
        onSurfaceVariant = animate(target.onSurfaceVariant, "onSurfaceVariant"),
        surfaceContainer = animate(target.surfaceContainer, "surfaceContainer"),
        surfaceContainerLow = animate(target.surfaceContainerLow, "surfaceContainerLow"),
        surfaceContainerHigh = animate(target.surfaceContainerHigh, "surfaceContainerHigh"),
        surfaceContainerHighest = animate(target.surfaceContainerHighest, "surfaceContainerHighest"),
        outline = animate(target.outline, "outline"),
        outlineVariant = animate(target.outlineVariant, "outlineVariant"),
        inverseSurface = animate(target.inverseSurface, "inverseSurface"),
        inverseOnSurface = animate(target.inverseOnSurface, "inverseOnSurface"),
        error = animate(target.error, "error"),
        onError = animate(target.onError, "onError"),
    )
}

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
package com.b8.movietracker.ui.theme

import androidx.compose.ui.graphics.Color
import com.b8.movietracker.domain.model.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * 四套主题的可访问性验收：文字对比度必须达到 WCAG 2.1 AA。
 *
 * 正文 / 次要文字 ≥ 4.5:1，主色与背景 ≥ 3:1（大字号与图标阈值）。
 * 这些是纯色值计算，不依赖 Android 运行时，跑在 JVM 单测里。
 */
class ThemeContrastTest {

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val v = value.toDouble()
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `body text passes WCAG AA on every theme`() {
        AppTheme.entries.forEach { theme ->
            val scheme = colorSchemeFor(theme)

            assertTrue(
                "$theme 正文对比度不足: ${contrast(scheme.onBackground, scheme.background)}",
                contrast(scheme.onBackground, scheme.background) >= 4.5,
            )
            assertTrue(
                "$theme surface 正文对比度不足",
                contrast(scheme.onSurface, scheme.surface) >= 4.5,
            )
            assertTrue(
                "$theme 次要文字对比度不足: ${contrast(scheme.onSurfaceVariant, scheme.surface)}",
                contrast(scheme.onSurfaceVariant, scheme.surface) >= 4.5,
            )
            assertTrue(
                "$theme 主色与背景对比度不足（图标/大字阈值 3:1）",
                contrast(scheme.primary, scheme.background) >= 3.0,
            )
        }
    }

    @Test
    fun `primary button label stays readable`() {
        AppTheme.entries.forEach { theme ->
            val scheme = colorSchemeFor(theme)
            assertTrue(
                "$theme 主按钮文字对比度不足",
                contrast(scheme.onPrimary, scheme.primary) >= 4.5,
            )
        }
    }

    /** 纯黑主题必须是真黑：OLED 屏上黑色像素不发光，才谈得上省电。 */
    @Test
    fun `pure black theme uses true black background`() {
        val scheme = colorSchemeFor(AppTheme.PURE_BLACK)
        listOf(scheme.background, scheme.surface, scheme.surfaceContainerLowest)
            .forEach { color ->
                assertTrue(
                    "纯黑主题背景必须是 #000000，实际 ${color}",
                    color.red == 0f && color.green == 0f && color.blue == 0f,
                )
            }
    }
}
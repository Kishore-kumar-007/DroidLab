package com.nammagamingtamil.droidlab.core.designsystem

import androidx.compose.ui.graphics.Color
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.modules
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleTabBarTest {

    @Test fun responsiveTabBarScrollPolicyAdaptsToWidthFontScaleAndTabCount() {
        // 2-tab modules (AudioScope, ArchLink) fill width on standard portrait & landscape, scroll on 320dp or 2.0x.
        assertFalse(ComponentPolicy.scrollableModuleTabs(widthDp = 412f, fontScale = 1.0f, tabCount = 2))
        assertFalse(ComponentPolicy.scrollableModuleTabs(widthDp = 800f, fontScale = 1.0f, tabCount = 2))
        assertTrue(ComponentPolicy.scrollableModuleTabs(widthDp = 320f, fontScale = 1.0f, tabCount = 2))
        assertTrue(ComponentPolicy.scrollableModuleTabs(widthDp = 412f, fontScale = 2.0f, tabCount = 2))

        // 4-tab modules (NotiFlow, FocusOS, FileLab, SystemLab) scroll on portrait/320dp/2.0x, expand on landscape >= 540dp.
        assertTrue(ComponentPolicy.scrollableModuleTabs(widthDp = 320f, fontScale = 1.0f, tabCount = 4))
        assertTrue(ComponentPolicy.scrollableModuleTabs(widthDp = 412f, fontScale = 1.0f, tabCount = 4))
        assertFalse(ComponentPolicy.scrollableModuleTabs(widthDp = 640f, fontScale = 1.0f, tabCount = 4))
        assertTrue(ComponentPolicy.scrollableModuleTabs(widthDp = 640f, fontScale = 2.0f, tabCount = 4))
    }

    @Test fun moduleTabColorsMaintainWcagAaContrastAcrossAllEightPalettesAndSixModules() {
        for (style in ThemeStyle.entries) {
            for (isDark in listOf(true, false)) {
                val scheme = resolveColorScheme(style, isDark)
                val tokens = resolveLabTokens(style, isDark)
                val barBackground = compositeOver(tokens.surfaceCard, scheme.background)

                // Unselected label ink against tab bar background must maintain WCAG AA (>= 4.5:1).
                val unselectedContrast = contrastRatio(scheme.onSurfaceVariant, barBackground)
                assertTrue(
                    "Unselected tab contrast $unselectedContrast too low for $style dark=$isDark",
                    unselectedContrast >= 4.5,
                )

                for (module in modules) {
                    val accent = moduleAccent(module, isDark)
                    val container = moduleBadgeContainer(module, isDark)
                    val colors = resolveModuleTabColors(
                        accentColor = accent,
                        selectedContainerColor = container,
                        tokens = tokens,
                        scheme = scheme,
                    )
                    val effectiveSelectedBg = compositeOver(colors.selectedContainer, barBackground)
                    val selectedContrast = contrastRatio(colors.selectedContent, effectiveSelectedBg)
                    assertTrue(
                        "Selected tab contrast $selectedContrast too low for ${module.id} in $style dark=$isDark",
                        selectedContrast >= 4.5,
                    )
                }
            }
        }
    }

    @Test fun moduleTabPolicyEnforcesMinimumTouchTargetsAndNonColorIndicator() {
        assertTrue(ComponentPolicy.MIN_TOUCH_TARGET_DP >= 48f)
        assertTrue(ModuleTabPolicy.INDICATOR_HEIGHT_DP >= 3f)
        assertTrue(ModuleTabPolicy.SELECTED_BORDER_WIDTH_DP > ModuleTabPolicy.UNSELECTED_BORDER_WIDTH_DP)
    }

    private fun compositeOver(foreground: Color, background: Color): Color {
        val alpha = foreground.alpha
        val inv = 1f - alpha
        return Color(
            red = foreground.red * alpha + background.red * inv,
            green = foreground.green * alpha + background.green * inv,
            blue = foreground.blue * alpha + background.blue * inv,
            alpha = 1f,
        )
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a) + 0.05
        val lb = relativeLuminance(b) + 0.05
        return max(la, lb) / min(la, lb)
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}

package com.nammagamingtamil.droidlab.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.VisualEffects
import com.nammagamingtamil.droidlab.core.model.modules
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSystemTest {

    @Test fun allStylesAndModesPassWcagContrastAndModuleDetectionThresholds() {
        for (style in ThemeStyle.entries) {
            for (isDark in listOf(true, false)) {
                val label = "$style/${if (isDark) "Dark" else "Light"}"
                val scheme = resolveColorScheme(style, isDark)
                val tokens = resolveLabTokens(style, isDark)
                val card = compositeOver(tokens.surfaceCard, scheme.background)

                assertTrue("$label onBackground/background >= 4.5", contrast(scheme.onBackground, scheme.background) >= 4.5)
                assertTrue("$label onSurface/surface >= 4.5", contrast(scheme.onSurface, scheme.surface) >= 4.5)
                assertTrue("$label onSurface/card >= 4.5", contrast(scheme.onSurface, card) >= 4.5)
                assertTrue("$label onSurfaceVariant/card >= 4.5", contrast(scheme.onSurfaceVariant, card) >= 4.5)
                assertTrue("$label primary/card >= 4.5", contrast(scheme.primary, card) >= 4.5)
                assertTrue("$label onPrimary/primary >= 4.5", contrast(scheme.onPrimary, scheme.primary) >= 4.5)
                assertTrue("$label onPrimaryContainer/primaryContainer >= 4.5", contrast(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5)
                assertTrue("$label onSecondaryContainer/secondaryContainer >= 4.5", contrast(scheme.onSecondaryContainer, scheme.secondaryContainer) >= 4.5)
                assertTrue("$label error/card >= 4.5", contrast(scheme.error, card) >= 4.5)
                assertTrue("$label onError/error >= 4.5", contrast(scheme.onError, scheme.error) >= 4.5)
                assertTrue("$label outline/card >= 3.0", contrast(scheme.outline, card) >= 3.0)

                assertTrue("$label onStatusActive/statusActive >= 4.5", contrast(tokens.onStatusActive, tokens.statusActive) >= 4.5)
                assertTrue("$label statusActive/card >= 4.5", contrast(tokens.statusActive, card) >= 4.5)
                assertTrue("$label onStatusActiveContainer/statusActiveContainer >= 4.5", contrast(tokens.onStatusActiveContainer, tokens.statusActiveContainer) >= 4.5)
                assertTrue("$label onStatusWarning/statusWarning >= 4.5", contrast(tokens.onStatusWarning, tokens.statusWarning) >= 4.5)
                assertTrue("$label statusWarning/card >= 4.5", contrast(tokens.statusWarning, card) >= 4.5)
                assertTrue("$label onStatusWarningContainer/statusWarningContainer >= 4.5", contrast(tokens.onStatusWarningContainer, tokens.statusWarningContainer) >= 4.5)
                assertTrue("$label onStatusError/statusError >= 4.5", contrast(tokens.onStatusError, tokens.statusError) >= 4.5)
                assertTrue("$label statusError/card >= 4.5", contrast(tokens.statusError, card) >= 4.5)
                assertTrue("$label onStatusErrorContainer/statusErrorContainer >= 4.5", contrast(tokens.onStatusErrorContainer, tokens.statusErrorContainer) >= 4.5)
                assertTrue("$label statusNeutral/statusNeutralContainer >= 4.5", contrast(tokens.statusNeutral, tokens.statusNeutralContainer) >= 4.5)

                // Untouched module dark-mode detection bounds
                if (isDark) {
                    assertTrue("$label background.red < 0.5f", scheme.background.red < 0.5f)
                    assertTrue("$label surface.luminance() < 0.4f", scheme.surface.luminance() < 0.4f)
                } else {
                    assertTrue("$label background.red >= 0.5f", scheme.background.red >= 0.5f)
                    assertTrue("$label surface.luminance() >= 0.4f", scheme.surface.luminance() >= 0.4f)
                }
            }
        }
    }

    @Test fun allModuleAccentsAndBadgeContainersMeetWcagContrast() {
        assertEquals(6, modules.size)
        for (module in modules) {
            for (isDark in listOf(true, false)) {
                val label = "${module.id}/${if (isDark) "Dark" else "Light"}"
                val accent = moduleAccent(module, isDark)
                val onAccent = onModuleAccent(module, isDark)
                val container = moduleBadgeContainer(module, isDark)
                val onContainer = onModuleBadgeContainer(module, isDark)

                assertTrue("$label onModuleAccent/moduleAccent >= 4.5", contrast(onAccent, accent) >= 4.5)
                assertTrue("$label onModuleBadgeContainer/moduleBadgeContainer >= 4.5", contrast(onContainer, container) >= 4.5)
            }
        }
    }

    @Test fun visualEffectsRespectAnimatorScaleAndStyleTokens() {
        assertEquals(VisualEffects.Reduced, effectiveVisualEffects(VisualEffects.Standard, 0f))
        assertEquals(VisualEffects.Reduced, effectiveVisualEffects(VisualEffects.Standard, -0.5f))
        assertEquals(VisualEffects.Standard, effectiveVisualEffects(VisualEffects.Standard, 1f))
        assertEquals(VisualEffects.Reduced, effectiveVisualEffects(VisualEffects.Reduced, 0f))
        assertEquals(VisualEffects.Minimal, effectiveVisualEffects(VisualEffects.Minimal, 0f))
        assertEquals(VisualEffects.Minimal, effectiveVisualEffects(VisualEffects.Minimal, 1f))

        val frostedStandardDark = resolveLabTokens(ThemeStyle.FrostedGlass, true, VisualEffects.Standard)
        assertEquals(0.74f, frostedStandardDark.glassAlpha, 0.001f)
        assertTrue(frostedStandardDark.enableMotion)
        assertFalse(frostedStandardDark.enableGlowAccent)

        val frostedReducedLight = resolveLabTokens(ThemeStyle.FrostedGlass, false, VisualEffects.Reduced)
        assertEquals(0.90f, frostedReducedLight.glassAlpha, 0.001f)
        assertFalse(frostedReducedLight.enableMotion)

        val frostedMinimal = resolveLabTokens(ThemeStyle.FrostedGlass, true, VisualEffects.Minimal)
        assertEquals(1f, frostedMinimal.glassAlpha, 0.001f)
        assertFalse(frostedMinimal.enableMotion)
        assertFalse(frostedMinimal.enableGlowAccent)

        val neonStandard = resolveLabTokens(ThemeStyle.CyberNeon, true, VisualEffects.Standard)
        assertTrue(neonStandard.enableGlowAccent)
        assertTrue(neonStandard.enableMotion)

        val neonReduced = resolveLabTokens(ThemeStyle.CyberNeon, true, VisualEffects.Reduced)
        assertFalse(neonReduced.enableGlowAccent)
        assertFalse(neonReduced.enableMotion)

        val neonMinimal = resolveLabTokens(ThemeStyle.CyberNeon, true, VisualEffects.Minimal)
        assertFalse(neonMinimal.enableGlowAccent)
        assertFalse(neonMinimal.enableMotion)
    }

    @Test fun exactKeyTokensTypographyAndShapesMatchSpec() {
        assertEquals(Color(0xFF34D399), resolveColorScheme(ThemeStyle.MaterialExpressive, true).primary)
        assertEquals(Color(0xFF22E6F2), resolveColorScheme(ThemeStyle.CyberNeon, true).primary)
        assertEquals(Color(0xFF60C5FF), resolveColorScheme(ThemeStyle.FrostedGlass, true).primary)
        assertEquals(Color(0xFF000000), resolveColorScheme(ThemeStyle.AmoledMinimal, true).background)

        val distinctDarkPrimaries = ThemeStyle.entries.map { resolveColorScheme(it, true).primary }.toSet()
        assertEquals(4, distinctDarkPrimaries.size)

        assertEquals(44.sp, LabTypography.displayLarge.fontSize)
        assertEquals(26.sp, LabTypography.headlineLarge.fontSize)
        assertEquals(18.sp, LabTypography.titleLarge.fontSize)
        assertEquals(RoundedCornerShape(20.dp), labShapes(ThemeStyle.MaterialExpressive).large)
        assertEquals(RoundedCornerShape(14.dp), labShapes(ThemeStyle.CyberNeon).large)
        assertEquals(RoundedCornerShape(22.dp), labShapes(ThemeStyle.FrostedGlass).large)
        assertEquals(RoundedCornerShape(16.dp), labShapes(ThemeStyle.AmoledMinimal).large)
        assertEquals(14.dp, resolveLabTokens(ThemeStyle.CyberNeon, true).cardCorner)
        assertEquals(22.dp, resolveLabTokens(ThemeStyle.FrostedGlass, true).cardCorner)
        assertEquals(16.dp, resolveLabTokens(ThemeStyle.AmoledMinimal, true).cardCorner)
    }

    private fun compositeOver(fg: Color, bg: Color): Color {
        val a = fg.alpha
        return Color(
            red = fg.red * a + bg.red * (1f - a),
            green = fg.green * a + bg.green * (1f - a),
            blue = fg.blue * a + bg.blue * (1f - a),
            alpha = 1f,
        )
    }

    private fun contrast(fg: Color, bg: Color): Double {
        val resolvedFg = if (fg.alpha < 1f) compositeOver(fg, bg) else fg
        val l1 = relativeLuminance(resolvedFg)
        val l2 = relativeLuminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}

package com.nammagamingtamil.droidlab.core.designsystem

import androidx.compose.ui.graphics.Color
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.modules
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentPolicyTest {

    @Test fun touchTargetsAndLayoutBreakpointsMeetPolicy() {
        assertTrue(ComponentPolicy.MIN_TOUCH_TARGET_DP >= 48f)
        assertTrue(ComponentPolicy.SWITCH_ROW_MIN_HEIGHT_DP >= 56f)
        assertEquals(840f, ComponentPolicy.MAX_CONTENT_WIDTH_DP, 0.001f)

        assertEquals(1, ComponentPolicy.columnsForWidth(320f))
        assertEquals(1, ComponentPolicy.columnsForWidth(499f))
        assertEquals(2, ComponentPolicy.columnsForWidth(500f))
        assertEquals(2, ComponentPolicy.columnsForWidth(900f))

        assertFalse(ComponentPolicy.useNavigationRail(599f))
        assertTrue(ComponentPolicy.useNavigationRail(600f))
        assertTrue(ComponentPolicy.useNavigationRail(840f))

        assertEquals(16f, ComponentPolicy.horizontalPagePaddingDp(360f), 0.001f)
        assertEquals(16f, ComponentPolicy.horizontalPagePaddingDp(599f), 0.001f)
        assertEquals(24f, ComponentPolicy.horizontalPagePaddingDp(600f), 0.001f)

        assertFalse(ComponentPolicy.prefersSegmentedControls(0))
        assertTrue(ComponentPolicy.prefersSegmentedControls(1))
        assertTrue(ComponentPolicy.prefersSegmentedControls(3))
        assertTrue(ComponentPolicy.prefersSegmentedControls(4))
        assertFalse(ComponentPolicy.prefersSegmentedControls(5))
    }

    @Test fun badgeTonesStateKindsAndModuleIconsAreComplete() {
        assertEquals(5, LabBadgeTone.entries.size)
        assertEquals(4, LabStateKind.entries.size)

        val resolvedIcons = modules.map { module ->
            val icon = LabIcons.moduleIcon(module.id)
            assertNotNull("Expected glyph for ${module.id}", icon)
            assertEquals(24f, icon.viewportWidth, 0.001f)
            assertEquals(24f, icon.viewportHeight, 0.001f)
            icon
        }
        assertEquals(modules.size, resolvedIcons.toSet().size)
    }

    @Test fun compactActionContainerColorPreservesContrastAcrossAllStylesAndModules() {
        val opaqueBase = Color(0xFF34D399)
        assertEquals(
            opaqueBase,
            compactActionContainerColor(
                baseContainer = opaqueBase,
                subtleSurface = Color.Gray,
                enabled = true,
                active = true,
            ),
        )
        assertEquals(
            opaqueBase.copy(alpha = 0.32f).alpha,
            compactActionContainerColor(
                baseContainer = opaqueBase.copy(alpha = 0.28f),
                subtleSurface = Color.Gray,
                enabled = true,
                active = true,
            ).alpha,
            0.001f,
        )
        assertEquals(
            opaqueBase.copy(alpha = 0.5f).alpha,
            compactActionContainerColor(
                baseContainer = opaqueBase.copy(alpha = 0.18f),
                subtleSurface = Color.Gray,
                enabled = false,
                active = true,
            ).alpha,
            0.001f,
        )

        for (style in ThemeStyle.entries) {
            for (isDark in listOf(true, false)) {
                val scheme = resolveColorScheme(style, isDark)
                val tokens = resolveLabTokens(style, isDark)
                val card = compositeOver(tokens.surfaceCard, scheme.background)
                val expectedIdleAlpha = if (isDark) 0.18f else 0.12f

                for (module in modules) {
                    val accent = moduleAccent(module, isDark)
                    val baseContainer = accent.copy(alpha = expectedIdleAlpha)

                    val idle = compactActionContainerColor(
                        baseContainer = baseContainer,
                        subtleSurface = tokens.surfaceSubtle,
                        enabled = true,
                        active = false,
                    )
                    assertEquals(baseContainer.alpha, idle.alpha, 0.0001f)

                    val active = compactActionContainerColor(
                        baseContainer = baseContainer,
                        subtleSurface = tokens.surfaceSubtle,
                        enabled = true,
                        active = true,
                    )
                    assertTrue(
                        "$style/$isDark/${module.id} active alpha <= 0.32f",
                        active.alpha <= accent.copy(alpha = 0.32f).alpha + 0.0001f,
                    )

                    val idleBg = compositeOver(idle, card)
                    val activeBg = compositeOver(active, card)
                    val idleContrast = contrast(accent, idleBg)
                    val activeContrast = contrast(accent, activeBg)
                    assertTrue(
                        "$style/$isDark/${module.id} idle contrast ($idleContrast) >= 4.5",
                        idleContrast >= 4.5,
                    )
                    assertTrue(
                        "$style/$isDark/${module.id} active contrast ($activeContrast) >= 3.0",
                        activeContrast >= 3.0,
                    )
                }
            }
        }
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

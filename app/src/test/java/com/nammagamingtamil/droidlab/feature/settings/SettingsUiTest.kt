package com.nammagamingtamil.droidlab.feature.settings

import com.nammagamingtamil.droidlab.core.model.Choices
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.core.model.ThemeMode
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.VisualEffects
import com.nammagamingtamil.droidlab.core.model.modules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsUiTest {

    @Test fun cyberNeonSystemDarkWithZeroAnimatorScaleDisablesGlowAndReducesEffects() {
        val spec = buildThemePreviewSpec(
            style = ThemeStyle.CyberNeon,
            mode = ThemeMode.System,
            systemDark = true,
            effects = VisualEffects.Standard,
            animatorScale = 0f,
        )
        assertTrue(spec.isDark)
        assertEquals(VisualEffects.Reduced, spec.effectiveEffects)
        assertFalse(spec.tokens.enableGlowAccent)
        assertFalse(spec.tokens.enableMotion)

        val activeSpec = buildThemePreviewSpec(
            style = ThemeStyle.CyberNeon,
            mode = ThemeMode.System,
            systemDark = false,
            effects = VisualEffects.Standard,
            animatorScale = 1f,
        )
        assertFalse(activeSpec.isDark)
        assertEquals(VisualEffects.Standard, activeSpec.effectiveEffects)
        assertTrue(activeSpec.tokens.enableGlowAccent)
        assertTrue(activeSpec.tokens.enableMotion)
    }

    @Test fun frostedGlassLightMinimalUsesOpaqueSurfaceAndIgnoresSystemDark() {
        val spec = buildThemePreviewSpec(
            style = ThemeStyle.FrostedGlass,
            mode = ThemeMode.Light,
            systemDark = true,
            effects = VisualEffects.Minimal,
            animatorScale = 1f,
        )
        assertFalse(spec.isDark)
        assertEquals(VisualEffects.Minimal, spec.effectiveEffects)
        assertEquals(1f, spec.tokens.glassAlpha, 0.001f)
        assertFalse(spec.tokens.enableMotion)
    }

    @Test fun allFourThemeStylesProduceDistinctPrimaryColors() {
        val darkPrimaries = ThemeStyle.entries.map { style ->
            buildThemePreviewSpec(
                style = style,
                mode = ThemeMode.Dark,
                systemDark = false,
                effects = VisualEffects.Standard,
            ).colorScheme.primary
        }.toSet()
        assertEquals(4, darkPrimaries.size)

        val lightPrimaries = ThemeStyle.entries.map { style ->
            buildThemePreviewSpec(
                style = style,
                mode = ThemeMode.Light,
                systemDark = true,
                effects = VisualEffects.Standard,
            ).colorScheme.primary
        }.toSet()
        assertEquals(4, lightPrimaries.size)
    }

    @Test fun settingsSummaryStateTracksVisibleModulesAndAnimatorScale() {
        val partial = settingsSummaryState(
            choices = Choices(
                profile = Profile.Normal,
                theme = ThemeMode.Dark,
                hidden = setOf("archlink", "filelab"),
            ),
            animatorDurationScale = 0f,
        )
        assertEquals(4, partial.visibleCount)
        assertEquals(6, partial.totalCount)
        assertTrue(partial.animatorScaleReduced)

        val defaultState = settingsSummaryState(
            choices = Choices(
                profile = Profile.Normal,
                theme = ThemeMode.Dark,
                hidden = emptySet(),
            ),
            animatorDurationScale = 1f,
        )
        assertEquals(6, defaultState.visibleCount)
        assertEquals(6, defaultState.totalCount)
        assertFalse(defaultState.animatorScaleReduced)

        val allHidden = settingsSummaryState(
            choices = Choices(
                profile = Profile.Exam,
                theme = ThemeMode.System,
                hidden = modules.map { it.id }.toSet(),
            ),
            animatorDurationScale = -1f,
        )
        assertEquals(0, allHidden.visibleCount)
        assertEquals(6, allHidden.totalCount)
        assertTrue(allHidden.animatorScaleReduced)
    }
}

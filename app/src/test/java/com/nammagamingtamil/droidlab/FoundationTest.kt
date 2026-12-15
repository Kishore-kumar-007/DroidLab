package com.nammagamingtamil.droidlab

import androidx.datastore.preferences.core.*
import com.nammagamingtamil.droidlab.core.model.*
import com.nammagamingtamil.droidlab.core.preferences.*
import org.junit.Assert.*
import org.junit.Test

class FoundationTest {
    @Test fun registryProvidesSixStableRoutes() {
        val ids = listOf("notiflow", "focusos", "archlink", "audioscope", "filelab", "systemlab")
        assertEquals(ids, modules.map { it.id })
        assertEquals(ids.map { "module/$it" }, modules.map { it.route })
    }

    @Test fun defaultsAreNormalDarkAndAllVisible() {
        val state = decode(emptyPreferences())
        assertEquals(Profile.Normal, state.profile)
        assertEquals(ThemeMode.Dark, state.theme)
        assertEquals(modules, state.visibleModules)
    }

    @Test fun visibilityEditsPreserveOtherChoices() {
        val prefs = mutablePreferencesOf()
        setVisibility(prefs, "archlink", false)
        setVisibility(prefs, "notiflow", false)
        setVisibility(prefs, "archlink", true)
        assertEquals(modules.filter { it.id != "notiflow" }, decode(prefs).visibleModules)
    }

    @Test fun savedProfileAndThemeAreDecoded() {
        assertEquals(Profile.Exam, decode(preferencesOf(profileKey to "exam")).profile)
        assertEquals(Profile.Normal, decode(preferencesOf(profileKey to "obsolete")).profile)
        assertEquals(ThemeMode.System, decode(preferencesOf(themeKey to "system")).theme)
    }

    @Test fun styleAndEffectsDefaultAndDecodeSafely() {
        val compat = Choices(Profile.Normal, ThemeMode.Dark, emptySet())
        assertEquals(ThemeStyle.MaterialExpressive, compat.style)
        assertEquals(VisualEffects.Standard, compat.effects)

        val empty = decode(emptyPreferences())
        assertEquals(ThemeStyle.MaterialExpressive, empty.style)
        assertEquals(VisualEffects.Standard, empty.effects)

        val custom = decode(preferencesOf(
            profileKey to "coding",
            themeKey to "light",
            styleKey to "frosted_glass",
            effectsKey to "minimal",
        ))
        assertEquals(Profile.Coding, custom.profile)
        assertEquals(ThemeMode.Light, custom.theme)
        assertEquals(ThemeStyle.FrostedGlass, custom.style)
        assertEquals(VisualEffects.Minimal, custom.effects)

        val corrupt = decode(preferencesOf(
            profileKey to "exam",
            styleKey to "unknown_legacy_style",
            effectsKey to "bad_fx",
        ))
        assertEquals(Profile.Exam, corrupt.profile)
        assertEquals(ThemeStyle.MaterialExpressive, corrupt.style)
        assertEquals(VisualEffects.Standard, corrupt.effects)
    }
}

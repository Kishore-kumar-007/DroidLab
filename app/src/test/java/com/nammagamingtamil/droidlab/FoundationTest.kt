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
}

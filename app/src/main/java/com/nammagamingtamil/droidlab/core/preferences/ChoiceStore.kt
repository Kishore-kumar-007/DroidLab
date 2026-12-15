package com.nammagamingtamil.droidlab.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.nammagamingtamil.droidlab.core.model.*
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("foundation")
internal val profileKey = stringPreferencesKey("profile")
internal val themeKey = stringPreferencesKey("theme")
internal val styleKey = stringPreferencesKey("theme_style")
internal val effectsKey = stringPreferencesKey("visual_effects")
private val hiddenKey = stringSetPreferencesKey("hidden_modules")

internal fun decode(prefs: Preferences) = Choices(
    Profile.entries.find { it.key == prefs[profileKey] } ?: Profile.Normal,
    ThemeMode.entries.find { it.key == prefs[themeKey] } ?: ThemeMode.Dark,
    prefs[hiddenKey].orEmpty(),
    ThemeStyle.entries.find { it.key == prefs[styleKey] } ?: ThemeStyle.MaterialExpressive,
    VisualEffects.entries.find { it.key == prefs[effectsKey] } ?: VisualEffects.Standard,
)

internal fun setVisibility(prefs: MutablePreferences, id: String, visible: Boolean) {
    val hidden = prefs[hiddenKey].orEmpty()
    prefs[hiddenKey] = if (visible) hidden - id else hidden + id
}

class ChoiceStore(context: Context) {
    private val store = context.applicationContext.store
    val choices = store.data.map(::decode)
    suspend fun profile(value: Profile) = store.edit { it[profileKey] = value.key }
    suspend fun theme(value: ThemeMode) = store.edit { it[themeKey] = value.key }
    suspend fun style(value: ThemeStyle) = store.edit { it[styleKey] = value.key }
    suspend fun effects(value: VisualEffects) = store.edit { it[effectsKey] = value.key }
    suspend fun visibility(id: String, visible: Boolean) = store.edit { setVisibility(it, id, visible) }
}

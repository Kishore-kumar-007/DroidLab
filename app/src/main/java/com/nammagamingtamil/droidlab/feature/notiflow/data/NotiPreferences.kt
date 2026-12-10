package com.nammagamingtamil.droidlab.feature.notiflow.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("notiflow")
private val captureKey = booleanPreferencesKey("capture")
private val automationKey = booleanPreferencesKey("automation")
private val daysKey = intPreferencesKey("days")
private val excludedKey = stringSetPreferencesKey("excluded")
private val metadataKey = stringSetPreferencesKey("metadata")

data class NotiSettings(
    val capture: Boolean = false,
    val automation: Boolean = false,
    val days: Int = 30,
    val excluded: Set<String> = emptySet(),
    val metadata: Set<String> = emptySet(),
)

class NotiPreferences(context: Context) {
    private val store = context.applicationContext.store
    val settings = store.data.map {
        NotiSettings(it[captureKey] ?: false, it[automationKey] ?: false, it[daysKey] ?: 30,
            it[excludedKey].orEmpty(), it[metadataKey].orEmpty())
    }
    suspend fun capture(enabled: Boolean) = store.edit { it[captureKey] = enabled }
    suspend fun automation(enabled: Boolean) = store.edit { it[automationKey] = enabled }
    suspend fun retention(days: Int) = store.edit { it[daysKey] = days }
    suspend fun excluded(pkg: String, enabled: Boolean) = toggle(excludedKey, pkg, enabled)
    suspend fun metadata(pkg: String, enabled: Boolean) = toggle(metadataKey, pkg, enabled)
    private suspend fun toggle(key: Preferences.Key<Set<String>>, pkg: String, enabled: Boolean) = store.edit {
        val previous = it[key].orEmpty()
        it[key] = if (enabled) previous + pkg else previous - pkg
    }
}

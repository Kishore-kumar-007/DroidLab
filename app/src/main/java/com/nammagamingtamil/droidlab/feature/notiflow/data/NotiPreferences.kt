package com.nammagamingtamil.droidlab.feature.notiflow.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.nammagamingtamil.droidlab.feature.notiflow.domain.TopicConfig
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("notiflow")
private val captureKey = booleanPreferencesKey("capture")
private val automationKey = booleanPreferencesKey("automation")
private val daysKey = intPreferencesKey("days")
private val excludedKey = stringSetPreferencesKey("excluded")
private val metadataKey = stringSetPreferencesKey("metadata")
private val intelligenceEnabledKey = booleanPreferencesKey("intelligence_enabled")
private val autoCategorizeKey = booleanPreferencesKey("auto_categorize_learned")
private val techTopicsKey = stringSetPreferencesKey("tech_topics")
private val unwantedTopicsKey = stringSetPreferencesKey("unwanted_topics")

data class NotiSettings(
    val capture: Boolean = false,
    val automation: Boolean = false,
    val days: Int = 30,
    val excluded: Set<String> = emptySet(),
    val metadata: Set<String> = emptySet(),
    val intelligenceEnabled: Boolean = true,
    val autoCategorizeLearned: Boolean = true,
    val techTopics: Set<String> = TopicConfig.DEFAULT_TECH_KEYWORDS,
    val unwantedTopics: Set<String> = TopicConfig.DEFAULT_UNWANTED_KEYWORDS,
) {
    fun topicConfig(): TopicConfig = TopicConfig(techTopics, unwantedTopics)
}

class NotiPreferences(context: Context) {
    private val store = context.applicationContext.store
    val settings = store.data.map {
        val tech = if (techTopicsKey in it) it[techTopicsKey].orEmpty() else TopicConfig.DEFAULT_TECH_KEYWORDS
        val unwanted = if (unwantedTopicsKey in it) it[unwantedTopicsKey].orEmpty() else TopicConfig.DEFAULT_UNWANTED_KEYWORDS
        NotiSettings(
            capture = it[captureKey] ?: false,
            automation = it[automationKey] ?: false,
            days = it[daysKey] ?: 30,
            excluded = it[excludedKey].orEmpty(),
            metadata = it[metadataKey].orEmpty(),
            intelligenceEnabled = it[intelligenceEnabledKey] ?: true,
            autoCategorizeLearned = it[autoCategorizeKey] ?: true,
            techTopics = tech,
            unwantedTopics = unwanted,
        )
    }
    suspend fun capture(enabled: Boolean) = store.edit { it[captureKey] = enabled }
    suspend fun automation(enabled: Boolean) = store.edit { it[automationKey] = enabled }
    suspend fun retention(days: Int) = store.edit { it[daysKey] = days }
    suspend fun excluded(pkg: String, enabled: Boolean) = toggle(excludedKey, pkg, enabled)
    suspend fun metadata(pkg: String, enabled: Boolean) = toggle(metadataKey, pkg, enabled)
    suspend fun intelligenceEnabled(enabled: Boolean) = store.edit { it[intelligenceEnabledKey] = enabled }
    suspend fun autoCategorizeLearned(enabled: Boolean) = store.edit { it[autoCategorizeKey] = enabled }
    suspend fun updateTechTopics(topics: Set<String>) = store.edit {
        it[techTopicsKey] = topics.map { term -> term.trim().lowercase() }.filter(String::isNotEmpty).toSet()
    }
    suspend fun updateUnwantedTopics(topics: Set<String>) = store.edit {
        it[unwantedTopicsKey] = topics.map { term -> term.trim().lowercase() }.filter(String::isNotEmpty).toSet()
    }
    suspend fun resetTopics() = store.edit {
        it.remove(techTopicsKey)
        it.remove(unwantedTopicsKey)
    }
    private suspend fun toggle(key: Preferences.Key<Set<String>>, pkg: String, enabled: Boolean) = store.edit {
        val previous = it[key].orEmpty()
        it[key] = if (enabled) previous + pkg else previous - pkg
    }
}

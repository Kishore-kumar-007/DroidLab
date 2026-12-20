package com.nammagamingtamil.droidlab.feature.filelab

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import java.io.IOException

private val Context.fileViews by preferencesDataStore("filelab_views")
private val optionsKey = stringPreferencesKey("views")
private val favoritesKey = stringSetPreferencesKey("favorites")

internal class FileViews(context: Context) {
    private val store = context.applicationContext.fileViews
    val data = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { prefs ->
        val options = runCatching {
            val v = JSONArray(prefs[optionsKey] ?: "[]")
            ViewOptions(FileSort.valueOf(v.getString(0)), v.getBoolean(1), v.getBoolean(2),
                v.getBoolean(3), Layout.valueOf(v.getString(4)), Quality.valueOf(v.getString(5)),
                v.getInt(6).coerceIn(0,9))
        }.getOrDefault(ViewOptions())
        options to prefs[favoritesKey].orEmpty()
    }
    suspend fun update(view: ViewOptions) {
        store.edit { it[optionsKey] = JSONArray(listOf(view.sort.name, view.reverse, view.folders,
            view.hidden, view.layout.name, view.quality.name, view.level)).toString() }
    }
    suspend fun toggle(path: String) {
        store.edit {
            val saved = it[favoritesKey].orEmpty()
            it[favoritesKey] = if (path in saved) saved - path else saved + path
        }
    }
    suspend fun forget(root: String) {
        store.edit { it[favoritesKey] = it[favoritesKey].orEmpty().filterNot { p -> p.substringBefore('\n') == root }.toSet() }
    }
}

internal fun trailKey(trail: List<Doc>) = trail.joinToString("\n") { it.uri.toString() }

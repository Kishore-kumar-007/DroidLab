package com.nammagamingtamil.droidlab.feature.filelab

import java.io.IOException

internal enum class FileSort { Name, Type, Size, Modified }
internal enum class Layout { Compact, Comfortable, Grid }
internal enum class Quality(val pixels: Int) { Off(0), Economy(64), Detail(160) }
internal data class ViewOptions(
    val sort: FileSort = FileSort.Name,
    val reverse: Boolean = false,
    val folders: Boolean = true,
    val hidden: Boolean = false,
    val layout: Layout = Layout.Compact,
    val quality: Quality = Quality.Economy,
    val level: Int = 6,
)

internal interface RowInfo {
    val name: String
    val directory: Boolean
    val size: Long?
    val modified: Long?
}

internal fun <T : RowInfo> order(rows: List<T>, query: String, options: ViewOptions, check: () -> Unit = {}): List<T> {
    var steps = 0
    fun checkpoint() { if (steps++ % 128 == 0) check() }
    val visible = rows.filter {
        checkpoint()
        (options.hidden || !it.name.startsWith('.')) && it.name.contains(query, ignoreCase = true)
    }
    return visible.sortedWith { a, b ->
        checkpoint()
        if (options.folders && a.directory != b.directory) return@sortedWith if (a.directory) -1 else 1
        val result = when (options.sort) {
            FileSort.Type -> a.name.substringAfterLast('.', "").compareTo(b.name.substringAfterLast('.', ""), true)
            FileSort.Size -> compareValues(a.size, b.size)
            FileSort.Modified -> compareValues(a.modified, b.modified)
            FileSort.Name -> 0
        }
        val value = if (result == 0) a.name.compareTo(b.name, true) else result
        if (options.reverse) -value else value
    }
}

internal fun verifyMove(copied: String, destination: () -> String, source: () -> String) {
    if (copied != destination() || copied != source()) throw IOException()
}

internal fun previewKey(uri: String, modified: Long?, size: Long?, pixels: Int): String? =
    if (modified == null || size == null || pixels == 0) null else "$pixels:$modified:$size:$uri"

internal class BatchFailure : IOException()

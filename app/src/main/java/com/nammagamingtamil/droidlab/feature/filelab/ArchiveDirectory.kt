package com.nammagamingtamil.droidlab.feature.filelab

/** A null entry represents an explicit or implied directory. */
internal data class ArchiveNode(val label: String, val path: String, val entry: ArchiveItem?) {
    fun select(selection: Set<String>, checked: Boolean): Set<String> {
        val name = entry?.name ?: return selection
        return if (checked) selection + name else selection - name
    }
}

internal fun archiveChildren(entries: List<ArchiveItem>, directory: String): List<ArchiveNode> {
    val prefix = if (directory.isEmpty()) "" else "$directory/"
    val children = linkedMapOf<String, ArchiveNode>()
    for (entry in entries) {
        val path = entry.name.removeSuffix("/")
        if (!path.startsWith(prefix) || path == directory) continue
        val relative = path.removePrefix(prefix)
        val label = relative.substringBefore('/')
        val folder = entry.directory || '/' in relative
        children.putIfAbsent(label, ArchiveNode(label, prefix + label, if (folder) null else entry))
    }
    return children.values.sortedWith(compareBy<ArchiveNode> { it.entry != null }.thenBy { nameKey(it.label) })
}

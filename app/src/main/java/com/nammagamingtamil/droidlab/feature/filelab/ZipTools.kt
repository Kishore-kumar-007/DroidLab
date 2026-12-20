package com.nammagamingtamil.droidlab.feature.filelab

import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

internal const val ZIP_ENTRY_LIMIT = 5_000
internal const val ZIP_INPUT_LIMIT = 512L * 1024 * 1024
internal const val ZIP_EXPANDED_LIMIT = 1024L * 1024 * 1024
internal const val ZIP_DEPTH_LIMIT = 32
internal const val ZIP_NODE_LIMIT = 10_000

internal fun archivePath(name: String): List<String> {
    if (name.length > 4096) throw InvalidArchive()
    val parts = name.removeSuffix("/").split('/')
    if (parts.size > ZIP_DEPTH_LIMIT || parts.any { !validName(it) }) throw InvalidArchive()
    return parts
}

internal data class ZipSource(val name: String, val open: (() -> InputStream)? = null)

internal fun checkedEntries(zip: ZipFile, maxEntries: Int = ZIP_ENTRY_LIMIT, maxBytes: Long = ZIP_EXPANDED_LIMIT, checkpoint: () -> Unit = {}): List<ZipEntry> {
    if (zip.size() > maxEntries) throw LimitExceeded()
    val entries = ArrayList<ZipEntry>(zip.size())
    val index = EntryIndex(maxBytes, maxEntries)
    val items = zip.entries()
    while (items.hasMoreElements()) {
        checkpoint()
        val entry = items.nextElement()
        if (entry.method != ZipEntry.STORED && entry.method != ZipEntry.DEFLATED) throw UnsupportedArchive()
        if (entry.crc < 0) throw InvalidArchive()
        index.add(ArchiveItem(entry.name, entry.size, entry.isDirectory))
        entries += entry
    }
    return entries
}

internal fun readEntry(zip: ZipFile, entry: ZipEntry, output: OutputStream, remaining: Long, progress: (Long) -> Unit): Long {
    val crc = CRC32()
    val checked = java.util.zip.CheckedOutputStream(output, crc)
    val count = zip.getInputStream(entry).use { pump(it, checked, minOf(entry.size, remaining), progress) }
    if (count != entry.size || crc.value != entry.crc) throw InvalidArchive()
    return count
}

internal fun writeZip(output: OutputStream, sources: List<ZipSource>, progress: (Long) -> Unit, level: Int) {
    require(level in 0..9)
    if (sources.size > ZIP_ENTRY_LIMIT) throw LimitExceeded()
    val seen = hashSetOf<List<String>>()
    var size = 0L
    val capped = object : OutputStream() {
        var written = 0L
        private fun record(count: Int) {
            if (count > ZIP_INPUT_LIMIT - written) throw LimitExceeded()
            written += count
        }
        override fun write(b: Int) { record(1); output.write(b) }
        override fun write(b: ByteArray, off: Int, len: Int) { record(len); output.write(b, off, len) }
        override fun flush() = output.flush()
        override fun close() = output.flush()
    }
    ZipOutputStream(capped.buffered()).use { zip ->
        zip.setLevel(level)
        for (source in sources) {
            progress(0)
            if (!seen.add(archivePath(source.name).map(::nameKey))) throw InvalidArchive()
            zip.putNextEntry(ZipEntry(source.name))
            source.open?.invoke()?.use { size += pump(it, zip, ZIP_EXPANDED_LIMIT - size, progress) }
            zip.closeEntry()
        }
    }
}

internal fun nativeLibraries(paths: Iterable<String>): Map<String, List<String>> = paths.mapNotNull {
    val parts = it.split('/')
    if (parts.size == 3 && parts[0] == "lib" && validName(parts[1]) &&
        validName(parts[2]) && parts[2].endsWith(".so")) parts[1] to parts[2] else null
}.groupBy({ it.first }, { it.second }).toSortedMap().mapValues { (_, names) -> names.distinct().sorted() }

internal fun backupNames(splits: List<String>): List<String> {
    if (splits.firstOrNull() != "base") throw InvalidName()
    val names = listOf("base.apk") + splits.drop(1).map { "split_$it.apk" }
    if (names.any { !validName(it) } || names.distinctBy(::nameKey).size != names.size) throw InvalidName()
    return names
}

internal fun writeZip(output: OutputStream, sources: List<ZipSource>, progress: (Long) -> Unit) =
    writeZip(output, sources, progress, 6)

package com.nammagamingtamil.droidlab.feature.filelab

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.zip.ZipFile

internal class UnsupportedArchive : IOException()
internal data class ArchiveItem(val name: String, val size: Long, val directory: Boolean)
internal fun interface ArchiveVisitor {
    /** The backend owns and closes each returned stream. Null skips the payload. */
    fun entry(item: ArchiveItem): OutputStream?
}

internal const val MIB = 1024L * 1024
internal const val PREVIEW_LIMIT = 32 * MIB
internal data class ArchiveLimits(val compressed: Long, val expanded: Long) {
    companion object {
        fun forOperation(large: Boolean, available: Long): ArchiveLimits {
            val cacheBudget = (available.coerceAtLeast(0) - 128 * MIB).coerceAtLeast(0)
            return ArchiveLimits(minOf(cacheBudget, if (large) 2048 * MIB else ZIP_INPUT_LIMIT),
                if (large) 4096 * MIB else ZIP_EXPANDED_LIMIT)
        }
    }
}

internal enum class ArchiveFormat { ZIP, RAR4, RAR5, TAR, TAR_GZ }

/** Indexes declared and implied directories before the first provider write. */
internal class EntryIndex(private val limit: Long, private val maxEntries: Int = ZIP_ENTRY_LIMIT) {
    private class Node(val spelling: String, val directory: Boolean) {
        var explicit = false
        val children = mutableMapOf<String, Node>()
    }

    private val root = Node("", true)
    private var nodes = 0
    private var count = 0
    private var bytes = 0L

    fun add(item: ArchiveItem) {
        if (++count > maxEntries) throw LimitExceeded()
        if (item.size < 0 || (item.directory && item.size != 0L) ||
            (!item.directory && item.name.endsWith('/'))) throw InvalidArchive()
        if (item.size > limit - bytes) throw LimitExceeded()
        bytes += item.size
        val parts = archivePath(item.name)
        var parent = root
        for ((index, name) in parts.withIndex()) {
            val dir = index < parts.lastIndex || item.directory
            parent = parent.children.getOrPut(nameKey(name)) {
                if (++nodes > ZIP_NODE_LIMIT) throw LimitExceeded()
                Node(name, dir)
            }
            if (parent.spelling != name || parent.directory != dir) throw InvalidArchive()
        }
        if (parent.explicit) throw InvalidArchive()
        parent.explicit = true
    }
}

internal interface ArchiveBackend {
    val formats: Set<ArchiveFormat>
    fun visit(file: File, limits: ArchiveLimits, visitor: ArchiveVisitor, progress: (Long) -> Unit)
}

private object ZipBackend : ArchiveBackend {
    override val formats = setOf(ArchiveFormat.ZIP)
    override fun visit(file: File, limits: ArchiveLimits, visitor: ArchiveVisitor, progress: (Long) -> Unit) {
        checkZipDirectory(file)
        ZipFile(file).use { zip ->
            val entries = checkedEntries(zip, maxBytes = limits.expanded, checkpoint = { progress(0) })
            for (entry in entries) {
                progress(0)
                visitor.entry(ArchiveItem(entry.name, entry.size, entry.isDirectory))?.use { out ->
                    readEntry(zip, entry, out, entry.size, progress)
                }
            }
        }
    }
}

private object LibarchiveBackend : ArchiveBackend {
    override val formats = setOf(ArchiveFormat.RAR4, ArchiveFormat.RAR5, ArchiveFormat.TAR, ArchiveFormat.TAR_GZ)
    override fun visit(file: File, limits: ArchiveLimits, visitor: ArchiveVisitor, progress: (Long) -> Unit) =
        NativeArchive.read(file, visitor, progress, limits.expanded)
}

internal class ArchiveReader(val file: File, val limits: ArchiveLimits) {
    val format = detectArchive(file)
    private val backend = listOf(ZipBackend, LibarchiveBackend).first { format in it.formats }
    fun visit(visitor: ArchiveVisitor, progress: (Long) -> Unit) {
        val index = EntryIndex(limits.expanded)
        backend.visit(file, limits, ArchiveVisitor { entry ->
            index.add(entry)
            visitor.entry(entry)
        }, progress)
    }

    fun list(progress: (Long) -> Unit): List<ArchiveItem> = buildList {
        visit(ArchiveVisitor { add(it); null }, progress)
    }
}

internal fun detectArchive(file: File): ArchiveFormat {
    if (file.length() < 2) throw InvalidArchive()
    val bytes = ByteArray(minOf(512L, file.length()).toInt())
    RandomAccessFile(file, "r").use { it.readFully(bytes) }
    fun starts(vararg magic: Int) = bytes.size >= magic.size && magic.indices.all { bytes[it].toInt() and 255 == magic[it] }
    return when {
        starts(80,75,3,4) || starts(80,75,5,6) -> ArchiveFormat.ZIP
        starts(82,97,114,33,26,7,0) -> ArchiveFormat.RAR4
        starts(82,97,114,33,26,7,1,0) -> ArchiveFormat.RAR5
        starts(31,139) -> ArchiveFormat.TAR_GZ
        bytes.size == 512 && (bytes.copyOfRange(257,262).contentEquals("ustar".toByteArray()) ||
            bytes.all { it == 0.toByte() }) -> ArchiveFormat.TAR
        else -> throw UnsupportedArchive()
    }
}

private fun ByteArray.u16(offset: Int) = (this[offset].toInt() and 255) or ((this[offset + 1].toInt() and 255) shl 8)
private fun ByteArray.u32(offset: Int) = u16(offset).toLong() or (u16(offset + 2).toLong() shl 16)

internal fun readZipCentralDirectoryHeader(file: File): Triple<Int, Long, Long> = RandomAccessFile(file, "r").use { input ->
    val tail = ByteArray(minOf(input.length(), 65557L).toInt())
    input.seek(input.length() - tail.size)
    input.readFully(tail)
    val end = (tail.size - 22 downTo 0).firstOrNull {
        tail.u32(it) == 0x06054b50L && it + 22 + tail.u16(it + 20) == tail.size
    } ?: throw InvalidArchive()
    val count = tail.u16(end + 10)
    val size = tail.u32(end + 12)
    val offset = tail.u32(end + 16)
    if (tail.u32(end + 4) != 0L || tail.u16(end + 8) != count) throw UnsupportedArchive()
    val startOfEnd = input.length() - tail.size + end
    if (offset + size != startOfEnd) throw InvalidArchive()
    Triple(count, size, startOfEnd)
}

/** Bound the central directory before ZipFile allocates it; inspect Unix entry types before writing. */
private fun checkZipDirectory(file: File) {
    val (count, size, startOfEnd) = readZipCentralDirectoryHeader(file)
    if (count > ZIP_ENTRY_LIMIT || size > 8 * MIB) throw LimitExceeded()
    val offset = startOfEnd - size
    RandomAccessFile(file, "r").use { input ->
        input.seek(offset)
        val fixed = ByteArray(46)
        repeat(count) {
            input.readFully(fixed)
            if (fixed.u32(0) != 0x02014b50L) throw InvalidArchive()
            val mode = fixed.u16(40) ushr 12
            if (fixed.u16(8) and 1 != 0 || mode !in listOf(0, 4, 8)) throw UnsupportedArchive()
            val next = input.filePointer + fixed.u16(28) + fixed.u16(30) + fixed.u16(32)
            if (next > startOfEnd) throw InvalidArchive()
            input.seek(next)
        }
        if (input.filePointer != startOfEnd) throw InvalidArchive()
    }
}

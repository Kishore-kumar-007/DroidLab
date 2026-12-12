package com.nammagamingtamil.droidlab.feature.filelab

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

internal object NativeArchive {
    init { System.loadLibrary("filelabarchive") }

    fun read(file: File, visitor: ArchiveVisitor, progress: (Long) -> Unit, expandedLimit: Long) {
        val format = detectArchive(file)
        if (format == ArchiveFormat.RAR4) checkRar4(file)
        if (format == ArchiveFormat.RAR5) checkRar5(file, progress)
        val kind = when (format) {
            ArchiveFormat.RAR4 -> 4
            ArchiveFormat.RAR5 -> 5
            ArchiveFormat.TAR -> 1
            ArchiveFormat.TAR_GZ -> 2
            else -> throw UnsupportedArchive()
        }
        val session = NativeReadSession(progress)
        val handle = session.open(file.absolutePath.toByteArray(StandardCharsets.UTF_8), expandedLimit, kind)
        try {
            val buffer = ByteArray(64 * 1024)
            var remaining = expandedLimit
            var count = 0
            while (true) {
                progress(0)
                val rawName = session.next(handle) ?: break
                if (++count > ZIP_ENTRY_LIMIT) throw LimitExceeded()
                val name = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(rawName)).toString()
                val size = session.size(handle)
                if (size < 0) throw InvalidArchive()
                if (size > remaining) throw LimitExceeded()
                remaining -= size
                val directory = session.directory(handle)
                if (directory && size != 0L) throw InvalidArchive()
                visitor.entry(ArchiveItem(name, size, directory))?.use { output ->
                    var written = 0L
                    while (true) {
                        progress(0)
                        val n = session.block(handle, buffer)
                        if (n == 0) break
                        if (n > size - written) throw InvalidArchive()
                        output.write(buffer, 0, n)
                        written += n
                        progress(n.toLong())
                    }
                    if (written != size) throw InvalidArchive()
                }
            }
        } finally {
            session.close(handle)
        }
    }

    private fun checkRar4(file: File) = RandomAccessFile(file, "r").use { input ->
        input.seek(9) // Signature and header CRC.
        if (input.readUnsignedByte() != 0x73) throw InvalidArchive()
        val flags = input.readUnsignedByte() or (input.readUnsignedByte() shl 8)
        if (flags and 0x89 != 0) throw UnsupportedArchive() // Volume, solid, encrypted headers.
    }

    // Libarchive may return EOF for a short header. Follow block lengths to require
    // a real end header at a block boundary. Libarchive still validates header CRCs and payloads.
    private fun checkRar5(file: File, progress: (Long) -> Unit) {
        RandomAccessFile(file, "r").use { input ->
            val length = input.length()
            input.seek(8)
            repeat(ZIP_NODE_LIMIT) { index ->
                progress(0)
                val start = input.filePointer
                if (length - start < 7) throw InvalidArchive()
                input.seek(start + 4) // Header CRC32.
                val headerSize = input.vint(length)
                val body = input.filePointer
                if (headerSize !in 2..minOf(2 * MIB, length - body)) throw InvalidArchive()
                val end = body + headerSize
                val type = input.vint(end)
                val flags = input.vint(end)
                if (flags and 0x18 != 0L || type == 4L) throw UnsupportedArchive()
                val extraSize = if (flags and 1L != 0L) input.vint(end) else 0L
                val dataSize = if (flags and 2L != 0L) input.vint(end) else 0L
                if (extraSize > end - input.filePointer || dataSize > length - end) throw InvalidArchive()
                val fieldsEnd = end - extraSize
                if (index == 0 && type != 1L) throw InvalidArchive()
                when (type) {
                    1L -> {
                        if (index != 0) throw InvalidArchive()
                        if (input.vint(fieldsEnd) and 7L != 0L) throw UnsupportedArchive()
                    }
                    5L -> {
                        if (dataSize != 0L) throw InvalidArchive()
                        if (input.vint(fieldsEnd) and 1L != 0L) throw UnsupportedArchive()
                        return
                    }
                }
                input.seek(end + dataSize)
            }
            throw LimitExceeded()
        }
    }

    private fun RandomAccessFile.vint(end: Long): Long {
        var value = 0L
        for (shift in 0..56 step 7) {
            if (filePointer >= end) throw InvalidArchive()
            val b = readUnsignedByte()
            value = value or ((b and 127).toLong() shl shift)
            if (b < 128) return value
        }
        throw InvalidArchive()
    }
}

// Called synchronously from one I/O thread per operation. Keep JNI entry points unmangled.
private class NativeReadSession(private val progress: (Long) -> Unit) {
    fun checkpoint() = progress(0)
    external fun open(path: ByteArray, expanded: Long, kind: Int): Long
    external fun next(reader: Long): ByteArray?
    external fun size(reader: Long): Long
    external fun directory(reader: Long): Boolean
    external fun block(reader: Long, bytes: ByteArray): Int
    external fun close(reader: Long)
}

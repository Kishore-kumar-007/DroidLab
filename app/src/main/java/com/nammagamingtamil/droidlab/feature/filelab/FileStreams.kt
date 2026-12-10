package com.nammagamingtamil.droidlab.feature.filelab

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Locale

internal class LimitExceeded : IOException()
internal class InvalidArchive : IOException()
internal class InvalidName : IOException()
internal class NameTaken : IOException()
internal class PartialOutput : IOException()
internal class MoveUnsupported : IOException()

internal fun nameKey(name: String): String = name.lowercase(Locale.ROOT)

internal fun validName(name: String): Boolean =
    name.isNotBlank() && name != "." && name != ".." && name.length <= 255 &&
        name.none { it == '/' || it == '\\' || it == ':' || it.isISOControl() }

internal fun freeName(name: String, existing: Set<String>): String {
    if (!validName(name)) throw InvalidName()
    val used = existing.mapTo(hashSetOf(), ::nameKey)
    if (nameKey(name) !in used) return name
    val dot = name.lastIndexOf('.').takeIf { it > 0 && name.length - it <= 32 } ?: name.length
    val extension = name.substring(dot)
    for (number in 1..10_000) {
        val suffix = " ($number)$extension"
        val candidate = name.substring(0, dot).take(255 - suffix.length) + suffix
        if (nameKey(candidate) !in used) return candidate
    }
    throw NameTaken()
}

internal fun pump(input: InputStream, output: OutputStream, limit: Long = Long.MAX_VALUE, progress: (Long) -> Unit): Long {
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    progress(0)
    while (true) {
        val count = input.read(buffer)
        progress(0)
        if (count < 0) return total
        if (count > limit - total) throw LimitExceeded()
        output.write(buffer, 0, count)
        total += count
        progress(count.toLong())
    }
}

internal fun ByteArray.hex(): String = joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 0xff) }

internal fun hash(input: InputStream, progress: (Long) -> Unit): String {
    val digest = MessageDigest.getInstance("SHA-256")
    input.use {
        pump(it, object : OutputStream() {
            override fun write(b: Int) = digest.update(b.toByte())
            override fun write(b: ByteArray, off: Int, len: Int) = digest.update(b, off, len)
        }, progress = progress)
    }
    return digest.digest().hex()
}

internal inline fun <T> cleanOnFailure(clean: () -> Unit, action: () -> T): T {
    try {
        return action()
    } catch (failure: Exception) {
        try {
            clean()
        } catch (cleanup: Exception) {
            throw PartialOutput().apply { addSuppressed(failure); addSuppressed(cleanup) }
        }
        throw failure
    }
}

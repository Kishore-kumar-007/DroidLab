package com.nammagamingtamil.droidlab.feature.filelab

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.security.DigestOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.CancellationException

private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).hex()

fun main(args: Array<String>) {
    val fixtures = File(args.single())
    val regular = ArchiveLimits(32 * MIB, 64 * MIB)
    fun read(name: String, limits: ArchiveLimits = regular) = ArchiveReader(File(fixtures, name), limits)
    fun extract(name: String, expected: Map<String, ByteArray>, only: Set<String>? = null) {
        val reader = read(name)
        val names = reader.list {}.filterNot { it.directory }.map { it.name }
        check(names.toSet() == expected.keys) { "unexpected index for $name: $names" }
        val out = mutableMapOf<String, ByteArrayOutputStream>()
        reader.visit(ArchiveVisitor { item ->
            if (item.directory || (only != null && item.name !in only)) null
            else ByteArrayOutputStream().also { out[item.name] = it }
        }) {}
        val selected = expected.filterKeys { only == null || it in only }
        check(out.keys == selected.keys)
        for ((path, bytes) in selected) check(digest(out.getValue(path).toByteArray()) == digest(bytes))
        println("PASS $name: ${names.size} files listed, ${selected.size} extracted with matching SHA-256")
    }

    fun reject(name: String, limits: ArchiveLimits = regular) {
        val result = runCatching {
            read(name, limits).visit(ArchiveVisitor { ByteArrayOutputStream() }) {}
        }
        check(result.exceptionOrNull() is IOException) { "unexpected result for $name: $result" }
        println("PASS $name: rejected (${result.exceptionOrNull()!!.javaClass.simpleName})")
    }

    val rar4 = mapOf("test.txt" to "test text document\r\n".toByteArray())
    val generated = ByteBuffer.allocate(1200).order(ByteOrder.LITTLE_ENDIAN)
    for (k in 1..300) generated.putInt(maxOf(0, k*k - 3*k + 1))
    extract("rar4.rar", rar4)
    extract("rar5.rar", mapOf("test.bin" to generated.array()))
    val multi = (1..4).associate { index ->
        val b = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
        for (k in 1..1024) b.putInt(maxOf(0, k*k - 3*k + index + 1))
        "test$index.bin" to b.array()
    }
    extract("multi.rar", multi, setOf("test2.bin"))
    val tar = mapOf("nested/é.txt" to "synthetic".toByteArray(), "empty" to byteArrayOf())
    extract("plain.tar", tar)
    extract("packed.tar.gz", tar, setOf("empty"))
    check(read("plain.tar").list {}.any { it.directory && it.name.trimEnd('/') == "dir" })
    reject("rar4-compressed-incomplete.rar")
    reject("rar5-incomplete.rar")
    reject("packed-truncated.tar.gz")
    reject("wrapped-rar.gz")
    reject("linked.tar")
    reject("encrypted.rar")
    reject("solid.rar")
    reject("volume.rar")
    reject("rar5.rar", ArchiveLimits(32 * MIB, 8))
    var calls = 0
    val cancelled = runCatching {
        read("multi.rar").visit(ArchiveVisitor { ByteArrayOutputStream() }) {
            if (++calls > 3) throw CancellationException()
        }
    }
    check(cancelled.exceptionOrNull() is CancellationException)
    println("PASS decoder cancellation")

    val androidFixtures = File("app/src/androidTest/assets/filelab")
    val descriptions = File(androidFixtures, "expected.tsv").readLines().map { it.split('\t') }
    for ((archive, rows) in descriptions.groupBy { it[0] }) {
        val expected = rows.associate { it[1].trimEnd('/') to it[2] }
        val observed = mutableMapOf<String, String>()
        val reader = ArchiveReader(File(androidFixtures, archive), regular)
        reader.visit(ArchiveVisitor { item ->
            val name = item.name.trimEnd('/')
            if (item.directory) {
                observed[name] = ""
                null
            } else {
                val digest = MessageDigest.getInstance("SHA-256")
                object : DigestOutputStream(OutputStream.nullOutputStream(), digest) {
                    override fun close() {
                        super.close()
                        observed[name] = digest.digest().hex()
                    }
                }
            }
        }) {}
        check(expected == observed) { "Android fixture mismatch for $archive" }
        println("PASS Android fixture $archive: all ${rows.size} entries and SHA-256 values verified")
    }
}

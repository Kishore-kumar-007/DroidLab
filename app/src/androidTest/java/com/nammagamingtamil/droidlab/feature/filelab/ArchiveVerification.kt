package com.nammagamingtamil.droidlab.feature.filelab

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.provider.DocumentsContract.Document
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Runs only inside an explicitly named synthetic SAF grant, using a fresh child folder per run. */
class ArchiveVerification : Instrumentation() {
    private lateinit var folderName: String
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        folderName = arguments?.getString("fixtureFolder").orEmpty()
        start()
    }

    override fun onStart() {
        val report = StringBuilder()
        try {
            require(folderName.matches(Regex("DroidLab-Synthetic-[A-Za-z0-9-]+")))
            val docs = Documents(targetContext)
            val grant = docs.locations(writable = true).single {
                android.provider.DocumentsContract.getTreeDocumentId(it).substringAfterLast('/') == folderName
            }
            val root = docs.create(docs.root(grant), "ArchiveVerification-" + UUID.randomUUID(), Document.MIME_TYPE_DIR)
            fun runCase(name: String, work: () -> Unit) {
                work()
                report.appendLine("PASS $name")
                sendStatus(1, Bundle().apply { putString("case", name) })
            }
            fun entries(dir: Doc, prefix: String = ""): Map<String, String> = buildMap {
                for (doc in docs.children(dir)) {
                    val path = prefix + doc.name
                    if (doc.directory) {
                        put("$path/", "")
                        putAll(entries(doc, "$path/"))
                    } else put(path, hash(docs.input(doc.uri)) {})
                }
            }
            fun write(name: String, bytes: ByteArray) =
                docs.write(root, name, "application/octet-stream") { it.write(bytes) }
            fun verify(name: String, source: Doc, expected: Map<String, String>) {
                val listing = docs.archiveEntries(source.uri, {})
                check(listing.filterNot { it.directory }.map { it.name }.toSet() ==
                    expected.keys.filterNot { it.endsWith("/") }.toSet())
                docs.testArchive(source.uri, {})
                check(entries(docs.extract(source.uri, root, null, {})) == expected)
                val leaf = expected.keys.first { !it.endsWith("/") }
                val result = entries(docs.extract(source.uri, root, setOf(leaf), {}))
                check(result.filterKeys { !it.endsWith("/") } == mapOf(leaf to expected.getValue(leaf)))
                report.appendLine("Verified all and selected $name payloads against reference hashes")
            }
            val hashes = context.assets.open("filelab/expected.tsv").bufferedReader().useLines { lines ->
                lines.filterNot { it.startsWith("#") || it.isBlank() }.map {
                    it.split('\t', limit = 3)
                }.groupBy({ it[0] }, { it[1] to it[2].ifEmpty { "" } })
            }
            for ((name, items) in hashes) runCase(name) {
                val source = context.assets.open("filelab/$name").use { asset ->
                    docs.write(root, name, "application/octet-stream") { asset.copyTo(it) }
                }
                verify(name, source, items.toMap())
            }
            fun zip(path: String, payload: ByteArray): ByteArray = ByteArrayOutputStream().use { bytes ->
                ZipOutputStream(bytes).use { zip ->
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(payload)
                    zip.closeEntry()
                }
                bytes.toByteArray()
            }
            runCase("ZIP Unicode, collision, preview and cancellation rollback") {
                val data = ByteArray(4 * 1024 * 1024) { 'x'.code.toByte() }
                val leaf = "café.txt"
                val source = write("collision.zip", zip(leaf, data))
                val sentinel = write(leaf, "original".toByteArray())
                docs.extract(source.uri, root, null, {}, here = true)
                check(docs.input(sentinel.uri).bufferedReader().use { it.readText() } == "original")
                val digest = MessageDigest.getInstance("SHA-256").digest(data).hex()
                check(hash(docs.input(docs.children(root).single { it.name == "café (1).txt" }.uri)) {} == digest)
                val preview = docs.previewEntry(source.uri, leaf, {})
                check(preview.uri.scheme == "content" && hash(docs.input(preview.uri)) {} == digest)
                val before = docs.children(root).map { it.uri }.toSet()
                var bytes = 0L
                try {
                    docs.extract(source.uri, root, null, { bytes += it; if (bytes > 1024 * 1024) throw CancellationException() })
                    error("Cancellation did not propagate")
                } catch (_: CancellationException) { }
                check(docs.children(root).map { it.uri }.toSet() == before)
            }
            runCase("Invalid path and corrupt input") {
                fun interruptedCopy(fixture: String): ByteArray =
                    context.assets.open("filelab/$fixture").use { it.readBytes() }.let { it.copyOf(it.size / 2) }
                val invalid = listOf(
                    "path.zip" to zip("../outside.txt", byteArrayOf(1)),
                    "corrupt.zip" to zip("item", byteArrayOf(2)).copyOf(18),
                    "incomplete-rar4.rar" to interruptedCopy("rar4-compressed.rar"),
                    "incomplete-rar5.rar" to interruptedCopy("rar5.rar"),
                )
                for ((name, bytes) in invalid) {
                    val source = write(name, bytes)
                    val before = docs.children(root).map { it.uri }.toSet()
                    try {
                        docs.extract(source.uri, root, null, {})
                        error("Invalid fixture accepted")
                    } catch (_: IOException) { }
                    check(docs.children(root).map { it.uri }.toSet() == before)
                }
            }
            finish(Activity.RESULT_OK, Bundle().apply { putString("stream", report.toString()) })
        } catch (e: Throwable) {
            report.appendLine("FAIL ${e.javaClass.simpleName} at ${e.stackTrace.firstOrNull()}")
            finish(Activity.RESULT_CANCELED, Bundle().apply { putString("stream", report.toString()) })
        }
    }
}

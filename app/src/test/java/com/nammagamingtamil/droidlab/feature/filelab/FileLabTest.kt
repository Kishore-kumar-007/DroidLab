package com.nammagamingtamil.droidlab.feature.filelab

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FileLabTest {
    @Test fun sha256AndProgress() {
        var bytes = 0L
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash("abc".byteInputStream()) { bytes += it })
        assertEquals(3L, bytes)
    }

    @Test fun collisionsPreserveExtensionAndIgnoreCase() {
        assertEquals("Notes (2).ZIP", freeName("Notes.ZIP", setOf("notes.zip", "NOTES (1).ZIP")))
        assertEquals("Example (1).zip", freeName("Example.zip", setOf("Example.zip")))
    }

    @Test fun rejectsUnsafeArchivePaths() {
        listOf("../bad", "a/../../bad", "/bad", "C:/bad", "a\\bad", "a//b", "./a", "x\u0000y").forEach {
            assertThrows(IOException::class.java) { archivePath(it) }
        }
        assertEquals(listOf("a", "b"), archivePath("a/b/"))
    }

    @Test fun enforcesStreamLimitsAndPropagatesWriteErrors() {
        assertThrows(IOException::class.java) { pump(ByteArray(8).inputStream(), ByteArrayOutputStream(), 7) {} }
        val broken = object : java.io.OutputStream() {
            override fun write(b: Int) { throw IOException("no space") }
        }
        assertEquals("no space", assertThrows(IOException::class.java) { pump(byteArrayOf(2).inputStream(), broken) {} }.message)
    }

    @Test fun zipRoundTripAndArchiveLimits() {
        val file = Files.createTempFile("filelab", ".zip").toFile()
        try {
            file.outputStream().use { writeZip(it, listOf(ZipSource("dir/one.txt") { "one".byteInputStream() }, ZipSource("empty/")), {}) }
            ZipFile(file).use { zip ->
                val entries = checkedEntries(zip)
                assertEquals(listOf("dir/one.txt", "empty/"), entries.map { it.name })
                val result = ByteArrayOutputStream()
                readEntry(zip, entries.first(), result, 3) {}
                assertEquals("one", result.toString("UTF-8"))
                assertThrows(IOException::class.java) { checkedEntries(zip, maxEntries = 1) }
                assertThrows(IOException::class.java) { checkedEntries(zip, maxBytes = 2) }
            }
        } finally { file.delete() }
    }

    @Test fun rejectsFileDirectoryConflictsAndImplicitFolderExcess() {
        val file = Files.createTempFile("filelab-invalid", ".zip").toFile()
        try {
            fun zip(names: List<String>) {
                java.util.zip.ZipOutputStream(file.outputStream()).use { output ->
                    names.forEach { name ->
                        output.putNextEntry(java.util.zip.ZipEntry(name))
                        output.closeEntry()
                    }
                }
            }
            for (names in listOf(listOf("a", "a/b"), listOf("Dir/a", "dir/b"))) {
                zip(names)
                ZipFile(file).use { archive ->
                    assertThrows(InvalidArchive::class.java) { checkedEntries(archive) }
                }
            }
            zip((1..400).map { index -> (listOf("root$index") + List(30) { "dir$it" } + "file").joinToString("/") })
            ZipFile(file).use { archive ->
                assertThrows(LimitExceeded::class.java) { checkedEntries(archive) }
            }
        } finally { file.delete() }
    }

    @Test fun honorsCancellationAtEof() {
        val input = object : java.io.InputStream() {
            var finished = false
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                finished = true
                return -1
            }
        }
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            pump(input, ByteArrayOutputStream()) {
                if (input.finished) throw java.util.concurrent.CancellationException()
            }
        }
    }

    @Test fun apkNativeMetadataAndBackupNames() {
        assertEquals(mapOf("arm64-v8a" to listOf("libsample.so")), nativeLibraries(listOf("classes.dex", "lib/arm64-v8a/libsample.so", "lib/x86/")))
        assertEquals(listOf("base.apk", "split_config.en.apk"), backupNames(listOf("base", "config.en")))
        assertThrows(IOException::class.java) { backupNames(listOf("base", "../bad")) }
    }

    @Test fun failedAndCancelledOutputsAreCleanedUp() {
        var removed = 0
        assertThrows(IOException::class.java) { cleanOnFailure({ removed++ }) { throw IOException("provider") } }
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            cleanOnFailure({ removed++ }) { throw java.util.concurrent.CancellationException() }
        }
        assertEquals(2, removed)
    }

    @Test fun taskRunnerAllowsChainedOperationFromResultCallback() = runBlocking {
        val runner = FileTaskRunner(this, Dispatchers.Unconfined)
        val states = mutableListOf<FileTaskState>()
        val secondDone = CompletableDeferred<String>()
        assertTrue(runner.run(
            work = { "first" },
            onState = { states += it },
            result = { first ->
                assertFalse(states.last().busy)
                assertTrue(runner.run(
                    work = { "$first->second" },
                    onState = { states += it },
                    result = { secondDone.complete(it) },
                ))
            },
        ))
        assertEquals("first->second", secondDone.await())
        assertFalse(states.last().busy)
    }

    @Test fun writeZipDoesNotCloseCallerOwnedOutputStreamTwice() {
        var closes = 0
        val delegate = ByteArrayOutputStream()
        val strictSingleClose = object : java.io.OutputStream() {
            override fun write(b: Int) = delegate.write(b)
            override fun write(b: ByteArray, off: Int, len: Int) = delegate.write(b, off, len)
            override fun flush() = delegate.flush()
            override fun close() {
                closes++
                if (closes > 1) throw IOException("double close")
                delegate.close()
            }
        }
        strictSingleClose.use { out ->
            writeZip(out, listOf(ZipSource("hello.txt") { java.io.ByteArrayInputStream("hi".toByteArray()) })) {}
        }
        assertEquals(1, closes)
    }

    @Test fun createdDocumentValidationDeletesOnlyNewOrphanAndRespectsExportLimit() {
        var deletedNew = 0
        assertThrows(PartialOutput::class.java) {
            verifyAndValidateCreatedDoc<String>(
                returnedAuthority = "auth",
                returnedId = "new-doc",
                folderAuthority = "auth",
                folderIdentity = "auth" to "folder",
                siblingIdentities = setOf("auth" to "existing"),
                findChild = { null },
                deleteCreated = { deletedNew++ },
                validateCreated = {},
            )
        }
        assertEquals(1, deletedNew)

        // Never delete when returned identity collides with parent folder or existing sibling.
        var deletedExisting = 0
        assertThrows(PartialOutput::class.java) {
            verifyAndValidateCreatedDoc<String>(
                returnedAuthority = "auth",
                returnedId = "existing",
                folderAuthority = "auth",
                folderIdentity = "auth" to "folder",
                siblingIdentities = setOf("auth" to "existing"),
                findChild = { "existing" },
                deleteCreated = { deletedExisting++ },
                validateCreated = {},
            )
        }
        assertEquals(0, deletedExisting)

        // Oversized base APK export stream aborts cleanly with LimitExceeded.
        assertTrue(APK_EXPORT_LIMIT >= 128L * 1024 * 1024)
        assertThrows(LimitExceeded::class.java) {
            pump(java.io.ByteArrayInputStream(ByteArray(32)), ByteArrayOutputStream(), limit = 16L) {}
        }
    }

    @Test fun apkCentralDirectoryBoundsAreCheckedBeforeZipFileAllocation() {
        val tempFile = java.nio.file.Files.createTempFile("bounded_apk", ".apk").toFile()
        try {
            // Craft minimal valid EOCD reporting > 16 MiB central directory size (should fail header check before ZipFile).
            val fakeEocd = ByteArray(22).apply {
                this[0] = 0x50; this[1] = 0x4b; this[2] = 0x05; this[3] = 0x06
                // totalEntries = 10
                this[10] = 10; this[11] = 0
                // centralDirSize = 32 MiB (0x02000000 little-endian)
                this[12] = 0; this[13] = 0; this[14] = 0; this[15] = 0x02
            }
            tempFile.writeBytes(fakeEocd)
            assertNull(readBoundedApkLibraries(tempFile) {})

            // Valid tiny APK ZIP containing lib/arm64-v8a/libtest.so reads cleanly within bounds.
            java.util.zip.ZipOutputStream(tempFile.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("lib/arm64-v8a/libtest.so"))
                zip.write(byteArrayOf(1, 2, 3, 4))
                zip.closeEntry()
            }
            assertEquals(mapOf("arm64-v8a" to listOf("libtest.so")), readBoundedApkLibraries(tempFile) {})
        } finally {
            tempFile.delete()
        }
    }
}

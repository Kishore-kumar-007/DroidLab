package com.nammagamingtamil.droidlab.feature.filelab

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class ArchiveBackendTest {
    @Test fun compressedBudgetRetainsFreeSpaceAndRequiresLargeOptIn() {
        assertEquals(0, ArchiveLimits.forOperation(true, 64 * MIB).compressed)
        assertEquals(200 * MIB, ArchiveLimits.forOperation(true, 328 * MIB).compressed)
        assertEquals(512 * MIB, ArchiveLimits.forOperation(false, Long.MAX_VALUE).compressed)
        val large = ArchiveLimits.forOperation(true, Long.MAX_VALUE)
        assertEquals(2 * 1024 * MIB, large.compressed)
        assertEquals(4 * 1024 * MIB, large.expanded)
    }

    @Test fun metadataIndexRejectsAmbiguityTraversalAndOverflowBeforeWriting() {
        val index = EntryIndex(Long.MAX_VALUE)
        index.add(ArchiveItem("nested/item", Long.MAX_VALUE, false))
        assertThrows(LimitExceeded::class.java) { index.add(ArchiveItem("other", 1, false)) }
        assertThrows(InvalidArchive::class.java) { index.add(ArchiveItem("NESTED/more", 0, false)) }
        assertThrows(InvalidArchive::class.java) { index.add(ArchiveItem("../file", 0, false)) }
        assertThrows(InvalidArchive::class.java) { index.add(ArchiveItem("/file", 0, false)) }
        assertThrows(InvalidArchive::class.java) { index.add(ArchiveItem("nested", 0, false)) }
    }

    @Test fun zipBackendUsesSignatureAndSelectsOnlyRequestedPayload() {
        val file = File.createTempFile("filelab", ".rar")
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                for (name in listOf("folder/", "folder/café.txt", "empty.txt")) {
                    zip.putNextEntry(ZipEntry(name))
                    if (name.endsWith("café.txt")) zip.write("hello".toByteArray())
                    zip.closeEntry()
                }
            }
            val reader = ArchiveReader(file, ArchiveLimits(1024 * MIB, 1024))
            assertEquals(ArchiveFormat.ZIP, reader.format)
            assertEquals(3, reader.list {}.size)
            val bytes = ByteArrayOutputStream()
            reader.visit(ArchiveVisitor { if (it.name == "folder/café.txt") bytes else null }) {}
            assertEquals("hello", bytes.toString("UTF-8"))
            val signed = file.readBytes()
            val central = (0..signed.size - 4).first { signed[it] == 80.toByte() && signed[it+1] == 75.toByte() &&
                signed[it+2] == 1.toByte() && signed[it+3] == 2.toByte() }
            signed[central + 41] = 0xA0.toByte() // Unix symbolic link type.
            file.writeBytes(signed)
            assertThrows(UnsupportedArchive::class.java) { reader.list {} }
        } finally { file.delete() }
    }

    @Test fun detectsRarGenerationsAndRejectsUnknownData() {
        val file = File.createTempFile("filelab", ".bin")
        try {
            file.writeBytes(byteArrayOf(82,97,114,33,26,7,0))
            assertEquals(ArchiveFormat.RAR4, detectArchive(file))
            file.writeBytes(byteArrayOf(82,97,114,33,26,7,1,0))
            assertEquals(ArchiveFormat.RAR5, detectArchive(file))
            file.writeText("unknown")
            assertThrows(UnsupportedArchive::class.java) { detectArchive(file) }
        } finally { file.delete() }
    }
}

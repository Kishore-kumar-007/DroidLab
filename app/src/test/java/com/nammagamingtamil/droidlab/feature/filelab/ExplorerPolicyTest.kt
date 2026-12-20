package com.nammagamingtamil.droidlab.feature.filelab

import org.junit.Assert.*
import org.junit.Test
import java.io.*
import java.util.concurrent.CancellationException

class ExplorerPolicyTest {
    private data class EntryKey(override val name:String, override val directory:Boolean,
        override val size:Long?, override val modified:Long?, val flags:Int):RowInfo

    @Test fun missingMetadataCannotReuseCache() {
        assertNull(previewKey("a",null,50,64))
        assertNotEquals(previewKey("a",2,50,64), previewKey("a",3,50,64))
        assertNull(previewKey("a",2,50,0))
    }
    private val rows = listOf("a.txt", "folder", ".dot", "Z.apk").mapIndexed { i, name ->
        EntryKey(name, i == 1, i.toLong(), 4L-i, 0)
    }

    @Test fun foldersStayFirstWhenReversing() {
        assertEquals(listOf("folder","Z.apk","a.txt"), order(rows, "", ViewOptions(reverse=true)).map { it.name })
    }
    @Test fun filtersAndTypes() {
        assertEquals(listOf("Z.apk","a.txt"), order(rows, ".", ViewOptions(sort=FileSort.Type)).map { it.name })
        assertEquals(".dot", order(rows, "DOT", ViewOptions(hidden=true)).single().name)
    }
    @Test fun sizesAndDates() {
        assertEquals("a.txt", order(rows,"", ViewOptions(sort=FileSort.Size, folders=false)).first().name)
        assertEquals("Z.apk", order(rows,"", ViewOptions(sort=FileSort.Modified, folders=false)).first().name)
    }
    @Test fun largeSearchCanStop() {
        val many = List(20000) { rows[it % rows.size] }
        var checks = 0
        assertThrows(CancellationException::class.java) {
            order(many,"",ViewOptions()) { if (++checks == 5) throw CancellationException() }
        }
        val start = System.nanoTime()
        assertEquals(15000, order(many,"",ViewOptions()).size)
        println("20k synthetic sort ns = " + (System.nanoTime() - start))
    }
    @Test fun verifiedMoveRejectsTruncationAndChangedSource() {
        fun check(a:String,b:String,c:String) = verifyMove(a, {b}, {c})
        assertThrows(IOException::class.java) { check("a","b","a") }
        assertThrows(IOException::class.java) { check("a","a","b") }
        check("a","a","a")
    }

    @Test fun compressionLevelsPreserveBytes() {
        val data = ByteArray(32768) { (it % 73).toByte() }
        for (level in listOf(1,6,9)) {
            val bytes = ByteArrayOutputStream()
            writeZip(bytes,listOf(ZipSource("folder/data.bin") { data.inputStream() }),{},level)
            java.util.zip.ZipInputStream(bytes.toByteArray().inputStream()).use {
                assertEquals("folder/data.bin",it.nextEntry.name)
                assertArrayEquals(data,it.readBytes())
            }
        }
        assertThrows(IllegalArgumentException::class.java) { writeZip(ByteArrayOutputStream(),emptyList(),{},10) }
    }

    @Test fun failedReadbackStopsBeforeSourceCheck() {
        var called = false
        assertThrows(IOException::class.java) {
            verifyMove("original", { throw IOException() }, { called=true; "original" })
        }
        assertFalse(called)
    }
}

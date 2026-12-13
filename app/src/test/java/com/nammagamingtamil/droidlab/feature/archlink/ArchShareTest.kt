package com.nammagamingtamil.droidlab.feature.archlink

import org.junit.Assert.*
import org.junit.Test

class ArchShareTest {
    @Test fun sendsOnlyValidatedTextAndWebUrls() {
        assertEquals(mapOf("text" to "hello\nworld"), ArchShare.packet("hello\nworld")?.body)
        assertEquals(mapOf("url" to "https://example.org/a"), ArchShare.packet("https://example.org/a")?.body)
        assertNull(ArchShare.packet("x".repeat(4097)))
        assertNull(ArchShare.packet("a\u0000b"))
    }

    @Test fun rejectsFilesAndUnsafeIncomingUrls() {
        assertNull(ArchShare.read(ArchPacket(ArchShare.TYPE, mapOf("url" to "file:///data/test"))))
        assertNull(ArchShare.read(ArchPacket(ArchShare.TYPE, mapOf("filename" to "test", "text" to "hi"))))
        assertEquals("hi", ArchShare.read(ArchPacket(ArchShare.TYPE, mapOf("text" to "hi"))))
    }

    @Test fun seeksOnlyWithinAnAdvertisedMediaTimeline() {
        val player = ArchMediaPlayer("fixture", position = 200L, length = 4000L, canSeek = true)
        assertEquals(0L, ArchMedia.seek(player, -1000L)?.body?.get("SetPosition"))
        assertEquals(4000L, ArchMedia.seek(player, 10_000L)?.body?.get("SetPosition"))
        assertNull(ArchMedia.seek(player.copy(canSeek = false), 1000L))
    }
}

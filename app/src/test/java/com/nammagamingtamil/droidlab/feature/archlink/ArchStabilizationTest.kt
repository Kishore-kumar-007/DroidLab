package com.nammagamingtamil.droidlab.feature.archlink

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class ArchStabilizationTest {
    @Test fun fileOfferRoundTripsAndRejectsUnsafeMetadata() {
        val packet = ArchFileWire.header("மாதிரி.txt", 42, 1739, 2, 99)
        val decoded = ArchPacket.decode(packet.encode())!!
        assertEquals(ArchFileOffer("மாதிரி.txt", 42, 1739), ArchFileWire.read(decoded))
        assertEquals(ArchFileOffer("empty", 0, null),
            ArchFileWire.read(ArchFileWire.header("empty", 0, null, 1, 0)))
        assertNull(ArchFileWire.read(packet.copy(body = mapOf("filename" to "../file"))))
        assertNull(ArchFileWire.read(packet.copy(payloadTransferInfo = mapOf("port" to 80))))
    }

    @Test fun payloadRequiresExactSize() {
        val bytes = byteArrayOf(1, 2, 3)
        val destination = ByteArrayOutputStream()
        ArchFileWire.copy(ByteArrayInputStream(bytes), destination, 3) {}
        assertArrayEquals(bytes, destination.toByteArray())
        for (size in listOf(2L, 4L)) {
            assertThrows(IOException::class.java) {
                ArchFileWire.copy(ByteArrayInputStream(bytes), ByteArrayOutputStream(), size) {}
            }
        }
    }

    @Test fun systemVolumeUsesReportedDefaultAndNativeUnits() {
        val a = mapOf("name" to "virtual", "description" to "Effects", "volume" to 32768,
            "maxVolume" to 65536, "muted" to true, "enabled" to true)
        val b = a + mapOf("name" to "physical", "enabled" to false)
        val sinks = ArchSystemVolume.update(emptyList(),
            ArchPacket(ArchSystemVolume.IN, mapOf("sinkList" to listOf(a, b))))
        assertEquals("virtual", sinks.single { it.default }.name)
        val switched = ArchSystemVolume.update(sinks,
            ArchPacket(ArchSystemVolume.IN, mapOf("name" to "physical", "enabled" to true)))
        val default = switched.single { it.default }
        assertEquals("physical", default.name)
        assertEquals(32768L, ArchSystemVolume.volume(default, 50).body["volume"])
        assertEquals(false, ArchSystemVolume.mute(default).body["muted"])
        assertTrue(ArchSystemVolume.update(switched,
            ArchPacket(ArchSystemVolume.IN, mapOf("sinkList" to emptyList<Any>()))).isEmpty())
    }

    @Test fun replacingPeerCancelsPreviousTransferAndClearsQueue() {
        var cancelled = 0
        var closed = 0
        val queue = ArrayDeque<String>().apply { addLast("pending.bin") }
        ArchPeerSlot.replace(
            cancelTransfer = { cancelled++ },
            clearQueue = { queue.clear() },
            closePeer = { closed++ },
        )
        assertEquals(1, cancelled)
        assertTrue(queue.isEmpty())
        assertEquals(1, closed)
    }

    @Test fun pingNoticeDoesNotPopulateErrorState() {
        val state = ArchViewState().withPingNotice(123)
        assertEquals(123, state.notice)
        assertNull(state.error)
    }
}

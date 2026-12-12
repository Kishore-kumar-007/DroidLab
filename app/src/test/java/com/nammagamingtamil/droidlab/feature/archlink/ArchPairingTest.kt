package com.nammagamingtamil.droidlab.feature.archlink

import org.junit.Assert.*
import org.junit.Test

class ArchPairingTest {
    private val now = 1_700_000_000L
    private val local = byteArrayOf(1, 2)
    private val peer = byteArrayOf(0xff.toByte(), 4)
    private val code = "AD2AC8EA"

    @Test fun kdeV8CodeOrdersUnsignedKeysAndAppendsUnixSeconds() {
        assertEquals(code, archVerificationCode(local, peer, now))
        assertEquals(code, archVerificationCode(peer, local, now))
    }

    @Test fun outgoingRequiresCodeAsWellAsTimestampFreePeerAccept() {
        val pairing = ArchPairing()
        assertEquals(now, pairing.request(now)?.body?.get("timestamp"))
        assertEquals(ArchPairEvent.None, pairing.receive(ArchPacket("kdeconnect.pair", mapOf("pair" to true)), now, false))
        assertNotNull(pairing.pending)
        assertEquals(ArchPairEvent.None, pairing.confirm("00000000", local, peer, now))
        assertEquals(ArchPairEvent.Trust(null), pairing.confirm(code, local, peer, now))
        assertNull(pairing.pending)
    }

    @Test fun aSecondPairRequestCannotBeTreatedAsPeerAccept() {
        val pairing = ArchPairing()
        pairing.request(now)
        assertEquals(ArchPairEvent.None, pairing.confirm(code, local, peer, now))
        val parallelRequest = pairSignal(true, now)
        assertEquals(ArchPairEvent.None, pairing.receive(parallelRequest, now, false))
        assertEquals(ArchPairEvent.Trust(null), pairing.receive(pairSignal(true), now, false))
    }

    @Test fun incomingNeverTrustsWithoutUserCodeAndOnlyPinnedPeerCanRemoveTrust() {
        val pairing = ArchPairing()
        assertEquals(ArchPairEvent.None, pairing.receive(ArchPacket("kdeconnect.pair", mapOf("pair" to true, "timestamp" to now)), now, false))
        assertNotNull(pairing.pending)
        val event = pairing.confirm(code, local, peer, now)
        assertTrue(event is ArchPairEvent.Trust)
        assertEquals(mapOf("pair" to true), (event as ArchPairEvent.Trust).signal?.body)
        val off = ArchPacket("kdeconnect.pair", mapOf("pair" to false))
        assertEquals(ArchPairEvent.None, pairing.receive(off, now, false))
        assertEquals(ArchPairEvent.RemoveTrust, pairing.receive(off, now, true))
    }

    @Test fun rejectsStaleAndUnsolicitedRequestsAndDoesNotKeepClosedPairing() {
        val pairing = ArchPairing()
        val requested = ArchPacket("kdeconnect.pair", mapOf("pair" to true, "timestamp" to now - 1801))
        pairing.receive(requested, now, false)
        assertNull(pairing.pending)
        assertEquals(ArchPairEvent.None, pairing.receive(ArchPacket("kdeconnect.pair", mapOf("pair" to true)), now, false))
        assertNull(pairing.pending)
        pairing.request(now)
        assertEquals(mapOf("pair" to false), pairing.expire(now + 30)?.body)
        assertNull(pairing.pending)
    }
}

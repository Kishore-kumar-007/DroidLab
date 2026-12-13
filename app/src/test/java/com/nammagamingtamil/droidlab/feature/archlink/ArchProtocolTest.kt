package com.nammagamingtamil.droidlab.feature.archlink

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class ArchProtocolTest {
    private val id = "32e01d3e_2b01_4a67_8022_1d254202b440"

    @Test fun identityRoundTripsAndAdvertisesPortOnlyForDiscovery() {
        val identity = ArchIdentity(id, "Linux 🐧", "desktop", tcpPort = 1716,
            incoming = setOf("kdeconnect.ping"))
        val discovery = identity.packet(discovery = true)
        assertEquals(identity, ArchPacket.decode(discovery.encode())?.let { ArchIdentity.parse(it, discovery = true) })
        assertNull(identity.packet().body["tcpPort"])
        assertNull(ArchIdentity.parse(identity.copy(id = "../bad").packet()))
        assertNull(ArchIdentity.parse(identity.copy(protocol = 7).packet()))
        assertNull(ArchIdentity.parse(identity.copy(tcpPort = 80).packet(discovery = true), discovery = true))
    }

    @Test fun discoveryHintsStayOnTheSelectedPrivateSubnet() {
        val local = parseArchAddress("10.42.0.1")!!
        assertTrue(isArchLanPeer(local, 24, parseArchAddress("10.42.0.22")!!))
        for (address in listOf("10.42.0.0", "10.42.0.1", "10.42.0.255", "10.42.1.22", "8.8.8.8")) {
            assertFalse(address, isArchLanPeer(local, 24, parseArchAddress(address)!!))
        }
    }

    @Test fun rejectInvalidPacketFramingAndDuplicateIdentityFields() {
        val invalid = listOf(
            """{"id":1,"type":"kdeconnect.identity","body":{"deviceId":"a","deviceId":"b"}}""",
            """{"id":1,"type":"kdeconnect.identity","body":[]}""",
            """{"id":1,"type":"kdeconnect.identity","body":{}}trailing""",
            """{"id":1,"type":"kdeconnect.identity","body":{"$id":[[[[[[[[[[[[[[[[null]]]]]]]]]]]]]]]]}}""",
        )
        invalid.forEach { assertNull(it, ArchPacket.decode(it.toByteArray())) }
        val input = ByteArrayInputStream(ByteArray(30) { 32 })
        assertThrows(IOException::class.java) { readArchPacket(input, maxBytes = 10) }
        val incomplete = ByteArrayInputStream(ArchPacket("kdeconnect.pair", emptyMap()).encode().dropLast(1).toByteArray())
        assertThrows(IOException::class.java) { readArchPacket(incomplete) }
    }

    @Test fun readerLeavesTheFollowingFrameAndRejectsInvalidUtf8() {
        val one = ArchPacket("kdeconnect.ping", mapOf("message" to "hello"))
        val two = ArchPacket("kdeconnect.pair", mapOf("pair" to false))
        val input = ByteArrayInputStream(one.encode() + two.encode())
        assertEquals(one, readArchPacket(input))
        assertEquals(two, readArchPacket(input))
        assertNull(readArchPacket(input))
        assertNull(ArchPacket.decode(byteArrayOf(0xc3.toByte(), 0x28)))
    }
}

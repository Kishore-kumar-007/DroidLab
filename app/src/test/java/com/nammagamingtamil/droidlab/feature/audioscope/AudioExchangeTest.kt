package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioExchangeTest {
    @Test fun requestMatchesBothCommandAndSequenceWhileDeliveringEvents() = runBlocking {
        val incoming = Channel<AudioPacket>(8)
        val writes = mutableListOf<AudioPacket>()
        val seen = mutableListOf<Int>()
        val exchange = AudioExchange(incoming, { writes += it }, { seen += it.command })
        incoming.send(AudioPacket(0x8404, 9))
        incoming.send(AudioPacket(0x8106, 7))
        incoming.send(AudioPacket(0x0204, 0xff))
        incoming.send(AudioPacket(0x8404, 7, byteArrayOf(0)))
        val ack = exchange.request(AudioPacket(0x0404, 7), 200)
        assertEquals(0, ack?.payload?.single()?.toInt())
        assertEquals(listOf(0x0404), writes.map { it.command })
        assertEquals(listOf(0x8404, 0x8106, 0x0204, 0x8404), seen)
    }

    @Test fun timeoutDoesNotUseUnrelatedOrUnsolicitedReply() = runBlocking {
        val incoming = Channel<AudioPacket>(1)
        incoming.send(AudioPacket(0x8106, 0xff))
        val exchange = AudioExchange(incoming, {}, {})
        assertNull(exchange.request(AudioPacket(0x0106, 1), 40))
    }

    @Test fun sequenceWrapNeverUsesTheUnsolicitedSequence() {
        val exchange = AudioExchange(Channel(1), {}, {})
        val ids = List(192) { exchange.sequence() }
        assertEquals((1..191).toList() + 1, ids)
    }

    @Test fun partialReadPreservesCaseObservationUntilItsOwnExpiry() {
        val originalCase = AudioBatteryLevel(76, false, observedAtMillis = 1_000)
        val battery = AudioBattery(case = originalCase)
        val merged = battery.merge(mapOf(AudioPart.LEFT to AudioBatteryReading(67, true)), 80_000)
        assertEquals(originalCase, merged.case)
        assertEquals(AudioBatteryLevel(67, true, observedAtMillis = 80_000), merged.left)
        val aged = merged.expire(422_000L)
        assertEquals(originalCase.copy(stale = true), aged.case)
        assertEquals(false, aged.left?.stale)
        assertEquals(AudioBatteryFreshness.LastKnown, aged.left?.freshness(422_000L))
    }

    @Test fun unknownValueMarksAnExistingReadingStaleAndLeavesUnknownAsUnknown() {
        val originalCase = AudioBatteryLevel(76, false, observedAtMillis = 1_000)
        val levels = mapOf(AudioPart.CASE to null)
        assertEquals(originalCase.copy(stale = true), AudioBattery(case = originalCase).merge(levels, 3000).case)
        assertNull(AudioBattery().merge(levels, 3000).case)
    }
}

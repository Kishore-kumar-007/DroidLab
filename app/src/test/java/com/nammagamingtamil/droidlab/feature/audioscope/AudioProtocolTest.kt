/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Protocol test vectors adapted from QuickBuds v6.5.1.
 * QuickBuds copyright (C) 2026 spizganed and contributors.
 */
package com.nammagamingtamil.droidlab.feature.audioscope

import org.junit.Assert.*
import org.junit.Test

class AudioProtocolTest {
    @Test fun encodesPublishedHandshakeAndRealmeControls() {
        assertArrayEquals(hex("AA 07 00 00 00 01 01 00 00"), AudioProtocol.encode(AudioProtocol.handshake(1)))
        assertArrayEquals(hex("AA 0A 00 00 04 04 06 03 00 01 01 01"), AudioProtocol.encode(AudioProtocol.noiseWrite(6, AudioNoise.NORMAL)))
        assertArrayEquals(hex("01 01 20"), AudioProtocol.noiseWrite(6, AudioNoise.SMART).payload)
        assertArrayEquals(hex("01 01 08"), AudioProtocol.noiseWrite(6, AudioNoise.ANC).payload)
        assertArrayEquals(hex("02"), AudioProtocol.eqWrite(7, AudioPreset.CLEAR_VOCALS).payload)
        assertArrayEquals(hex("06 01"), AudioProtocol.switchWrite(22, AudioToggle.GAME, true).payload)
    }

    @Test fun buffersFragmentedAndCoalescedFramesAndDecodesSlices() {
        val input = AudioFramer()
        assertTrue(input.feed(hex("39 AA 07 00")).isEmpty())
        val packets = input.feed(hex("00 00 01 01 00 00 AA 07 00 00 03 01 02 00 00"))
        assertEquals(listOf(0x0100, 0x0103), packets.map { it.command })

        val joined = input.feed(hex("AA 08 01 00 00 06 81 F0 04 00 AA 07 03 00 01 00 01 03 50"))
        assertEquals(1, joined.size)
        assertEquals(AudioUpdate.Battery(mapOf(AudioPart.CASE to AudioBatteryReading(80, false))), AudioProtocol.decode(joined.single()))
    }

    @Test fun rejectsMalformedLengthsAndOutOfOrderSlicesWithoutLosingNextMessage() {
        val input = AudioFramer()
        val wrongLength = hex("AA 07 00 00 00 01 01 06 00")
        assertTrue(input.feed(wrongLength).isEmpty())
        assertTrue(input.feed(hex("AA 06 01 00 00 06 81 F0 AA 09 03 00 03 04 00 00 01 03 50")).isEmpty())
        val next = AudioProtocol.encode(AudioProtocol.identify(42))
        assertEquals(42, input.feed(hex("AA FF FF FF") + next).single().sequence)
    }

    @Test fun handlesTwoByteFrameLengthAcrossReadBoundaries() {
        val data = ByteArray(124) { it.toByte() }
        val packet = AudioProtocol.encode(AudioPacket(0x8106, 8, data))
        assertArrayEquals(hex("AA 83 01"), packet.copyOf(3))
        val input = AudioFramer()
        assertTrue(input.feed(packet.copyOfRange(0, 2)).isEmpty())
        assertArrayEquals(data, input.feed(packet.copyOfRange(2, packet.size)).single().payload)
    }

    @Test fun readsCapabilitiesAndLimitsSubscriptionToOfferedCodes() {
        val update = AudioProtocol.decode(packet(0x8100, "00 B8 05 40 08 00 08 00 01")) as AudioUpdate.Bitmap
        val caps = update.capabilities
        assertTrue(caps.noise && caps.equalizer && caps.switches && caps.wear && caps.find && caps.dualHostState)
        assertTrue(caps.supports(0x041E) && caps.supports(0x012F))
        assertFalse(caps.supports(0x0418))
        val subscriptions = AudioProtocol.subscriptions(6, caps, setOf(1, 3, 5, 240))
        assertEquals(0x0205, subscriptions.single().command)
        assertArrayEquals(hex("03 01 03 05"), subscriptions.single().payload)
        assertEquals(AudioUpdate.Product(0x064812), AudioProtocol.decode(packet(0x8103, "00 12 48 06")))
        assertNotEquals(AudioProtocol.MODEL_ID, (AudioProtocol.decode(packet(0x8103, "00 12 4C 06")) as AudioUpdate.Product).id)
        assertNull(AudioProtocol.decode(packet(0x8103, "00 12 48")))
    }

    @Test fun batteryUsesRealPercentChargingAndUnknownSentinels() {
        val update = AudioProtocol.decode(packet(0x8106, "00 03 01 E4 02 00 03 50")) as AudioUpdate.Battery
        assertEquals(AudioBatteryReading(100, true), update.levels[AudioPart.LEFT])
        assertEquals(AudioBatteryReading(80, false), update.levels[AudioPart.CASE])
        assertTrue(update.levels.containsKey(AudioPart.RIGHT))
        assertNull(update.levels[AudioPart.RIGHT])
        assertEquals(AudioUpdate.Battery(mapOf(AudioPart.CASE to null)), AudioProtocol.decode(packet(0x0204, "01 01 03 7F")))
        assertNull(AudioProtocol.decode(packet(0x8106, "00 02 01 64")))
        assertNull(AudioProtocol.decode(packet(0x8106, "01 01 01 64")))
    }

    @Test fun distinguishesActualStateFromAckAndRejectsHoldCycleAsNoiseReport() {
        assertEquals(AudioUpdate.Noise(AudioNoise.TRANSPARENCY), AudioProtocol.decode(packet(0x810C, "00 01 01 02")))
        assertEquals(AudioUpdate.Noise(AudioNoise.SMART), AudioProtocol.decode(packet(0x0204, "03 01 01 20")))
        assertEquals(AudioUpdate.SmartLevel(AudioNoise.MEDIUM), AudioProtocol.decode(packet(0x0204, "03 04 01 10")))
        assertNull(AudioProtocol.decode(packet(0x0204, "03 02 01 0A")))
        assertEquals(AudioUpdate.WriteResult(0), AudioProtocol.decode(packet(0x8404, "00")))
        assertEquals(AudioUpdate.WriteResult(14), AudioProtocol.decode(packet(0x8404, "0E")))
        assertNull(AudioProtocol.decode(packet(0x8404, "")))
        assertEquals(AudioUpdate.Equalizer(AudioPreset.CLEAR_BASS), AudioProtocol.decode(packet(0x810F, "00 03")))
        assertEquals(AudioUpdate.Equalizer(null), AudioProtocol.decode(packet(0x0504, "04")))
    }

    @Test fun parsesOnlyRecognizedSwitchValuesAndValidatesBatchAtomically() {
        assertEquals(AudioUpdate.Switches(mapOf(AudioToggle.GAME to true, AudioToggle.WEAR to false)),
            AudioProtocol.decode(packet(0x810D, "00 04 05 00 06 01 04 00 1B 03")))
        assertEquals(AudioUpdate.Switches(mapOf(AudioToggle.GAME to true)), AudioProtocol.decode(packet(0x0204, "05 01")))
        assertEquals(AudioUpdate.Switches(mapOf(AudioToggle.SPATIAL to false)), AudioProtocol.decode(packet(0x0503, "01 1B 00")))
        val batch = AudioProtocol.batch(44, listOf(AudioProtocol.noiseRead(4), AudioProtocol.eqRead(5)))
        assertEquals(0x012F, batch.command)
        assertArrayEquals(hex("02 0C 01 02 00 01 01 0F 01 00 00"), batch.payload)
        val replies = AudioProtocol.batchReplies(packet(0x812F, "00 02 06 01 04 00 00 01 03 50 0F 01 02 00 00 03"))
        assertEquals(listOf(0x8106, 0x810F), replies.map { it.command })
        assertTrue(AudioProtocol.batchReplies(packet(0x812F, "00 01 06 01 04 00 00 01 03")).isEmpty())
    }

    @Test fun usesProfileStatusQueryAndBitmapSelectedGameSwitch() {
        val caps = AudioCapabilities(hex("00 00 00 00 00 00 02"))
        assertArrayEquals(hex("0B 04 05 06 09 11 18 1A 1B 1D 26 28"), AudioProtocol.switchRead(0).payload)
        assertArrayEquals(hex("02 05 28"), AudioProtocol.switchRead(5, AudioToggle.GAME, caps).payload)
        assertArrayEquals(hex("28 01"), AudioProtocol.switchWrite(6, AudioToggle.GAME, true, caps).payload)
        val reply = packet(0x810D, "00 02 06 00 28 01")
        assertEquals(AudioUpdate.Switches(mapOf(AudioToggle.GAME to true)), AudioProtocol.decode(reply, caps))
        assertEquals(AudioUpdate.Switches(mapOf(AudioToggle.GAME to false)), AudioProtocol.decode(reply))
    }

    @Test fun gestureWriteOnlyChangesOneExistingPrimarySlotAndPreservesOtherBytes() {
        val read = packet(0x8108, "00 04 01 01 02 01 01 01 03 06 02 01 02 03 04 06 02 1D")
        val table = (AudioProtocol.decode(read) as AudioUpdate.Gestures).table
        assertEquals(AudioGestureAction.PLAY_PAUSE, table.value(AudioPart.LEFT, AudioTapGesture.DOUBLE))
        assertTrue(table.hasSlot(AudioPart.RIGHT, AudioTapGesture.DOUBLE))
        assertNull(table.value(AudioPart.RIGHT, AudioTapGesture.DOUBLE)) // Existing assistant is outside the editable set.
        assertNull(AudioProtocol.gestureWrite(7, table, AudioPart.RIGHT, AudioTapGesture.TRIPLE, AudioGestureAction.NONE))
        assertNull(AudioProtocol.gestureWrite(7, table, AudioPart.LEFT, AudioTapGesture.DOUBLE, AudioGestureAction.VOLUME_DOWN))
        val write = AudioProtocol.gestureWrite(7, table, AudioPart.LEFT, AudioTapGesture.DOUBLE, AudioGestureAction.NEXT_TRACK)!!
        assertEquals(0x0401, write.command)
        assertArrayEquals(hex("04 01 01 02 06 01 01 03 06 02 01 02 03 04 06 02 1D"), write.payload)
        assertEquals(AudioUpdate.WriteResult(0), AudioProtocol.decode(packet(0x8401, "00")))
    }

    @Test fun rejectsTruncatedOrRepeatedGestureSlots() {
        assertNull(AudioProtocol.decode(packet(0x8108, "00 02 01 01 02 01")))
        assertNull(AudioProtocol.decode(packet(0x8108, "00 02 01 01 02 01 01 01 02 06")))
    }

    private fun packet(command: Int, bytes: String) = AudioPacket(command, 1, hex(bytes))
    private fun hex(text: String) = text.split(" ").filter(String::isNotEmpty).map { it.toInt(16).toByte() }.toByteArray()
}

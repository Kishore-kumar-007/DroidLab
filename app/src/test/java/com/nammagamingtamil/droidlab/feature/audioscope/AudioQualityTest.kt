package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AudioQualityTest {
    @Test fun codecAndQualityUseDistinctResponses() {
        assertEquals(AudioUpdate.ReportedCodec(AudioCodec.LHDC_V5), AudioProtocol.decode(packet(0x8114, 0, 8)))
        assertEquals(AudioUpdate.OfferedCodecs(setOf(AudioCodec.SBC, AudioCodec.AAC, AudioCodec.LHDC_V5)),
            AudioProtocol.decode(packet(0x8123, 0, 0x83, 0)))
        assertNull(AudioProtocol.decode(packet(0x8123, 0, 0x83)))
        assertEquals(AudioUpdate.ReportedCodec(null), AudioProtocol.decode(packet(0x8114, 0, 0xff)))
        assertArrayEquals(bytes(0x18, 1), AudioProtocol.switchWrite(2, AudioToggle.HI_RES, true).payload)
    }

    @Test fun qualityReadbackDoesNotSelectACodec() = runBlocking {
        val buds = SyntheticAir7()
        buds.session.synchronize()
        assertEquals(AudioCodec.LHDC_V5, buds.codec)
        assertEquals(0, buds.settings[AudioControl.HighQuality])
        assertNull(buds.session.change(AudioControl.HighQuality, 1))
        assertEquals(1, buds.settings[AudioControl.HighQuality])
        assertEquals(AudioCodec.LHDC_V5, buds.codec)
        assertEquals(listOf(0x0403), buds.commands.filter { it in 0x0400..0x04ff })
    }

    @Test fun allowsDeviceToRejectButDoesNotSendForKnownIncompatibleCodec() = runBlocking {
        val buds = SyntheticAir7(reported = 2)
        buds.session.synchronize()
        assertEquals(AudioError.Rejected, buds.session.change(AudioControl.HighQuality, 1))
        assertFalse(0x0403 in buds.commands)
        assertEquals(0, buds.settings[AudioControl.HighQuality])
    }

    private class SyntheticAir7(val reported: Int = 8) {
        private val incoming = Channel<AudioPacket>(8)
        private var quality = 0
        val commands = mutableListOf<Int>()
        var codec: AudioCodec? = null
        var settings = emptyMap<AudioControl, Int>()
        val session = AudioControlSession(incoming, { sent ->
            commands += sent.command
            val data = when (sent.command) {
                0x0100 -> bytes(0, 0x80, 0, 2, 0, 0x20)
                0x0103 -> bytes(0, 0x12, 0x48, 0x06)
                0x0200 -> bytes(0, 0)
                0x0106 -> bytes(0, 1, 1, 60)
                0x010d -> bytes(0, 3, 0x18, quality, 0x06, 0, 0x11, 0)
                0x0123 -> bytes(0, 0x83, 0)
                0x0114 -> bytes(0, reported)
                0x0403 -> {
                    quality = sent.payload[1].toInt()
                    bytes(0)
                }
                else -> error("Unexpected command")
            }
            incoming.send(AudioPacket(sent.command or 0x8000, sent.sequence, data))
        }, { settings = it }, {}, codecChanged = { current, _ -> codec = current })
    }

    private companion object {
        fun bytes(vararg data: Int) = data.map(Int::toByte).toByteArray()
        fun packet(command: Int, vararg payload: Int) = AudioPacket(command, 2, bytes(*payload))
    }
}

package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSessionTest {
    @Test fun recognizedModelReadsInitialStateAndWritesOnlyAfterExplicitChange() = runBlocking {
        val buds = SyntheticBuds()
        buds.session.synchronize()
        assertTrue(buds.written.none { it in 0x0400..0x04ff })
        assertEquals(0, buds.display[AudioControl.Noise])
        assertEquals(null, buds.session.change(AudioControl.Noise, 1))
        assertEquals(1, buds.display[AudioControl.Noise])
        assertEquals(listOf(0x0404), buds.written.filter { it in 0x0400..0x04ff })
    }

    @Test fun positiveAckWithoutChangedReadbackRetainsObservedSetting() = runBlocking {
        val buds = SyntheticBuds(applyWrites = false)
        buds.session.synchronize()
        assertEquals(AudioError.Unconfirmed, buds.session.change(AudioControl.Noise, 1))
        assertEquals(0, buds.display[AudioControl.Noise])
    }

    @Test fun rejectedWriteDoesNotClaimNewSetting() = runBlocking {
        val buds = SyntheticBuds(returnStatus = 0x0e)
        buds.session.synchronize()
        assertEquals(AudioError.Rejected, buds.session.change(AudioControl.Noise, 2))
        assertEquals(0, buds.display[AudioControl.Noise])
    }

    @Test fun unsupportedProductNeverReceivesFeatureRequests() = runBlocking {
        val buds = SyntheticBuds(productLowByte = 0x14)
        val error = runCatching { buds.session.synchronize() }.exceptionOrNull()
        assertTrue(error is UnsupportedAudioDevice)
        assertEquals(listOf(0x0100, 0x0103), buds.written)
        assertFalse(AudioControl.Noise in buds.display)
    }

    private class SyntheticBuds(
        val productLowByte: Int = 0x12,
        val applyWrites: Boolean = true,
        val returnStatus: Int = 0,
    ) {
        private val incoming = Channel<AudioPacket>(8)
        private var physicalNoise = 1
        var display = emptyMap<AudioControl, Int>()
        val written = mutableListOf<Int>()
        val session = AudioControlSession(incoming, { sent ->
            written += sent.command
            val data = when (sent.command) {
                0x0100 -> bytes(0, 0, 1) // 0404 and 010C support
                0x0103 -> bytes(0, productLowByte, 0x48, 0x06)
                0x0200 -> bytes(0, 1, 3)
                0x0201 -> bytes(0)
                0x0106 -> bytes(0, 3, 1, 67, 2, 64, 3, 88)
                0x010D -> bytes(0, 0)
                0x010C -> bytes(0, sent.payload[0].toInt(), 1, physicalNoise)
                0x0404 -> {
                    if (applyWrites && returnStatus == 0) physicalNoise = sent.payload[2].toInt()
                    bytes(returnStatus)
                }
                else -> error("Unexpected command")
            }
            incoming.send(AudioPacket(sent.command or 0x8000, sent.sequence, data))
        }, { display = it }, {})
    }

    private companion object {
        fun bytes(vararg data: Int) = data.map(Int::toByte).toByteArray()
    }
}

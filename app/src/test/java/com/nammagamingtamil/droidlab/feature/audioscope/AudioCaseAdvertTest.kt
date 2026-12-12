package com.nammagamingtamil.droidlab.feature.audioscope

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioCaseAdvertTest {
    @Test fun fastPairRequiresTheSamePairedIdentity() {
        val payload = octets(0, 0x33, 82, 81, 0x80 or 74)
        assertNull(AudioCaseAdvert.readCase("00:11:22:33:44:55", "C0:FF:EE:AB:CD:EF", fastPair = payload))
        assertEquals(AudioBatteryReading(74, true),
            AudioCaseAdvert.readCase("00:11:22:33:AA:55", "00:11:22:33:aa:55", fastPair = payload))
    }

    @Test fun manufacturerDataAlsoRequiresTheExactAir7Model() {
        val address = "00:11:22:33:44:55"
        val bytes = octets(0x12, 0x48, 0x06, 0x11, 0, 1, 0x98, 1, 1, 145)
        assertEquals(AudioBatteryReading(72, false), AudioCaseAdvert.readCase(address, address, oppo = bytes))
        bytes[1] = 0x4c
        assertNull(AudioCaseAdvert.readCase(address, address, oppo = bytes))
        bytes[1] = 0x48
        assertNull(AudioCaseAdvert.readCase(address, "11:22:33:44:55:66", oppo = bytes))
    }

    @Test fun invalidAndTruncatedBatteryFieldsAreIgnored() {
        val address = "00:11:22:33:44:55"
        assertNull(AudioCaseAdvert.readCase(address, address, fastPair = octets(0, 0x33, 80, 70)))
        assertNull(AudioCaseAdvert.readCase(address, address, fastPair = octets(0, 0x33, 80, 70, 0x7f)))
        assertNull(AudioCaseAdvert.readCase(address, address, fastPair = octets(0, 0x33, 80, 70, 101)))
        assertNull(AudioCaseAdvert.readCase(address, address, fastPair = octets(0, 0xF2, 0, 0x33, 80, 70, 40)))
    }
}

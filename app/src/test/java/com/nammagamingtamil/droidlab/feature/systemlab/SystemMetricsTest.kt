package com.nammagamingtamil.droidlab.feature.systemlab

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SystemMetricsTest {
    @Test fun capacityAndCounterDeltasUseValidatedInputs() {
        assertEquals(600L, usedBytes(1000, 400))
        assertNull(usedBytes(1000, 1001))
        assertNull(usedBytes(0, 0))
        assertEquals(50.0, rate(50, 150, 2000)!!, .001)
        assertNull(rate(200, 100, 2000))
        assertNull(rate(-1, 0, 1000))
        assertNull(rate(0, 0, 0))
    }

    @Test fun batteryConversionsPreserveSignAndRequireCompatibleChargingReadings() {
        val charging = batteryReading(40, 80, 275, 4000, 1_500_000, true)
        assertEquals(50, charging.percent)
        assertEquals(27.5, charging.temperatureC!!, .001)
        assertEquals(4.0, charging.volts!!, .001)
        assertEquals(1500.0, charging.milliamps!!, .001)
        assertEquals(6.0, charging.chargingWatts!!, .001)
        val draining = batteryReading(50, 100, 300, 3900, -200_000, false)
        assertEquals(-200.0, draining.milliamps!!, .001)
        assertNull(draining.chargingWatts)
        assertNull(batteryReading(30, 100, 320, 4000, -200_000, true).chargingWatts)
        assertEquals(BatteryReading(null, null, null, null, null),
            batteryReading(-1, -1, Int.MIN_VALUE, -1, Long.MIN_VALUE, true))
    }

    @Test fun subnetHandlesBoundaryPrefixesAndRejectsInvalidAddresses() {
        assertEquals(Ipv4Subnet("192.0.2.0", "192.0.2.255", "255.255.255.0", 256, 254),
            ipv4Subnet("192.0.2.27/24"))
        assertEquals(4294967296L, ipv4Subnet("255.255.255.255/0")?.addresses)
        assertEquals(2L, ipv4Subnet("192.0.2.3/31")?.usable)
        assertEquals(1L, ipv4Subnet("192.0.2.3/32")?.usable)
        for (bad in listOf("256.0.0.1/24", "01.2.3.4/24", "1.2.3.4/33", "1.2.3.4", "::1/24", "1.2.3.4/-1")) {
            assertNull(bad, ipv4Subnet(bad))
        }
    }

    @Test fun targetsCannotSupplyShellSyntaxOrOptions() {
        listOf("example.org", "192.0.2.1", "2001:db8::1", "localhost").forEach { assertTrue(it, validTarget(it)) }
        listOf("-n", "abc;id", "a b", "http://example.org", "256.1.1.3", "::1%wlan0").forEach {
            assertFalse(it, validTarget(it))
        }
    }

    @Test fun reportOmitsSensitiveFieldsUnlessExplicitlyIncluded() {
        val fields = listOf(ReportField("Android", "14"), ReportField("Address", "192.0.2.8", true),
            ReportField("DNS", "2001:db8::2", true))
        assertEquals("Android: 14", diagnosticReport(fields, false))
        assertTrue(diagnosticReport(fields, true).contains("192.0.2.8"))
        assertTrue(diagnosticReport(fields, true).contains("2001:db8::2"))
    }

    @Test fun distinguishesIcmpRepliesPacketLossAndUnavailableExecutable() {
        val sample = readPingResult("3 packets transmitted, 2 received\nrtt min/avg/max/mdev = 0.034/0.055/0.077/0.021 ms", 3)
        assertEquals(2, sample.replies)
        assertEquals(.055, sample.rttMillis!!, .001)
        assertEquals(0, readPingResult("3 packets transmitted, 0 received", 3).replies)
        assertEquals(CheckOutcome.Unavailable, readPingResult("Operation not permitted", 3).outcome)
    }

    @Test fun timeoutAndCallerCancellationRunCleanup() = runBlocking {
        val onTimeout = CompletableDeferred<Unit>()
        assertNull(diagnosticWithin<Unit>(30) {
            try { awaitCancellation() } finally { onTimeout.complete(Unit) }
        })
        assertTrue(onTimeout.isCompleted)
        val started = CompletableDeferred<Unit>()
        val closed = CompletableDeferred<Unit>()
        val job = launch {
            diagnosticWithin<Unit>(5000) {
                try { started.complete(Unit); awaitCancellation() } finally { closed.complete(Unit) }
            }
        }
        started.await()
        job.cancelAndJoin()
        assertTrue(closed.isCompleted)
    }
}

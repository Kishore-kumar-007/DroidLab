package com.nammagamingtamil.droidlab.feature.archlink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchMediaTest {
    @Test fun batteryRequiresAnIntegerAndUsesTheUnknownSentinel() {
        assertEquals(ArchMediaUpdate.Battery(46, false), decode("kdeconnect.battery",
            "currentCharge" to 46L, "isCharging" to false))
        assertEquals(ArchMediaUpdate.Battery(null, null), decode("kdeconnect.battery",
            "currentCharge" to -1L, "isCharging" to false))
        assertEquals(ArchMediaUpdate.BatteryRequest, decode("kdeconnect.battery", "request" to true))
        assertNull(decode("kdeconnect.battery", "currentCharge" to "46", "isCharging" to true))
        assertNull(decode("kdeconnect.battery", "currentCharge" to 46.5, "isCharging" to true))
        assertNull(decode("kdeconnect.battery", "currentCharge" to 101L))
    }

    @Test fun pingAndPlayerRequestsUseKdeConnectPacketTypes() {
        assertEquals("kdeconnect.ping", ArchMedia.ping().type)
        assertEquals(mapOf("request" to true), ArchMedia.batteryRequest().body)
        assertEquals(mapOf("requestPlayerList" to true), ArchMedia.playersRequest().body)
        assertEquals(mapOf("player" to "VLC [2]", "requestNowPlaying" to true, "requestVolume" to true),
            ArchMedia.playerRequest("VLC [2]")?.body)
        assertNull(ArchMedia.playerRequest("VLC\nOther"))
        assertNull(ArchMedia.playerRequest(" ".repeat(160)))
    }

    @Test fun playerListsMustBeBoundedAndUnambiguous() {
        assertEquals(ArchMediaUpdate.Players(listOf("VLC", "VLC [2]")),
            decode("kdeconnect.mpris", "playerList" to listOf("VLC", "VLC [2]")))
        assertNull(decode("kdeconnect.mpris", "playerList" to listOf("VLC", "VLC")))
        assertNull(decode("kdeconnect.mpris", "playerList" to listOf("VLC", 8L)))
        assertNull(decode("kdeconnect.mpris", "playerList" to List(33) { "Player $it" }))
        assertEquals(ArchMediaUpdate.Players(emptyList()), decode("kdeconnect.mpris", "playerList" to emptyList<String>()))
    }

    @Test fun partialPlayerStatusMergesOnlyTheMatchingSession() {
        val initial = ArchMediaPlayer(id = "VLC", title = "Prior title", canPlay = true, canNext = true)
        val patch = (decode("kdeconnect.mpris", "player" to "VLC", "volume" to 70L,
            "isPlaying" to true, "canNext" to false, "canGoNext" to false) as ArchMediaUpdate.Player).patch
        val merged = initial.apply(patch)
        assertEquals("Prior title", merged.title)
        assertEquals(true, merged.playing)
        assertEquals(70, merged.volume)
        assertTrue(merged.canPlay)
        assertFalse(merged.canNext)
        assertEquals(initial, initial.apply(patch.copy(id = "Different player")))
    }

    @Test fun actionsRequireTheReportedTypedFlagAndVolumeNeedsAnObservation() {
        val known = ArchMediaPlayer("VLC", canPlay = true, volume = 30)
        assertEquals(mapOf("player" to "VLC", "action" to "Play"), ArchMedia.action(known, ArchMediaAction.PLAY)?.body)
        assertNull(ArchMedia.action(known, ArchMediaAction.NEXT))
        assertEquals(mapOf("player" to "VLC", "setVolume" to 75), ArchMedia.volume(known, 75)?.body)
        assertNull(ArchMedia.volume(known, 101))
        assertNull(ArchMedia.volume(known.copy(volume = null), 75))
        assertNull(ArchMedia.action(known.copy(id = "\u0000VLC"), ArchMediaAction.PLAY))
    }

    @Test fun pingAndMetadataOnlyExposeSafeBoundedDisplayText() {
        assertEquals(ArchMediaUpdate.Ping("One Two"), decode("kdeconnect.ping", "message" to "One\nTwo"))
        val patch = (decode("kdeconnect.mpris", "player" to "VLC", "title" to "x".repeat(400),
            "canPlay" to "true", "url" to "file:///private") as ArchMediaUpdate.Player).patch
        assertEquals(256, patch.title?.length)
        assertNull(patch.canPlay)
    }

    private fun decode(type: String, vararg body: Pair<String, Any?>) = ArchMedia.decode(ArchPacket(type, body.toMap()))
}

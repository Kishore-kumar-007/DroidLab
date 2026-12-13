/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * KDE Connect packet formats referenced from v1.37.6 Android plugin sources
 * (2014 Albert Vaca Cintora) and desktop v26.08.3 plugin sources
 * (2013 Albert Vaca). See docs/THIRD_PARTY.md.
 */
package com.nammagamingtamil.droidlab.feature.archlink

internal enum class ArchMediaAction(val wireName: String) {
    PLAY("Play"),
    PAUSE("Pause"),
    NEXT("Next"),
    PREVIOUS("Previous"),
}

internal data class ArchMediaPlayer(
    val id: String,
    val title: String? = null,
    val artist: String? = null,
    val playing: Boolean? = null,
    val volume: Int? = null,
    val canPlay: Boolean = false,
    val canPause: Boolean = false,
    val canNext: Boolean = false,
    val position: Long? = null,
    val length: Long? = null,
    val canSeek: Boolean = false,
    val canPrevious: Boolean = false,
) {
    fun apply(patch: ArchMediaPatch): ArchMediaPlayer {
        if (patch.id != id) return this
        return copy(
            title = patch.title ?: title,
            artist = patch.artist ?: artist,
            playing = patch.playing ?: playing,
            volume = if (patch.hasVolume) patch.volume else volume,
            canPlay = patch.canPlay ?: canPlay,
            canPause = patch.canPause ?: canPause,
            canNext = patch.canNext ?: canNext,
            canPrevious = patch.canPrevious ?: canPrevious,
            position = patch.position ?: position,
            length = patch.length ?: length,
            canSeek = patch.canSeek ?: canSeek,
        )
    }

    fun allows(action: ArchMediaAction): Boolean = when (action) {
        ArchMediaAction.PLAY -> canPlay
        ArchMediaAction.PAUSE -> canPause
        ArchMediaAction.NEXT -> canNext
        ArchMediaAction.PREVIOUS -> canPrevious
    }
}

internal data class ArchMediaPatch(
    val id: String,
    val title: String?,
    val artist: String?,
    val playing: Boolean?,
    val volume: Int?,
    val hasVolume: Boolean,
    val canPlay: Boolean?,
    val canPause: Boolean?,
    val canNext: Boolean?,
    val canPrevious: Boolean?,
    val position: Long? = null,
    val length: Long? = null,
    val canSeek: Boolean? = null,
)

internal sealed interface ArchMediaUpdate {
    data class Ping(val message: String?) : ArchMediaUpdate
    data class Battery(val percent: Int?, val charging: Boolean?) : ArchMediaUpdate
    data object BatteryRequest : ArchMediaUpdate
    data class Players(val ids: List<String>) : ArchMediaUpdate
    data class Player(val patch: ArchMediaPatch) : ArchMediaUpdate
}

/** Call only for an authenticated, currently paired peer. */
internal object ArchMedia {
    const val PING = "kdeconnect.ping"
    const val BATTERY = "kdeconnect.battery"
    const val MEDIA = "kdeconnect.mpris"
    const val REQUEST = "kdeconnect.mpris.request"
    val INCOMING = setOf(PING, BATTERY, MEDIA)
    val OUTGOING = setOf(PING, BATTERY, REQUEST)

    fun ping(): ArchPacket = ArchPacket(PING, emptyMap())

    fun batteryRequest(): ArchPacket = ArchPacket(BATTERY, mapOf("request" to true))

    fun playersRequest(): ArchPacket = ArchPacket(REQUEST, mapOf("requestPlayerList" to true))

    fun playerRequest(id: String): ArchPacket? = if (validPlayerId(id)) {
        ArchPacket(REQUEST, mapOf("player" to id, "requestNowPlaying" to true, "requestVolume" to true))
    } else null

    fun action(player: ArchMediaPlayer, action: ArchMediaAction): ArchPacket? =
        if (validPlayerId(player.id) && player.allows(action)) {
            ArchPacket(REQUEST, mapOf("player" to player.id, "action" to action.wireName))
        } else null

    fun volume(player: ArchMediaPlayer, percent: Int): ArchPacket? =
        if (validPlayerId(player.id) && player.volume?.let { it in 0..100 } == true && percent in 0..100) {
            ArchPacket(REQUEST, mapOf("player" to player.id, "setVolume" to percent))
        } else null

    fun seek(player: ArchMediaPlayer, delta: Long): ArchPacket? {
        val position = player.position ?: return null
        val length = player.length ?: return null
        if (!player.canSeek || !validPlayerId(player.id) || delta !in -10_000L..10_000L) return null
        return ArchPacket(REQUEST, mapOf("player" to player.id,
            "SetPosition" to (position + delta).coerceIn(0, length)))
    }

    fun decode(packet: ArchPacket): ArchMediaUpdate? {
        // This controller only consumes small JSON metadata packets. Album-art payloads have a
        // separate transfer in upstream KDE Connect and are not advertised or downloaded here.
        if (packet.payloadSize != null || packet.payloadTransferInfo != null) return null
        val body = packet.body
        return when (packet.type) {
            PING -> ArchMediaUpdate.Ping(displayText(body["message"]))
            BATTERY -> decodeBattery(body)
            MEDIA -> decodeMedia(body)
            else -> null
        }
    }

    private fun decodeBattery(body: Map<String, Any?>): ArchMediaUpdate? {
        if (body["request"] == true && !body.containsKey("currentCharge")) return ArchMediaUpdate.BatteryRequest
        return when (val charge = int(body["currentCharge"]) ?: return null) {
            -1 -> ArchMediaUpdate.Battery(null, null)
            in 0..100 -> ArchMediaUpdate.Battery(charge, body["isCharging"] as? Boolean)
            else -> null
        }
    }

    private fun decodeMedia(body: Map<String, Any?>): ArchMediaUpdate? {
        if (body.containsKey("playerList")) {
            val raw = body["playerList"] as? List<*> ?: return null
            if (raw.size > 32) return null
            val players = LinkedHashSet<String>(raw.size)
            for (entry in raw) {
                val id = entry as? String ?: return null
                if (!validPlayerId(id) || !players.add(id)) return null
            }
            return ArchMediaUpdate.Players(players.toList())
        }

        val id = body["player"] as? String ?: return null
        if (!validPlayerId(id)) return null
        val patch = ArchMediaPatch(
            id = id,
            title = displayText(body["title"]) ?: displayText(body["nowPlaying"]),
            artist = displayText(body["artist"]),
            playing = body["isPlaying"] as? Boolean,
            volume = int(body["volume"])?.takeIf { it in 0..100 },
            hasVolume = body.containsKey("volume"),
            canPlay = body["canPlay"] as? Boolean,
            canPause = body["canPause"] as? Boolean,
            canNext = body["canGoNext"] as? Boolean,
            canPrevious = body["canGoPrevious"] as? Boolean,
            position = body["pos"].asExactLong()?.takeIf { it in 0..Int.MAX_VALUE.toLong() },
            length = body["length"].asExactLong()?.takeIf { it in 0..Int.MAX_VALUE.toLong() },
            canSeek = body["canSeek"] as? Boolean,
        )
        return ArchMediaUpdate.Player(patch)
    }

    private fun int(value: Any?): Int? = when (value) {
        is Int -> value
        is Long -> value.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }?.toInt()
        else -> null
    }

    private fun validPlayerId(id: String): Boolean = id.length in 1..160 && id.isNotBlank() &&
        id.none { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }

    private fun displayText(value: Any?): String? = (value as? String)?.take(256)?.mapNotNull {
        when {
            it.isISOControl() -> ' '
            Character.getType(it) == Character.FORMAT.toInt() -> null
            else -> it
        }
    }?.joinToString("")
}

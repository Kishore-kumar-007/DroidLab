package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withTimeoutOrNull

internal class AudioExchange(
    val packets: ReceiveChannel<AudioPacket>,
    private val send: suspend (AudioPacket) -> Unit,
    private val observe: (AudioPacket) -> Unit,
) {
    private var next = 1

    fun sequence(): Int = next.also { next = if (it == 0xbf) 1 else it + 1 }

    suspend fun request(packet: AudioPacket, timeout: Long = 1500): AudioPacket? {
        send(packet)
        return withTimeoutOrNull(timeout) { awaitReply(packet) }
    }

    suspend fun write(packet: AudioPacket) = send(packet)

    suspend fun receive(): AudioPacket = packets.receive().also(observe)

    private suspend fun awaitReply(request: AudioPacket): AudioPacket {
        val command = request.command or 0x8000
        while (true) {
            val packet = receive()
            if (packet.command == command && packet.sequence == request.sequence) return packet
        }
    }
}

internal enum class AudioBatteryFreshness { Live, LastKnown, Stale }

internal data class AudioBatteryLevel(
    val percent: Int,
    val charging: Boolean,
    val stale: Boolean = false,
    val observedAtMillis: Long,
) {
    fun freshness(nowMillis: Long): AudioBatteryFreshness = when {
        stale || nowMillis - observedAtMillis >= AUDIO_BATTERY_STALE_MS -> AudioBatteryFreshness.Stale
        nowMillis - observedAtMillis >= 120_000L -> AudioBatteryFreshness.LastKnown
        else -> AudioBatteryFreshness.Live
    }
}

internal const val AUDIO_BATTERY_STALE_MS = 7 * 60_000L

internal data class AudioBattery(
    val left: AudioBatteryLevel? = null,
    val right: AudioBatteryLevel? = null,
    val case: AudioBatteryLevel? = null,
) {
    fun merge(levels: Map<AudioPart, AudioBatteryReading?>, observedAtMillis: Long): AudioBattery {
        fun read(part: AudioPart, previous: AudioBatteryLevel?): AudioBatteryLevel? = when {
            part !in levels -> previous
            else -> levels[part]?.let {
                AudioBatteryLevel(it.percent, it.charging, observedAtMillis = observedAtMillis)
            } ?: previous?.copy(stale = true)
        }
        return AudioBattery(read(AudioPart.LEFT, left), read(AudioPart.RIGHT, right), read(AudioPart.CASE, case))
    }

    fun expire(nowMillis: Long): AudioBattery = each {
        if (it.freshness(nowMillis) == AudioBatteryFreshness.Stale) it.copy(stale = true) else it
    }

    fun stale(): AudioBattery = each { it.copy(stale = true) }

    private fun each(change: (AudioBatteryLevel) -> AudioBatteryLevel) =
        AudioBattery(left?.let(change), right?.let(change), case?.let(change))
}

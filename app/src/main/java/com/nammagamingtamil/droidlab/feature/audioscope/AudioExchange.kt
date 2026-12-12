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

internal data class AudioBatteryLevel(val percent: Int, val charging: Boolean, val stale: Boolean = false)
internal data class AudioBattery(
    val left: AudioBatteryLevel? = null,
    val right: AudioBatteryLevel? = null,
    val case: AudioBatteryLevel? = null,
) {
    fun merge(levels: Map<AudioPart, AudioBatteryReading?>): AudioBattery {
        fun read(part: AudioPart, previous: AudioBatteryLevel?): AudioBatteryLevel? =
            if (part in levels) levels[part]?.let { AudioBatteryLevel(it.percent, it.charging) }
            else previous?.copy(stale = true)
        return AudioBattery(read(AudioPart.LEFT, left), read(AudioPart.RIGHT, right), read(AudioPart.CASE, case))
    }

    fun stale(): AudioBattery = merge(emptyMap())
}

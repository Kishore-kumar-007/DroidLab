/*
 * KDE Connect SystemVolumePlugin packet adaptation.
 * SPDX-FileCopyrightText: 2018 Nicolas Fella <nicolas.fella@gmx.de>
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.nammagamingtamil.droidlab.feature.archlink

internal data class ArchSink(val name: String, val description: String, val volume: Int,
    val maximum: Int, val muted: Boolean, val default: Boolean)

internal object ArchSystemVolume {
    const val IN = "kdeconnect.systemvolume"
    const val OUT = "kdeconnect.systemvolume.request"

    fun request() = ArchPacket(OUT, mapOf("requestSinks" to true))

    fun volume(sink: ArchSink, percent: Int) =
        ArchPacket(OUT, mapOf("name" to sink.name, "volume" to
            ((sink.maximum.toLong() * percent.coerceIn(0, 100) + 50) / 100)))

    fun mute(sink: ArchSink) = ArchPacket(OUT, mapOf("name" to sink.name, "muted" to !sink.muted))

    fun update(current: List<ArchSink>, packet: ArchPacket): List<ArchSink> {
        val body = packet.body
        if (packet.type != IN || packet.payloadSize != null) return current
        if ("sinkList" in body) {
            val list = body["sinkList"] as? List<*> ?: return current
            if (list.size > 64) return current
            return list.mapNotNull { value ->
                val sink = value as? Map<*, *> ?: return@mapNotNull null
                val name = (sink["name"] as? String)
                    ?.takeIf { it.isNotBlank() && it.length <= 256 && it.none(::isUnsafeArchChar) }
                    ?: return@mapNotNull null
                val max = units(sink["maxVolume"], 1) ?: return@mapNotNull null
                val volume = units(sink["volume"]) ?: return@mapNotNull null
                val desc = (sink["description"] as? String)?.let { sanitizeArchText(it, 160) }?.ifEmpty { name } ?: name
                ArchSink(name, desc, volume, max, sink["muted"] == true, sink["enabled"] == true)
            }.distinctBy(ArchSink::name)
        }
        val name = body["name"] as? String ?: return current
        if (current.none { it.name == name }) return current
        return current.map { sink ->
            if (sink.name == name) sink.copy(
                volume = units(body["volume"]) ?: sink.volume,
                muted = body["muted"] as? Boolean ?: sink.muted,
                default = body["enabled"] as? Boolean ?: sink.default,
            ) else if (body["enabled"] == true) sink.copy(default = false) else sink
        }
    }

    private fun units(value: Any?, minimum: Int = 0): Int? =
        (value as? Number)?.toDouble()?.takeIf { it in minimum.toDouble()..1_000_000.0 }
            ?.let { kotlin.math.round(it).toInt() }
}

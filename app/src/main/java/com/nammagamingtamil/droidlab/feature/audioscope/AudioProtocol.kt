/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Adapted from QuickBuds v6.5.1 core/src/cmd.rs, core/src/msg.rs,
 * docs/OPPO-PROTOCOL.md, and the realme Buds Air7 model profile.
 * QuickBuds copyright (C) 2026 spizganed and contributors.
 */
package com.nammagamingtamil.droidlab.feature.audioscope

import java.io.ByteArrayOutputStream

internal enum class AudioPart { LEFT, RIGHT, CASE }

internal data class AudioBatteryReading(val percent: Int, val charging: Boolean)

// Air7's generic ANC and Deep are both slot 3. Reports identify the mode by its bit.
internal enum class AudioNoise(val slot: Int) {
    NORMAL(0), TRANSPARENCY(1), ANC(3), LIGHT(2), MEDIUM(4), DEEP(3), SMART(5),
}

internal enum class AudioPreset(val slot: Int) {
    NATURAL(0), BASS_BOOST(1), CLEAR_VOCALS(2), CLEAR_BASS(3),
}

internal enum class AudioToggle(val wireId: Int) {
    WEAR(0x04), GAME(0x06), VOICE(0x09), DUAL(0x11), HI_RES(0x18), WIND(0x1A), SPATIAL(0x1B),
}

internal enum class AudioCodec(val wireId: Int, val displayName: String) {
    SBC(1, "SBC"), AAC(2, "AAC"), LDAC(3, "LDAC"), APTX(4, "aptX"),
    APTX_HD(5, "aptX HD"), APTX_ADAPTIVE(6, "aptX Adaptive"), LHDC(7, "LHDC"), LHDC_V5(8, "LHDC 5.0");

    val allowsHighQuality: Boolean get() = this == LHDC_V5 || this == LHDC || this == LDAC
}

internal class AudioCapabilities(private val bits: ByteArray = byteArrayOf()) {
    val noise get() = supports(0x0404)
    val equalizer get() = supports(0x0406)
    val switches get() = supports(0x0403)
    val wear get() = supports(0x0109)
    val find get() = supports(0x0400)
    val dualHostState get() = supports(0x0413)
    val gameFeatureId get() = if (supports(0x0423)) 0x28 else AudioToggle.GAME.wireId

    fun supports(command: Int): Boolean {
        val bit = when (command) {
            0x0100, 0x0103, 0x0106, 0x010D, 0x0200, 0x0201 -> return true
            0x0105 -> 0
            0x0108, 0x0401 -> 3
            0x0109 -> 4
            0x0400 -> 5
            0x0403 -> 7
            0x010C, 0x0404 -> 8
            0x010F, 0x0406 -> 10
            0x0114 -> 17
            0x0205 -> 22
            0x0413 -> 27
            0x0112 -> 29
            0x0122, 0x0418 -> 34
            0x0123 -> 37
            0x041E -> 43
            0x012A, 0x0422 -> 47
            0x012B, 0x0423 -> 49
            0x012C -> 54
            0x012F -> 56
            else -> return false
        }
        return bit / 8 < bits.size && bits.u8(bit / 8) and (1 shl (bit % 8)) != 0
    }
}

internal sealed interface AudioUpdate {
    data class Bitmap(val capabilities: AudioCapabilities) : AudioUpdate
    data class Product(val id: Int) : AudioUpdate
    data class OfferedEvents(val codes: Set<Int>) : AudioUpdate
    data class Battery(val levels: Map<AudioPart, AudioBatteryReading?>) : AudioUpdate
    data class Wearing(val values: Map<AudioPart, Int>) : AudioUpdate
    data class Gestures(val table: AudioGestureTable) : AudioUpdate
    data class Noise(val mode: AudioNoise?) : AudioUpdate
    data class SmartLevel(val mode: AudioNoise?) : AudioUpdate
    data class Equalizer(val preset: AudioPreset?) : AudioUpdate
    data class Switches(val values: Map<AudioToggle, Boolean>) : AudioUpdate
    data class WriteResult(val status: Int) : AudioUpdate
    data class Firmware(val version: String) : AudioUpdate
    data class ReportedCodec(val codec: AudioCodec?) : AudioUpdate
    data class OfferedCodecs(val codecs: Set<AudioCodec>) : AudioUpdate
}

internal object AudioProtocol {
    const val MODEL_ID = 0x064812
    private val supportedEvents = listOf(1, 2, 3, 5)
    // QuickBuds sorts the Air7 profile IDs and adds the options declared by its flags.
    private val statusIds = octets(0x04, 0x05, 0x06, 0x09, 0x11, 0x18, 0x1A, 0x1B, 0x1D, 0x26, 0x28)

    fun encode(packet: AudioPacket): ByteArray {
        require(packet.command in 0..0xFFFF && packet.sequence in 0..0xFF)
        val length = 7 + packet.payload.size
        require(length <= MAX_FRAME)
        val prefix = if (length < 128) octets(SYNC, length) else octets(SYNC, (length and 0x7F) or 0x80, length shr 7)
        val payloadSize = packet.payload.size
        return prefix + octets(0, 0, packet.command, packet.command shr 8, packet.sequence, payloadSize, payloadSize shr 8) + packet.payload
    }

    fun handshake(seq: Int) = AudioPacket(0x0100, seq)
    fun identify(seq: Int) = AudioPacket(0x0103, seq)
    fun offeredEvents(seq: Int) = AudioPacket(0x0200, seq)

    fun subscriptions(seq: Int, caps: AudioCapabilities, offered: Set<Int>?): List<AudioPacket> {
        val events = supportedEvents.filter { it in (offered ?: setOf(1, 2, 3)) }
        if (events.isEmpty()) return emptyList()
        if (caps.supports(0x0205)) {
            return listOf(AudioPacket(0x0205, seq, octets(events.size, *events.toIntArray())))
        }
        return events.mapIndexed { index, event -> AudioPacket(0x0201, nextSequence(seq, index), octets(event)) }
    }

    fun reads(seq: Int, caps: AudioCapabilities): List<AudioPacket> {
        val requested = listOf(switchRead(seq), noiseRead(seq), smartLevelRead(seq), batteryRead(seq),
            wearingRead(seq), gestureRead(seq), firmwareRead(seq), eqRead(seq), offeredCodecsRead(seq), codecRead(seq))
        return requested.filter { caps.supports(it.command) }.mapIndexed { index, packet ->
            packet.copy(sequence = nextSequence(seq, index))
        }
    }

    fun noiseRead(seq: Int) = AudioPacket(0x010C, seq, octets(1, 1))
    fun smartLevelRead(seq: Int) = AudioPacket(0x010C, seq, octets(4, 1))
    fun batteryRead(seq: Int) = AudioPacket(0x0106, seq)
    fun wearingRead(seq: Int) = AudioPacket(0x0109, seq)
    fun gestureRead(seq: Int) = AudioPacket(0x0108, seq)
    fun firmwareRead(seq: Int) = AudioPacket(0x0105, seq)
    fun eqRead(seq: Int) = AudioPacket(0x010F, seq)
    fun offeredCodecsRead(seq: Int) = AudioPacket(0x0123, seq)
    fun codecRead(seq: Int) = AudioPacket(0x0114, seq)
    fun switchRead(seq: Int, toggle: AudioToggle? = null, caps: AudioCapabilities? = null): AudioPacket {
        val ids = if (toggle == null) statusIds else octets(5, wireId(toggle, caps))
        return AudioPacket(0x010D, seq, octets(ids.size) + ids)
    }

    fun noiseWrite(seq: Int, mode: AudioNoise) = AudioPacket(0x0404, seq, octets(1, 1, 1 shl mode.slot))
    fun eqWrite(seq: Int, preset: AudioPreset) = AudioPacket(0x0406, seq, octets(preset.slot))
    fun switchWrite(seq: Int, toggle: AudioToggle, on: Boolean, caps: AudioCapabilities? = null) =
        AudioPacket(0x0403, seq, octets(wireId(toggle, caps), bit(on)))

    fun gestureWrite(seq: Int, table: AudioGestureTable, part: AudioPart, tap: AudioTapGesture, action: AudioGestureAction) =
        table.replace(part, tap, action)?.let { AudioPacket(0x0401, seq, it) }
    fun findWrite(seq: Int, on: Boolean) = AudioPacket(0x0400, seq, octets(bit(on)))
    fun dualHostState(seq: Int, enabled: Boolean) = AudioPacket(0x0413, seq, octets(8, 0, bit(!enabled)))
    fun spatialSourceBuds(seq: Int) = AudioPacket(0x041E, seq, octets(0))

    fun batch(seq: Int, requests: List<AudioPacket>): AudioPacket {
        require(requests.size in 1..255 && requests.all { it.command in 0x0100..0x012E })
        val out = ByteArrayOutputStream()
        out.write(requests.size)
        for (request in requests) {
            val length = request.payload.size
            require(length <= MAX_FRAME - out.size() - 11)
            out.write(octets(request.command, request.command shr 8, length, length shr 8))
            out.write(request.payload)
        }
        return AudioPacket(0x012F, seq, out.toByteArray())
    }

    fun batchReplies(packet: AudioPacket): List<AudioPacket> {
        val payload = packet.payload
        if (packet.command != 0x812F || payload.size < 2 || payload.u8(0) != 0) return emptyList()
        val replies = ArrayList<AudioPacket>(payload.u8(1))
        var offset = 2
        repeat(payload.u8(1)) {
            if (payload.size - offset < 4) return emptyList()
            val command = payload.u16(offset)
            val length = payload.u16(offset + 2)
            offset += 4
            if (length > payload.size - offset || command !in 0x0100..0x012E) return emptyList()
            val next = offset + length
            replies += AudioPacket(command or 0x8000, packet.sequence, payload.copyOfRange(offset, next))
            offset = next
        }
        return replies
    }

    fun decode(packet: AudioPacket): AudioUpdate? = decode(packet, null)

    fun decode(packet: AudioPacket, caps: AudioCapabilities?): AudioUpdate? {
        val data = packet.payload
        if (data.isEmpty()) return null
        val first = data.u8(0)
        val reply = first == 0 && data.size >= 2
        return when (packet.command) {
            0x8100 -> if (reply) AudioUpdate.Bitmap(AudioCapabilities(data.copyOfRange(1, data.size))) else null
            0x8103 -> if (first == 0 && data.size >= 4) AudioUpdate.Product(data.u16(1) or (data.u8(3) shl 16)) else null
            0x8105 -> if (reply) firmware(data) else null
            0x8200 -> if (reply && data.u8(1) <= data.size - 2) {
                AudioUpdate.OfferedEvents((2 until 2 + data.u8(1)).map(data::u8).toSet())
            } else null
            0x8106 -> if (reply) battery(data, 1) else null
            0x8108 -> AudioGestureTable.parse(data)?.let(AudioUpdate::Gestures)
            0x8109 -> wearing(data, if (first == 0) 1 else 0)
            0x810C -> if (reply) noise(data, 1) else null
            0x810D -> if (reply) switches(data, 1, caps) else null
            0x810F -> if (reply) AudioUpdate.Equalizer(eqPreset(data.u8(1))) else null
            0x8114 -> if (reply) AudioUpdate.ReportedCodec(AudioCodec.entries.firstOrNull { it.wireId == data.u8(1) }) else null
            0x8123 -> if (reply && data.size >= 3) {
                val mask = data.u16(1)
                val codecs = AudioCodec.entries.filterTo(linkedSetOf()) { mask and (1 shl (it.wireId - 1)) != 0 }
                if (AudioCodec.LHDC_V5 in codecs) codecs.remove(AudioCodec.LHDC)
                AudioUpdate.OfferedCodecs(codecs)
            } else null
            0x0204 -> broadcast(data)
            0x0503 -> switches(data, 0, caps)
            0x0504 -> AudioUpdate.Equalizer(eqPreset(first))
            0x8400, 0x8401, 0x8403, 0x8404, 0x8406, 0x8413, 0x841E -> AudioUpdate.WriteResult(first)
            else -> null
        }
    }

    private fun firmware(data: ByteArray): AudioUpdate.Firmware? {
        val fields = data.copyOfRange(2, data.size).toString(Charsets.UTF_8).split(',')
        val count = data.u8(1)
        if (count == 0 || count * 3 > fields.size) return null
        val parts = fields.take(count * 3).chunked(3).filter { it[1] == "2" }
        val version = parts.map { it[2] }.takeIf { values ->
            values.isNotEmpty() && values.all { it.length in 1..12 && it.all(Char::isDigit) }
        } ?: return null
        return AudioUpdate.Firmware(version.joinToString("."))
    }

    private fun broadcast(data: ByteArray): AudioUpdate? = when (data.u8(0)) {
        1 -> battery(data, 1)
        2 -> wearing(data, 1)
        3 -> noise(data, 1)
        5 -> data.getOrNull(1)?.let { bool(it.toInt() and 0xFF) }
            ?.let { AudioUpdate.Switches(mapOf(AudioToggle.GAME to it)) }
        else -> null
    }

    private fun battery(bytes: ByteArray, start: Int): AudioUpdate.Battery? {
        val values = partValues(bytes, start) ?: return null
        return AudioUpdate.Battery(values.mapValues { (_, raw) ->
            val percentage = raw and 0x7F
            if (percentage in 1..100) AudioBatteryReading(percentage, raw and 0x80 != 0) else null
        })
    }

    private fun wearing(bytes: ByteArray, start: Int): AudioUpdate.Wearing? =
        partValues(bytes, start)?.let { AudioUpdate.Wearing(it.mapValues { (_, value) -> value and 7 }) }

    private fun partValues(data: ByteArray, start: Int): Map<AudioPart, Int>? {
        if (start >= data.size) return null
        val count = data.u8(start)
        if (count !in 1..AudioPart.entries.size || count * 2 > data.size - start - 1) return null
        val values = mutableMapOf<AudioPart, Int>()
        repeat(count) { index ->
            val position = start + 1 + index * 2
            val part = AudioPart.entries.getOrNull(data.u8(position) - 1) ?: return null
            if (values.put(part, data.u8(position + 1)) != null) return null
        }
        return values
    }

    private fun noise(data: ByteArray, start: Int): AudioUpdate? {
        if (data.size - start !in 3..6 || data.u8(start + 1) != 1) return null
        val mask = (start + 2 until data.size).fold(0) { value, index ->
            value or (data.u8(index) shl (8 * (index - start - 2)))
        }
        val mode = AudioNoise.entries.firstOrNull { it != AudioNoise.ANC && (1 shl it.slot) == mask }
        return when (data.u8(start)) {
            1 -> AudioUpdate.Noise(mode)
            4 -> AudioUpdate.SmartLevel(mode)
            else -> null
        }
    }

    private fun switches(data: ByteArray, start: Int, caps: AudioCapabilities?): AudioUpdate.Switches? {
        val count = data.u8(start)
        if (count * 2 > data.size - start - 1) return null
        val result = mutableMapOf<AudioToggle, Boolean>()
        repeat(count) { index ->
            val offset = start + 1 + index * 2
            val toggle = AudioToggle.entries.firstOrNull { wireId(it, caps) == data.u8(offset) }
            val value = bool(data.u8(offset + 1))
            if (toggle != null && value != null) {
                if (result.put(toggle, value) != null) return null
            }
        }
        return AudioUpdate.Switches(result)
    }

    private fun eqPreset(slot: Int) = AudioPreset.entries.firstOrNull { it.slot == slot }
    private fun wireId(toggle: AudioToggle, caps: AudioCapabilities?) =
        if (toggle == AudioToggle.GAME) caps?.gameFeatureId ?: toggle.wireId else toggle.wireId
    private fun bit(value: Boolean) = if (value) 1 else 0
    private fun bool(value: Int) = when (value) { 0 -> false; 1 -> true; else -> null }
    private fun nextSequence(start: Int, offset: Int) = (start + offset) % 0xFF
}

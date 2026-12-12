/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Adapted from QuickBuds v6.5.1, core/src/cmd.rs, core/src/msg.rs,
 * and the model-specific action masks used by GestureConfig.kt.
 * QuickBuds copyright (C) 2026 spizganed and contributors.
 */
package com.nammagamingtamil.droidlab.feature.audioscope

internal enum class AudioGestureAction(val function: Int, val supportBit: Int) {
    NONE(0x00, 512),
    PLAY_PAUSE(0x01, 4),
    PREVIOUS_TRACK(0x05, 32),
    NEXT_TRACK(0x06, 64),
    VOLUME_UP(0x0B, 8),
    VOLUME_DOWN(0x0C, 16),
    GAME_MODE(0x11, 8192),
}

internal enum class AudioTapGesture(val code: Int, private val supportMask: Int) {
    DOUBLE(2, 581),
    TRIPLE(3, 8825);

    val choices: List<AudioGestureAction> get() = AudioGestureAction.entries.filter {
        supportMask and it.supportBit != 0
    }
}

internal class AudioGestureTable private constructor(private val bytes: ByteArray) {
    fun hasSlot(part: AudioPart, tap: AudioTapGesture) = functionOffset(part, tap) != null

    fun value(part: AudioPart, tap: AudioTapGesture): AudioGestureAction? {
        val offset = functionOffset(part, tap) ?: return null
        return AudioGestureAction.entries.firstOrNull { it.function == bytes.u8(offset) }
    }

    fun replace(part: AudioPart, tap: AudioTapGesture, action: AudioGestureAction): ByteArray? {
        if (action !in tap.choices) return null
        val offset = functionOffset(part, tap) ?: return null
        // The protocol writes the entire table. Preserve call, hold and unknown entries verbatim.
        return bytes.copyOf().also { it[offset] = action.function.toByte() }
    }

    private fun functionOffset(part: AudioPart, tap: AudioTapGesture): Int? {
        val side = when (part) {
            AudioPart.LEFT -> 1
            AudioPart.RIGHT -> 2
            AudioPart.CASE -> return null
        }
        var found = -1
        for (offset in 1 until bytes.size step 4) {
            if (bytes.u8(offset + 1) != 1 || bytes.u8(offset + 2) != tap.code) continue
            // A shared primary slot could override the per-side change. Leave that table untouched.
            if (bytes.u8(offset) == 4) return null
            if (bytes.u8(offset) == side) found = offset + 3
        }
        return found.takeIf { it >= 0 }
    }

    companion object {
        fun parse(payload: ByteArray): AudioGestureTable? {
            if (payload.size < 2 || payload.u8(0) != 0) return null
            val count = payload.u8(1)
            if (count !in 1..64 || payload.size != 2 + count * 4) return null
            val slots = HashSet<Int>(count)
            for (offset in 2 until payload.size step 4) {
                val key = payload.u16(offset) or (payload.u8(offset + 2) shl 16)
                if (!slots.add(key)) return null
            }
            return AudioGestureTable(payload.copyOfRange(1, payload.size))
        }
    }
}

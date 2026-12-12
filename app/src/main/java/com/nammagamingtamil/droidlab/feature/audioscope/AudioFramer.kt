/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Adapted from QuickBuds v6.5.1, core/src/wire.rs.
 * QuickBuds copyright (C) 2026 spizganed and contributors.
 */
package com.nammagamingtamil.droidlab.feature.audioscope

internal data class AudioPacket(val command: Int, val sequence: Int, val payload: ByteArray = byteArrayOf()) {
    val requestCommand: Int get() = command and 0x7FFF
}

/** One reader per RFCOMM connection. Bluetooth read boundaries are independent of frame boundaries. */
internal class AudioFramer {
    private val frame = ByteArray(MAX_FRAME)
    private val assembled = ByteArray(MAX_FRAME)
    private var started = false
    private var readingLength = false
    private var lengthOctets = 0
    private var frameLength = 0
    private var received = 0
    private var assembledLength = 0
    private var nextSlice = 0

    fun feed(bytes: ByteArray, count: Int = bytes.size): List<AudioPacket> = buildList {
        require(count in 0..bytes.size)
        for (offset in 0 until count) {
            val value = bytes.u8(offset)
            if (!started) {
                if (value == SYNC) beginFrame()
                continue
            }
            if (readingLength) {
                frameLength = frameLength or ((value and 0x7F) shl (7 * lengthOctets++))
                if (value and 0x80 == 0 && frameLength in 2..MAX_FRAME) {
                    readingLength = false
                } else if (value and 0x80 == 0 || lengthOctets == 3) {
                    started = false
                    nextSlice = 0
                    if (value == SYNC) beginFrame()
                }
                continue
            }
            frame[received++] = value.toByte()
            if (received == frameLength) {
                started = false
                decodeFrame()?.let(::add)
            }
        }
    }

    private fun beginFrame() {
        started = true
        readingLength = true
        lengthOctets = 0
        frameLength = 0
        received = 0
    }

    private fun decodeFrame(): AudioPacket? {
        val slice = frame.u8(0)
        if (frame[1] != 0.toByte() || slice !in 0..3) {
            nextSlice = 0
            return null
        }
        if (slice == 0) {
            nextSlice = 0
            return parseMessage(frame, 2, frameLength)
        }
        if (frameLength < 4) {
            nextSlice = 0
            return null
        }
        val sequence = frame.u8(2)
        if (slice == 1) {
            nextSlice = 0
            if (sequence != 0) return null
            assembledLength = 0
        } else if (nextSlice == 0 || nextSlice != sequence) {
            nextSlice = 0
            return null
        }
        val bytes = frameLength - 3
        if (bytes > assembled.size - assembledLength) {
            nextSlice = 0
            return null
        }
        frame.copyInto(assembled, assembledLength, 3, frameLength)
        assembledLength += bytes
        if (slice != 3) {
            nextSlice = sequence + 1
            return null
        }
        nextSlice = 0
        return parseMessage(assembled, 0, assembledLength)
    }

    private fun parseMessage(bytes: ByteArray, start: Int, end: Int): AudioPacket? {
        val header = start + 5
        if (end < header || bytes.u16(start + 3) != end - header) return null
        return AudioPacket(bytes.u16(start), bytes.u8(start + 2), bytes.copyOfRange(header, end))
    }
}

internal const val MAX_FRAME = 4096
internal const val SYNC = 0xAA

internal fun ByteArray.u8(index: Int): Int = this[index].toInt() and 0xFF
internal fun ByteArray.u16(index: Int): Int = u8(index) or (u8(index + 1) shl 8)
internal fun octets(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

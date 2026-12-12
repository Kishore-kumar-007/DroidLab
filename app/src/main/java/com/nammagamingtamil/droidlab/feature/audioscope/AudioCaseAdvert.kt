/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Advertisement parsing adapted from QuickBuds v6.5.1 FastPairAdvert.kt.
 * QuickBuds copyright (C) 2026 spizganed and contributors.
 */
package com.nammagamingtamil.droidlab.feature.audioscope

internal object AudioCaseAdvert {
    val companyIds = listOf(0x079A, 0x072F)
    const val fastPairService = "0000fe2c-0000-1000-8000-00805f9b34fb"

    fun readCase(
        pairedAddress: String,
        senderAddress: String,
        oppo: ByteArray? = null,
        fastPair: ByteArray? = null,
    ): AudioBatteryReading? {
        // Model or left/right battery equality alone cannot distinguish two pairs of the same model.
        if (!pairedAddress.equals(senderAddress, ignoreCase = true)) return null
        return oppo?.let(::manufacturerCase) ?: fastPair?.let(::fastPairCase)
    }

    private fun manufacturerCase(data: ByteArray): AudioBatteryReading? {
        if (data.size < 7 || data.u8(6) != 0x98) return null
        val product = data.u8(0) or (data.u8(1) shl 8) or (data.u8(2) shl 16)
        val flags = data.u8(3) or (data.u8(4) shl 8)
        if (product != AudioProtocol.MODEL_ID || flags and 0x11 != 0x11) return null
        var index = 9
        if (flags and 2 != 0) index++
        if (flags and 4 != 0) index += 6
        if (flags and 8 != 0) index++
        val value = data.getOrNull(index)?.toInt()?.and(255) ?: return null
        val percent = value shr 1
        return if (value and 1 == 1 && percent <= 100) AudioBatteryReading(percent, false) else null
    }

    private fun fastPairCase(data: ByteArray): AudioBatteryReading? {
        var index = 1
        while (index < data.size) {
            val field = data.u8(index++)
            val length = field shr 4
            if (length > data.size - index) return null
            if (length == 3 && (field and 0x0f) in 3..4) {
                val value = data.u8(index + 2)
                val percent = value and 0x7f
                return if (percent <= 100) AudioBatteryReading(percent, value and 0x80 != 0) else null
            }
            index += length
        }
        return null
    }
}

/*
 * KDE Connect v8 verification code and pairing wire semantics adaptation.
 * SPDX-FileCopyrightText: 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.nammagamingtamil.droidlab.feature.archlink

import java.security.MessageDigest

internal enum class ArchPairDirection { Incoming, Outgoing }

internal data class ArchPendingPair(
    val direction: ArchPairDirection,
    val timestamp: Long,
    val startedAt: Long,
    val confirmed: Boolean = false,
    val acceptedByPeer: Boolean = false,
)

internal sealed interface ArchPairEvent {
    data object None : ArchPairEvent
    /** Transport should persist the quarantined certificate before enabling any plugins. */
    data class Trust(val signal: ArchPacket?) : ArchPairEvent
    /** Valid only on a connection authenticated against the existing pin. */
    data object RemoveTrust : ArchPairEvent
}

/** One pairing state machine per authenticated TLS connection, serialized by the service. */
internal class ArchPairing {
    var pending: ArchPendingPair? = null
        private set

    fun request(nowSeconds: Long): ArchPacket? {
        if (pending != null || nowSeconds <= 0) return null
        pending = ArchPendingPair(ArchPairDirection.Outgoing, nowSeconds, nowSeconds)
        return pairSignal(true, nowSeconds)
    }

    fun receive(packet: ArchPacket, nowSeconds: Long, isTrusted: Boolean): ArchPairEvent {
        if (packet.type != ARCH_PAIR || packet.payloadSize != null) return ArchPairEvent.None
        val pair = packet.body["pair"] as? Boolean ?: return ArchPairEvent.None
        if (!pair) {
            pending = null
            return if (isTrusted) ArchPairEvent.RemoveTrust else ArchPairEvent.None
        }
        if (isTrusted || nowSeconds <= 0 || expired(nowSeconds)) return ArchPairEvent.None
        val current = pending
        if ("timestamp" in packet.body) {
            val timestamp = packet.body["timestamp"].asExactLong() ?: return ArchPairEvent.None
            if (current == null && timestamp > 0 && timestamp in (nowSeconds - 1800)..(nowSeconds + 1800)) {
                pending = ArchPendingPair(ArchPairDirection.Incoming, timestamp, nowSeconds)
            }
            return ArchPairEvent.None
        }
        if (current?.direction != ArchPairDirection.Outgoing) return ArchPairEvent.None
        if (current.confirmed) {
            pending = null
            return ArchPairEvent.Trust(null)
        }
        pending = current.copy(acceptedByPeer = true)
        return ArchPairEvent.None
    }

    fun confirm(code: String, localKey: ByteArray, peerKey: ByteArray, nowSeconds: Long): ArchPairEvent {
        if (expired(nowSeconds)) return ArchPairEvent.None
        val current = pending ?: return ArchPairEvent.None
        val expected = archVerificationCode(localKey, peerKey, current.timestamp)
        val supplied = code.trim().uppercase()
        if (supplied.length != 8 || !MessageDigest.isEqual(expected.toByteArray(), supplied.toByteArray())) {
            return ArchPairEvent.None
        }
        if (current.direction == ArchPairDirection.Incoming) {
            pending = null
            return ArchPairEvent.Trust(pairSignal(true))
        }
        if (current.acceptedByPeer) {
            pending = null
            return ArchPairEvent.Trust(null)
        }
        pending = current.copy(confirmed = true)
        return ArchPairEvent.None
    }

    fun cancel(): ArchPacket? {
        if (pending == null) return null
        pending = null
        return pairSignal(false)
    }

    fun expire(nowSeconds: Long): ArchPacket? = if (expired(nowSeconds)) cancel() else null

    private fun expired(nowSeconds: Long): Boolean {
        val current = pending ?: return false
        val lifetime = if (current.direction == ArchPairDirection.Incoming) 25 else 30
        return nowSeconds < current.startedAt || nowSeconds - current.startedAt >= lifetime
    }
}

internal fun pairSignal(pair: Boolean, timestamp: Long? = null): ArchPacket = ArchPacket(ARCH_PAIR, buildMap {
    put("pair", pair)
    if (timestamp != null) put("timestamp", timestamp)
})

internal fun archVerificationCode(localKey: ByteArray, peerKey: ByteArray, timestamp: Long): String {
    val keys = if (compareKeys(localKey, peerKey) >= 0) localKey to peerKey else peerKey to localKey
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(keys.first)
    digest.update(keys.second)
    val hash = digest.digest(timestamp.toString().toByteArray(Charsets.US_ASCII))
    val hex = "0123456789ABCDEF"
    return buildString(8) {
        for (byte in hash.take(4)) {
            val value = byte.toInt() and 255
            append(hex[value ushr 4])
            append(hex[value and 15])
        }
    }
}


private fun compareKeys(left: ByteArray, right: ByteArray): Int {
    for (index in 0 until minOf(left.size, right.size)) {
        val difference = (left[index].toInt() and 255) - (right[index].toInt() and 255)
        if (difference != 0) return difference
    }
    return left.size.compareTo(right.size)
}

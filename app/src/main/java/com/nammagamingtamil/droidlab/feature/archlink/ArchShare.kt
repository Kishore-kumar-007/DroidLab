/*
 * Text and URL packet adaptation from KDE Connect Android SharePlugin.kt.
 * SPDX-FileCopyrightText: 2026 Albert Vaca Cintora <albertvaka@gmail.com>
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.nammagamingtamil.droidlab.feature.archlink

import java.net.URI

internal object ArchShare {
    const val TYPE = "kdeconnect.share.request"
    const val MAX_TEXT = 4096

    fun packet(text: String): ArchPacket? {
        if (!validText(text)) return null
        val trimmed = text.trim()
        return ArchPacket(TYPE, if (isWebUrl(trimmed)) mapOf("url" to trimmed) else mapOf("text" to text))
    }

    fun read(packet: ArchPacket): String? {
        if (packet.type != TYPE || packet.payloadSize != null || packet.payloadTransferInfo != null ||
            "filename" in packet.body || ("url" in packet.body && "text" in packet.body)) return null
        val url = packet.body["url"] as? String
        if (url != null) return url.takeIf { validText(it) && isWebUrl(it) }
        return (packet.body["text"] as? String)?.takeIf(::validText)
    }

    private fun validText(text: String): Boolean = text.length <= MAX_TEXT && text.isNotBlank() &&
        text.none { it.isISOControl() && it !in "\t\n\r" }

    private fun isWebUrl(text: String): Boolean = runCatching {
        val uri = URI(text)
        uri.scheme?.lowercase() in setOf("http", "https") && uri.host != null && uri.userInfo == null
    }.getOrDefault(false)
}

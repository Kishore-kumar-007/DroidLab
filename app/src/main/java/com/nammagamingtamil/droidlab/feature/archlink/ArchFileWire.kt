/*
 * KDE Connect Android SharePlugin and LAN payload packet adaptation.
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.nammagamingtamil.droidlab.feature.archlink

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

internal data class ArchFileOffer(val name: String, val size: Long, val port: Int?)

internal object ArchFileWire {
    val ports = 1739..1764
    const val maxBytes = 4L * 1024 * 1024 * 1024

    fun safeName(name: String): Boolean = name.isNotBlank() && name != "." && name != ".." &&
        name.toByteArray().size <= 240 &&
        name.none { it == '/' || it == '\\' || it.isISOControl() }

    fun read(packet: ArchPacket): ArchFileOffer? {
        if (packet.type != ArchShare.TYPE || "text" in packet.body || "url" in packet.body) return null
        val name = (packet.body["filename"] as? String)?.takeIf(::safeName) ?: return null
        val size = packet.payloadSize ?: return ArchFileOffer(name, 0, null)
        val port = packet.payloadTransferInfo?.get("port").asExactLong() ?: return null
        if (size !in 0..maxBytes || port !in ports.first.toLong()..ports.last.toLong()) return null
        return ArchFileOffer(name, size, port.toInt())
    }

    fun header(name: String, size: Long, port: Int?, count: Int, total: Long): ArchPacket =
        ArchPacket(ArchShare.TYPE, mapOf("filename" to name, "numberOfFiles" to count, "totalPayloadSize" to total),
            payloadSize = port?.let { size }, payloadTransferInfo = port?.let { mapOf("port" to it) })

    fun copy(input: InputStream, output: OutputStream, size: Long, progress: (Long) -> Unit) {
        val buffer = ByteArray(64 * 1024)
        var copied = 0L
        while (copied < size) {
            val count = input.read(buffer, 0, minOf(buffer.size.toLong(), size - copied).toInt())
            if (count < 0) throw EOFException("Short payload")
            output.write(buffer, 0, count)
            copied += count
            progress(copied)
        }
        if (input.read() != -1) throw java.io.IOException("Payload exceeds announced length")
        output.flush()
    }
}

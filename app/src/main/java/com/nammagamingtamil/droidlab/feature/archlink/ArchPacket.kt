/*
 * KDE Connect v8 packet and identity schema adaptation.
 * SPDX-FileCopyrightText: 2014, 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.nammagamingtamil.droidlab.feature.archlink

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.io.StringReader
import java.io.StringWriter
import java.nio.ByteBuffer

internal const val ARCH_PROTOCOL_VERSION = 8
internal const val ARCH_IDENTITY = "kdeconnect.identity"
internal const val ARCH_PAIR = "kdeconnect.pair"
internal const val ARCH_MAX_PACKET = 64 * 1024
private const val MAX_JSON_DEPTH = 12
private val deviceIdPattern = Regex("[A-Za-z0-9_-]{32,38}")
private val packetTypePattern = Regex("kdeconnect(?:\\.[a-zA-Z0-9_-]+)+")
private val deviceTypes = setOf("desktop", "laptop", "phone", "tablet", "tv")

internal data class ArchPacket(
    val type: String,
    val body: Map<String, Any?> = emptyMap(),
    val id: Long = System.currentTimeMillis(),
    val payloadSize: Long? = null,
    val payloadTransferInfo: Map<String, Any?>? = null,
) {
    fun encode(): ByteArray {
        require(type.length <= 128 && packetTypePattern.matches(type))
        require(id >= 0 && ((payloadSize == null) == (payloadTransferInfo == null)))
        require(payloadSize == null || payloadSize >= 0)
        val target = StringWriter()
        JsonWriter(target).use { writer ->
            writer.beginObject().name("id").value(id).name("type").value(type).name("body")
            writer.putJson(body, 0)
            if (payloadSize != null) {
                writer.name("payloadSize").value(payloadSize).name("payloadTransferInfo")
                writer.putJson(payloadTransferInfo, 0)
            }
            writer.endObject()
        }
        return (target.toString() + "\n").toByteArray(Charsets.UTF_8).also {
            require(it.size <= ARCH_MAX_PACKET)
        }
    }

    companion object {
        fun decode(bytes: ByteArray): ArchPacket? {
            if (bytes.size > ARCH_MAX_PACKET) return null
            return try {
                val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
                JsonReader(StringReader(text)).use { reader ->
                    val envelope = reader.readJson(0).asObject() ?: return null
                    if (reader.peek() != JsonToken.END_DOCUMENT) return null
                    val id = envelope["id"].asExactLong()?.takeIf { it >= 0 } ?: return null
                    val type = (envelope["type"] as? String)
                        ?.takeIf { it.length <= 128 && packetTypePattern.matches(it) } ?: return null
                    val body = envelope["body"].asObject() ?: return null
                    val size = envelope["payloadSize"].asExactLong()
                    val transfer = envelope["payloadTransferInfo"].asObject()
                    val hasPayload = "payloadSize" in envelope || "payloadTransferInfo" in envelope
                    if (hasPayload && (size == null || size < 0 || transfer == null)) return null
                    ArchPacket(type, body, id, size, transfer)
                }
            } catch (_: IOException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        }
    }
}

internal fun readArchPacket(
    input: InputStream,
    maxBytes: Int = ARCH_MAX_PACKET,
    deadlineNanos: Long? = null,
    nowNanos: () -> Long = System::nanoTime,
): ArchPacket? {
    require(maxBytes in 1..ARCH_MAX_PACKET)
    // Do not prefetch across the plaintext-to-TLS boundary.
    val frame = ByteArrayOutputStream(minOf(maxBytes, 1024))
    while (true) {
        if (deadlineNanos != null && nowNanos() >= deadlineNanos) {
            throw SocketTimeoutException("KDE Connect read deadline exceeded")
        }
        val next = input.read()
        if (deadlineNanos != null && nowNanos() >= deadlineNanos && next != 10) {
            throw SocketTimeoutException("KDE Connect read deadline exceeded")
        }
        when (next) {
            -1 -> if (frame.size() == 0) return null else throw IOException("Truncated KDE Connect frame")
            10 -> return ArchPacket.decode(frame.toByteArray()) ?: throw IOException("Invalid KDE Connect frame")
            else -> {
                if (frame.size() >= maxBytes - 1) throw IOException("KDE Connect frame exceeds size limit")
                frame.write(next)
            }
        }
    }
}

internal data class ArchIdentity(
    val id: String,
    val name: String,
    val type: String,
    val protocol: Int = ARCH_PROTOCOL_VERSION,
    val tcpPort: Int? = null,
    val incoming: Set<String> = emptySet(),
    val outgoing: Set<String> = emptySet(),
) {
    fun packet(
        discovery: Boolean = false,
        targetId: String? = null,
        targetProtocol: Int? = null,
    ): ArchPacket = ArchPacket(ARCH_IDENTITY, buildMap {
        put("deviceId", id)
        put("deviceName", name)
        put("deviceType", type)
        put("protocolVersion", protocol)
        put("incomingCapabilities", incoming.sorted())
        put("outgoingCapabilities", outgoing.sorted())
        if (discovery && tcpPort != null) put("tcpPort", tcpPort)
        if (targetId != null) put("targetDeviceId", targetId)
        if (targetProtocol != null) put("targetProtocolVersion", targetProtocol)
    })

    companion object {
        fun validId(id: String) = deviceIdPattern.matches(id)

        fun parse(packet: ArchPacket, discovery: Boolean = false): ArchIdentity? {
            if (packet.type != ARCH_IDENTITY || packet.payloadSize != null) return null
            val body = packet.body
            val id = (body["deviceId"] as? String)?.takeIf(::validId) ?: return null
            val protocol = body["protocolVersion"].asExactLong()
                ?.takeIf { it == ARCH_PROTOCOL_VERSION.toLong() }?.toInt() ?: return null
            val name = (body["deviceName"] as? String)
                ?.filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
                ?.trim()?.takeIf { it.isNotEmpty() && it.length <= 128 }
                ?: if (discovery && "deviceName" !in body) "KDE Connect device" else return null
            val type = (body["deviceType"] as? String)?.takeIf { it in deviceTypes }
                ?: if (discovery && "deviceType" !in body) "desktop" else return null
            val port = if (discovery) {
                body["tcpPort"].asExactLong()?.takeIf { it in 1716..1764 }?.toInt() ?: return null
            } else null
            val incoming = body.capabilitySet("incomingCapabilities", discovery) ?: return null
            val outgoing = body.capabilitySet("outgoingCapabilities", discovery) ?: return null
            return ArchIdentity(id, name, type, protocol, port, incoming, outgoing)
        }
    }
}

internal fun Any?.asExactLong(): Long? = when (this) {
    is Long -> this
    is Int -> toLong()
    else -> null
}

@Suppress("UNCHECKED_CAST")
private fun Any?.asObject(): Map<String, Any?>? = this as? Map<String, Any?>

private fun Map<String, Any?>.capabilitySet(key: String, discovery: Boolean): Set<String>? {
    if (discovery && key !in this) return emptySet()
    val values = this[key] as? List<*> ?: return null
    if (values.size > 128) return null
    return values.mapTo(linkedSetOf()) {
        (it as? String)?.takeIf { name -> name.length <= 128 && packetTypePattern.matches(name) } ?: return null
    }
}

private fun JsonReader.readJson(depth: Int): Any? {
    if (depth >= MAX_JSON_DEPTH) throw IOException("KDE Connect JSON nesting exceeds limit")
    return when (peek()) {
        JsonToken.BEGIN_OBJECT -> {
            beginObject()
            val values = linkedMapOf<String, Any?>()
            while (hasNext()) {
                val key = nextName()
                if (values.containsKey(key)) throw IOException("Duplicate KDE Connect JSON field")
                values[key] = readJson(depth + 1)
            }
            endObject()
            values
        }
        JsonToken.BEGIN_ARRAY -> {
            beginArray()
            val values = mutableListOf<Any?>()
            while (hasNext()) values.add(readJson(depth + 1))
            endArray()
            values
        }
        JsonToken.STRING -> nextString()
        JsonToken.NUMBER -> {
            val number = nextString()
            number.toLongOrNull() ?: number.toDoubleOrNull()?.takeIf(Double::isFinite)
            ?: throw IOException("Invalid KDE Connect JSON number")
        }
        JsonToken.BOOLEAN -> nextBoolean()
        JsonToken.NULL -> nextNull().let { null }
        else -> throw IOException("Invalid KDE Connect JSON token")
    }
}

private fun JsonWriter.putJson(value: Any?, depth: Int) {
    require(depth < MAX_JSON_DEPTH)
    when (value) {
        null -> nullValue()
        is String -> value(value)
        is Boolean -> value(value)
        is Number -> value(value)
        is Map<*, *> -> {
            beginObject()
            for ((key, item) in value) {
                require(key is String)
                name(key)
                putJson(item, depth + 1)
            }
            endObject()
        }
        is Iterable<*> -> {
            beginArray()
            value.forEach { putJson(it, depth + 1) }
            endArray()
        }
        else -> error("Unsupported KDE Connect JSON value")
    }
}

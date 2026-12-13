/*
 * KDE Connect LAN payload roles and SharePlugin job framing adaptation.
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.nammagamingtamil.droidlab.feature.archlink

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CancellationException

internal data class ArchTransferState(val name: String, val copied: Long, val size: Long,
    val running: Boolean = true, val failed: Boolean = false, val received: Uri? = null)

internal class ArchFileTransfer(private val resolver: ContentResolver, private val peer: ArchPeer,
    private val report: (ArchTransferState) -> Unit) {
    private val sockets = mutableSetOf<Closeable>()
    @Volatile private var cancelled = false
    private var state = ArchTransferState("", 0, 0)

    @Synchronized
    fun cancel() {
        cancelled = true
        sockets.forEach { runCatching { it.close() } }
    }

    private fun checkActive() {
        if (cancelled || !peer.stillTrusted()) throw CancellationException()
    }

    private fun <T : Closeable, R> using(resource: T, body: (T) -> R): R {
        try {
            synchronized(this) {
                checkActive()
                sockets += resource
            }
            return body(resource)
        } finally {
            synchronized(this) { sockets -= resource }
            resource.close()
        }
    }

    private fun phase(name: String, size: Long) {
        state = ArchTransferState(name, 0, size)
        report(state)
    }

    private fun progress(bytes: Long) {
        checkActive()
        if (bytes - state.copied >= 1024 * 1024 || bytes == state.size) {
            state = state.copy(copied = bytes)
            report(state)
        }
    }

    fun receive(offer: ArchFileOffer) = transfer {
        phase(offer.name, offer.size)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, offer.name)
            val extension = offer.name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
            put(MediaStore.MediaColumns.MIME_TYPE, android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(extension) ?: "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DroidLab")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: throw IOException("Receive destination unavailable")
        var complete = false
        try {
            if (offer.port != null) {
                using(peer.lan.network.socketFactory.createSocket()) { raw ->
                    raw.bind(InetSocketAddress(peer.lan.address, 0))
                    raw.connect(InetSocketAddress(peer.address, offer.port), 10_000)
                    raw.soTimeout = 20_000
                    peer.encryptPayload(raw, client = true).use { tls ->
                        val output = resolver.openOutputStream(uri) ?: throw IOException("Destination unavailable")
                        output.use { ArchFileWire.copy(tls.inputStream, it, offer.size, ::progress) }
                    }
                }
            } else {
                val output = resolver.openOutputStream(uri) ?: throw IOException("Destination unavailable")
                output.close()
            }
            checkActive()
            val publish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            if (resolver.update(uri, publish, null, null) != 1) throw IOException("Could not publish file")
            complete = true
            report(state.copy(copied = offer.size, running = false, received = uri))
        } finally {
            if (!complete) runCatching { resolver.delete(uri, null, null) }
        }
    }

    fun send(uris: List<Uri>) = transfer {
        val files = uris.map(::inspect)
        val total = files.sumOf { it.size }
        for (file in files) {
            checkActive()
            phase(file.name, file.size)
            if (file.size == 0L) {
                if (!peer.send(ArchFileWire.header(file.name, 0, null, files.size, total))) throw IOException("Could not send file offer")
                continue
            }
            using(listener()) { server ->
                if (!peer.send(ArchFileWire.header(file.name, file.size, server.localPort, files.size, total))) {
                    throw IOException("Could not send file offer")
                }
                using(server.accept()) { raw ->
                    raw.soTimeout = 20_000
                    peer.encryptPayload(raw, client = false).use { tls ->
                        val input = resolver.openInputStream(file.uri) ?: throw IOException("File unavailable")
                        input.use { ArchFileWire.copy(it, tls.outputStream, file.size, ::progress) }
                    }
                }
            }
        }
        report(state.copy(copied = state.size, running = false))
    }

    private fun listener(): ServerSocket {
        for (port in ArchFileWire.ports) {
            val socket = ServerSocket()
            try {
                socket.bind(InetSocketAddress(peer.lan.address, port))
                socket.soTimeout = 20_000
                return socket
            } catch (_: IOException) {
                socket.close()
            }
        }
        throw IOException("No KDE Connect payload port available")
    }

    private data class Source(val uri: Uri, val name: String, val size: Long)

    private fun inspect(uri: Uri): Source {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Unsupported source")
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst() || cursor.isNull(1)) return@use null
                val name = cursor.getString(0) ?: return@use null
                val size = cursor.getLong(1)
                if (!ArchFileWire.safeName(name) || size !in 0..ArchFileWire.maxBytes) return@use null
                Source(uri, name, size)
            } ?: throw IOException("File name or size unavailable")
    }

    private inline fun transfer(block: () -> Unit) {
        try {
            checkActive()
            block()
        } catch (_: Exception) {
            report(state.copy(running = false, failed = true))
        }
    }
}

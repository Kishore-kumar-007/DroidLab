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
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.CancellationException

internal data class ArchTransferState(val name: String, val copied: Long, val size: Long,
    val running: Boolean = true, val failed: Boolean = false, val received: Uri? = null)

internal data class ArchStageSource(
    val name: String,
    val size: Long,
    val open: () -> InputStream?,
)

internal data class ArchStagedFile(
    val file: File,
    val name: String,
    val size: Long,
)

internal object ArchShareStaging {
    const val MAX_STAGED_BYTES = 64L * 1024 * 1024

    fun stage(
        stagingDir: File,
        sources: List<ArchStageSource>,
        maxTotalBytes: Long = MAX_STAGED_BYTES,
    ): List<ArchStagedFile> {
        if (sources.isEmpty()) return emptyList()
        if (!stagingDir.exists() && !stagingDir.mkdirs()) throw IOException("Unable to create staging directory")
        val staged = mutableListOf<ArchStagedFile>()
        var total = 0L
        try {
            val buffer = ByteArray(64 * 1024)
            for (source in sources) {
                if (!ArchFileWire.safeName(source.name) || source.size !in 0..maxTotalBytes) {
                    throw IOException("Unsupported file metadata for staging")
                }
                if (source.size > maxTotalBytes - total) {
                    throw IOException("Staged share exceeds limit")
                }
                val tempFile = File(stagingDir, "${UUID.randomUUID()}.part")
                val input = source.open() ?: throw IOException("File unavailable")
                var copied = 0L
                input.use { src ->
                    FileOutputStream(tempFile).use { out ->
                        while (true) {
                            val read = src.read(buffer)
                            if (read < 0) break
                            if (read > maxTotalBytes - (total + copied)) {
                                throw IOException("Staged share exceeds limit")
                            }
                            out.write(buffer, 0, read)
                            copied += read
                        }
                    }
                }
                total += copied
                staged += ArchStagedFile(tempFile, source.name, copied)
            }
            return staged
        } catch (failure: Exception) {
            cleanup(staged)
            stagingDir.listFiles()?.filter { it.name.endsWith(".part") && it.lastModified() >= System.currentTimeMillis() - 60_000L }
                ?.forEach { if (staged.none { s -> s.file == it }) it.delete() }
            throw failure
        }
    }

    fun cleanup(entries: List<ArchStagedFile>) {
        entries.forEach { runCatching { it.file.delete() } }
    }

    fun sweep(stagingDir: File) {
        if (!stagingDir.isDirectory) return
        stagingDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    }
}

internal fun <T : Closeable> acceptTrustedPayload(
    server: ServerSocket,
    deadlineNanos: Long,
    isExpectedAddress: (InetAddress) -> Boolean,
    trackSocket: (Closeable) -> Unit,
    untrackSocket: (Closeable) -> Unit,
    onCheckActive: () -> Unit,
    upgradeAndVerify: (Socket) -> T,
    nowNanos: () -> Long = System::nanoTime,
): Pair<Socket, T> {
    while (true) {
        onCheckActive()
        val remainingNs = deadlineNanos - nowNanos()
        if (remainingNs <= 0L) throw IOException("Payload connection timed out")
        server.soTimeout = ((remainingNs + 999_999L) / 1_000_000L).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
        val raw = try {
            server.accept()
        } catch (timeout: SocketTimeoutException) {
            throw IOException("Payload connection timed out", timeout)
        }
        if (!isExpectedAddress(raw.inetAddress)) {
            runCatching { raw.close() }
            continue
        }
        var verified = false
        trackSocket(raw)
        try {
            val handshakeRemainNs = deadlineNanos - nowNanos()
            if (handshakeRemainNs <= 0L) throw IOException("Payload connection timed out")
            raw.soTimeout = ((handshakeRemainNs + 999_999L) / 1_000_000L)
                .coerceAtMost(20_000L)
                .coerceIn(1L, Int.MAX_VALUE.toLong())
                .toInt()
            val payload = upgradeAndVerify(raw)
            verified = true
            return raw to payload
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            onCheckActive()
        } finally {
            if (!verified) {
                untrackSocket(raw)
                runCatching { raw.close() }
            }
        }
    }
}

internal fun verifyTransferActive(
    cancelled: Boolean,
    stillTrusted: Boolean,
    receiving: Boolean,
    canReceive: Boolean,
) {
    if (cancelled || !stillTrusted || (receiving && !canReceive)) throw CancellationException()
}

internal class ArchFileTransfer(
    private val resolver: ContentResolver,
    private val peer: ArchPeer,
    private val canReceive: () -> Boolean = { true },
    private val onPendingMediaChanged: (addUri: Uri?, removeUri: Uri?) -> Unit = { _, _ -> },
    private val report: (ArchTransferState) -> Unit,
) {
    private val sockets = mutableSetOf<Closeable>()
    @Volatile private var cancelled = false
    @Volatile private var receiving = false
    private var state = ArchTransferState("", 0, 0)

    @Synchronized
    fun cancel() {
        cancelled = true
        sockets.forEach { runCatching { it.close() } }
    }

    private fun checkActive() {
        verifyTransferActive(cancelled, peer.stillTrusted(), receiving, canReceive())
    }

    private fun trackSocket(resource: Closeable) {
        synchronized(this) {
            checkActive()
            sockets += resource
        }
    }

    private fun untrackSocket(resource: Closeable) {
        synchronized(this) { sockets -= resource }
    }

    private fun <T : Closeable, R> using(resource: T, body: (T) -> R): R {
        try {
            trackSocket(resource)
            return body(resource)
        } finally {
            untrackSocket(resource)
            runCatching { resource.close() }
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
        receiving = true
        try {
            checkActive()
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
            onPendingMediaChanged(uri, null)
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
                onPendingMediaChanged(null, uri)
            }
        } finally {
            receiving = false
        }
    }

    fun send(uris: List<Uri>) = transfer {
        val sources = uris.map(::inspect)
        sendSources(sources)
    }

    fun sendStaged(entries: List<ArchStagedFile>) {
        try {
            transfer {
                val sources = entries.map { entry ->
                    Source(entry.name, entry.size) { FileInputStream(entry.file) }
                }
                sendSources(sources)
            }
        } finally {
            ArchShareStaging.cleanup(entries)
        }
    }

    private fun sendSources(files: List<Source>) {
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
                val acceptDeadline = System.nanoTime() + 20_000L * 1_000_000L
                val expectedAddr = runCatching { InetAddress.getByName(peer.address) }.getOrNull()
                val (raw, tls) = acceptTrustedPayload(
                    server = server,
                    deadlineNanos = acceptDeadline,
                    isExpectedAddress = { addr -> expectedAddr == null || addr == expectedAddr },
                    trackSocket = ::trackSocket,
                    untrackSocket = ::untrackSocket,
                    onCheckActive = ::checkActive,
                    upgradeAndVerify = { clientSocket ->
                        peer.encryptPayload(clientSocket, client = false)
                    },
                )
                try {
                    tls.use { secure ->
                        val input = file.open() ?: throw IOException("File unavailable")
                        input.use { ArchFileWire.copy(it, secure.outputStream, file.size, ::progress) }
                    }
                } finally {
                    untrackSocket(raw)
                    runCatching { raw.close() }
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

    private data class Source(val name: String, val size: Long, val open: () -> InputStream?)

    private fun inspect(uri: Uri): Source {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Unsupported source")
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst() || cursor.isNull(1)) return@use null
                val name = cursor.getString(0) ?: return@use null
                val size = cursor.getLong(1)
                if (!ArchFileWire.safeName(name) || size !in 0..ArchFileWire.maxBytes) return@use null
                Source(name, size) { resolver.openInputStream(uri) }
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

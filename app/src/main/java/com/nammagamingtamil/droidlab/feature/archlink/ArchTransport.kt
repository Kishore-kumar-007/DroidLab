package com.nammagamingtamil.droidlab.feature.archlink

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.util.Log
import com.nammagamingtamil.droidlab.BuildConfig
import java.io.Closeable
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.cert.X509Certificate
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

private const val discoveryPort = 1716
private val candidatePorts = 1716..1764
private const val identityLimit = 8 * 1024
private const val handshakeDeadline = 8_000
private const val maxPeers = 6
private const val maxUnpaired = 2
internal const val ARCH_MAX_UNPAIRED_PACKETS = 24

internal class ArchUnpairedBudget(private val maxPackets: Int = ARCH_MAX_UNPAIRED_PACKETS) {
    private var used = 0

    fun tryConsume(paired: Boolean): Boolean {
        if (paired) return true
        if (used >= maxPackets) return false
        used++
        return true
    }
}

/** KDE Connect LAN v8, following the pinned Android and desktop LAN providers. */
internal class ArchTransport(
    context: Context,
    private val trust: ArchTrust,
    private val deviceName: String,
    private val incomingCapabilities: Set<String> = emptySet(),
    private val outgoingCapabilities: Set<String> = emptySet(),
    private val onConnected: (ArchPeer) -> Unit,
    private val onPacket: (ArchPeer, ArchPacket) -> Unit,
    private val onDisconnected: (ArchPeer) -> Unit,
) : Closeable {
    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)
    private val mdns = ArchMdns(context.applicationContext) { address ->
        discover(address.hostAddress)
    }
    private val running = AtomicBoolean()
    private val closed = AtomicBoolean()
    private val workers = ThreadPoolExecutor(4, 4, 0, TimeUnit.MILLISECONDS, ArrayBlockingQueue(8))
    private val receivers = ThreadPoolExecutor(0, maxPeers + 4, 10, TimeUnit.SECONDS, SynchronousQueue())
    private val rawSockets = ConcurrentHashMap.newKeySet<Socket>()
    private val peers = ConcurrentHashMap<String, ArchPeer>()
    private val handshakes = ConcurrentHashMap.newKeySet<String>()
    // Bounded LAN flood control. Only the discovery thread touches these entries.
    private val lastAttempt = linkedMapOf<InetAddress, Long>()
    @Volatile private var lan: ArchLan? = null
    @Volatile private var server: ServerSocket? = null
    @Volatile private var udp: DatagramSocket? = null

    @Synchronized
    fun start() {
        if (closed.get() || !running.compareAndSet(false, true)) return
        try {
            val selected = findArchLan(connectivity) ?: throw IOException("Connect to a local Wi-Fi or Ethernet network")
            // Check persistent identity and pins before advertising to the LAN.
            trust.certificate
            trust.trustedIds()
            if (closed.get()) throw IOException("Transport closed")
            val tcp = openListener(selected.address)
            server = tcp
            val datagrams = DatagramSocket(null).also { udp = it }
            datagrams.reuseAddress = true
            datagrams.broadcast = true
            datagrams.bind(InetSocketAddress(discoveryPort))
            lan = selected
            if (closed.get()) throw IOException("Transport closed")
            thread(name = "archlink-discovery", isDaemon = true) { listenUdp(datagrams, selected) }
            thread(name = "archlink-accept", isDaemon = true) { listenTcp(tcp, selected) }
            mdns.announce(myIdentity(), tcp.localPort, selected.network)
            discover()
        } catch (failure: Exception) {
            close()
            throw (failure as? IOException ?: IOException("Unable to start ArchLink networking", failure))
        }
    }

    /** Send one identity datagram to the current LAN broadcast or explicit local IPv4 address. */
    fun discover(address: String? = null): Boolean {
        val local = lan ?: return false
        val port = server?.localPort ?: return false
        if (address == null) mdns.refresh(trust.deviceId)
        val target = if (address == null) local.broadcast else parseArchAddress(address)?.takeIf(local::allows) ?: return false
        return submit {
            if (!running.get()) return@submit
            DatagramSocket(InetSocketAddress(local.address, 0)).use { sender ->
                local.network.bindSocket(sender)
                sender.broadcast = true
                val identity = myIdentity(port).packet(discovery = true).encode()
                sender.send(DatagramPacket(identity, identity.size, target, discoveryPort))
                trace("Identity announced")
            }
        }
    }

    private fun myIdentity(port: Int? = null) =
        ArchIdentity(trust.deviceId, deviceName, "phone", tcpPort = port,
            incoming = incomingCapabilities, outgoing = outgoingCapabilities)

    private fun listenUdp(socket: DatagramSocket, local: ArchLan) {
        val buffer = ByteArray(identityLimit + 1)
        while (running.get()) {
            val data = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(data)
            } catch (_: IOException) {
                return
            }
            if (data.length > identityLimit || !local.allows(data.address)) continue
            val packet = ArchPacket.decode(buffer.copyOf(data.length)) ?: continue
            val identity = ArchIdentity.parse(packet, discovery = true) ?: continue
            val port = identity.tcpPort?.takeIf { it in candidatePorts } ?: continue
            trace("LAN announcement received")
            if (identity.protocol != 8 || identity.id == trust.deviceId || peers.containsKey(identity.id)) continue
            val now = SystemClock.elapsedRealtime()
            if (now - (lastAttempt[data.address] ?: -5000L) < 2500) continue
            if (lastAttempt.size >= 64 && data.address !in lastAttempt) lastAttempt.remove(lastAttempt.keys.first())
            lastAttempt[data.address] = now
            val target = data.address
            submit {
                val raw = local.network.socketFactory.createSocket()
                withRawSocket(raw) {
                    raw.bind(InetSocketAddress(local.address, 0))
                    raw.connect(InetSocketAddress(target, port), handshakeDeadline)
                    raw.getOutputStream().write(myIdentity().packet(targetId = identity.id,
                        targetProtocol = identity.protocol).encode())
                    promote(raw, identity, tlsClient = false)
                }
            }
        }
    }

    private fun listenTcp(listener: ServerSocket, local: ArchLan) {
        while (running.get()) {
            val raw = try {
                listener.accept()
            } catch (_: IOException) {
                return
            }
            rawSockets.add(raw)
            trace("TCP connection accepted")
            if (!local.allows(raw.inetAddress) || !submit {
                    withRawSocket(raw) {
                        val deadlineNanos = System.nanoTime() + handshakeDeadline * 1_000_000L
                        val packet = readPacketUntil(raw, raw.getInputStream(), identityLimit, deadlineNanos)
                            ?: return@withRawSocket false
                        val identity = ArchIdentity.parse(packet) ?: return@withRawSocket false
                        val targetId = packet.body["targetDeviceId"]
                        val targetProtocol = packet.body["targetProtocolVersion"]
                        if ((targetId != null && targetId != trust.deviceId) ||
                            (targetProtocol != null && targetProtocol.asExactLong() != 8L)) return@withRawSocket false
                        promote(raw, identity, tlsClient = true)
                    }
                }) {
                rawSockets.remove(raw)
                raw.closeQuietly()
            }
        }
    }

    private fun withRawSocket(raw: Socket, work: () -> Boolean) {
        rawSockets.add(raw)
        var handedOff = false
        try {
            if (running.get()) handedOff = work()
        } finally {
            if (!handedOff) {
                rawSockets.remove(raw)
                raw.closeQuietly()
            }
        }
    }

    /** KDE Connect inverts the TCP roles when upgrading to mutual TLS. */
    private fun promote(raw: Socket, announced: ArchIdentity, tlsClient: Boolean): Boolean {
        if (announced.protocol != 8 || announced.id == trust.deviceId) return false
        if (!handshakes.add(announced.id)) return false
        try {
            if (peers.containsKey(announced.id)) return false
            return establishTls(raw, announced, tlsClient)
        } finally {
            handshakes.remove(announced.id)
        }
    }

    private fun establishTls(raw: Socket, announced: ArchIdentity, tlsClient: Boolean): Boolean {
        val deadlineNanos = System.nanoTime() + handshakeDeadline * 1_000_000L
        raw.soTimeout = handshakeDeadline
        raw.tcpNoDelay = true
        raw.keepAlive = true
        val tls = trust.tls(announced.id).socketFactory.createSocket(raw, raw.inetAddress.hostAddress, raw.port, true) as SSLSocket
        var accepted = false
        try {
            tls.useClientMode = tlsClient
            tls.enabledProtocols = arrayOf("TLSv1.2")
            tls.enabledCipherSuites = tls.enabledCipherSuites.filter {
                it.startsWith("TLS_ECDHE_") && ("_GCM_" in it || "_CHACHA20_" in it)
            }.toTypedArray()
            if (!tlsClient) tls.needClientAuth = true
            val handshakeRemainMs = ((deadlineNanos - System.nanoTime()) / 1_000_000L)
            if (handshakeRemainMs <= 0L) return false
            tls.soTimeout = handshakeRemainMs.toInt()
            trace("Starting mutual TLS")
            tls.startHandshake()
            trace("Mutual TLS completed")
            val cert = tls.session.peerCertificates.singleOrNull() as? X509Certificate ?: return false
            validateArchCertificate(announced.id, cert)
            tls.getOutputStream().write(myIdentity().packet().encode())
            val securePacket = readPacketUntil(tls, tls.getInputStream(), identityLimit, deadlineNanos) ?: return false
            val identity = ArchIdentity.parse(securePacket) ?: return false
            if (identity.id != announced.id || identity.protocol != announced.protocol ||
                (trust.isPinnedId(identity.id) && !trust.isPinned(identity.id, cert))) return false

            val pinned = trust.isPinned(identity.id, cert)
            val peerAddress = raw.inetAddress.hostAddress ?: return false
            val peer = ArchPeer(identity, cert, peerAddress, raw, tls, trust, pinned, lan ?: return false)
            synchronized(peers) {
                if (!running.get()) return false
                if (peers.size >= maxPeers ||
                    (!pinned && peers.values.count { !trust.isPinned(it.id, it.certificate) } >= maxUnpaired)) return false
                peers[identity.id] = peer
            }
            // Until explicitly paired, a peer has a short read deadline and can only exchange pair packets.
            tls.soTimeout = if (pinned) 0 else 45_000
            try {
                receivers.execute { readPeer(peer, raw) }
            } catch (_: RejectedExecutionException) {
                peers.remove(peer.id, peer)
                return false
            }
            accepted = true
            trace("Secure identity accepted")
            return true
        } finally {
            if (!accepted) tls.closeQuietly()
        }
    }

    private fun readPeer(peer: ArchPeer, raw: Socket) {
        try {
            if (!running.get() || peers[peer.id] !== peer) return
            onConnected(peer)
            val input = peer.socket.getInputStream()
            val unpairedDeadlineNanos = System.nanoTime() + 45_000L * 1_000_000L
            val unpairedBudget = ArchUnpairedBudget()
            while (running.get() && peers[peer.id] === peer) {
                val paired = trust.isPinned(peer.id, peer.certificate)
                if (!unpairedBudget.tryConsume(paired)) break
                val packet = if (paired) {
                    peer.socket.soTimeout = 0
                    readArchPacket(input) ?: break
                } else {
                    readPacketUntil(peer.socket, input, ARCH_MAX_PACKET, unpairedDeadlineNanos) ?: break
                }
                if (packet.type == "kdeconnect.pair" || trust.isPinned(peer.id, peer.certificate)) {
                    onPacket(peer, packet)
                }
                // The desktop can send plugin frames immediately after accepting pairing.
                // Quarantine them until the service has persisted the verified certificate.
            }
        } catch (failure: Exception) {
            trace("Peer stream ended: ${failure.javaClass.simpleName}")
        } finally {
            val wasCurrent = peers.remove(peer.id, peer)
            rawSockets.remove(raw)
            peer.close()
            peer.socket.closeQuietly()
            if (wasCurrent) onDisconnected(peer)
        }
    }

    private fun submit(task: () -> Unit): Boolean = try {
        workers.execute {
            try {
                if (running.get()) task()
            } catch (failure: Exception) {
                trace("LAN worker failed: ${failure.javaClass.simpleName} ${failure.tlsFailureCategory()}")
            }
        }
        true
    } catch (_: RejectedExecutionException) {
        false
    }

    override fun close() {
        closed.set(true)
        running.set(false)
        mdns.close()
        udp?.closeQuietly()
        server?.closeQuietly()
        peers.values.forEach(ArchPeer::close)
        rawSockets.forEach { it.closeQuietly() }
        workers.shutdownNow()
        receivers.shutdownNow()
        lan = null
    }

    private fun readPacketUntil(
        socket: Socket,
        input: java.io.InputStream,
        maxBytes: Int,
        deadlineNanos: Long,
    ): ArchPacket? {
        val remainingNs = deadlineNanos - System.nanoTime()
        if (remainingNs <= 0L) throw java.net.SocketTimeoutException("KDE Connect read deadline exceeded")
        socket.soTimeout = ((remainingNs + 999_999L) / 1_000_000L).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
        return readArchPacket(input, maxBytes, deadlineNanos)
    }

    private fun openListener(address: InetAddress): ServerSocket {
        for (port in candidatePorts) {
            val socket = ServerSocket()
            try {
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(address, port), 8)
                return socket
            } catch (_: IOException) {
                socket.closeQuietly()
            }
        }
        throw IOException("No available KDE Connect TCP port")
    }
}

internal class ArchPeer internal constructor(
    identity: ArchIdentity,
    val certificate: X509Certificate,
    val address: String,
    private val raw: Socket,
    internal val socket: SSLSocket,
    private val trust: ArchTrust,
    val pairedAtHandshake: Boolean,
    val lan: ArchLan,
) : Closeable {
    val id = identity.id
    val name = identity.name
    val type = identity.type
    val incomingCapabilities = identity.incoming
    val outgoingCapabilities = identity.outgoing

    fun send(type: String, body: Map<String, Any?>): Boolean = send(ArchPacket(type, body))

    @Synchronized
    fun send(packet: ArchPacket): Boolean {
        if (packet.type != "kdeconnect.pair" && !trust.isPinned(id, certificate)) return false
        return try {
            socket.getOutputStream().write(packet.encode())
            socket.getOutputStream().flush()
            true
        } catch (_: IOException) {
            close()
            false
        }
    }

    fun encryptPayload(raw: Socket, client: Boolean): SSLSocket {
        if (!trust.isPinned(id, certificate) || !lan.allows(raw.inetAddress) ||
            raw.inetAddress != socket.inetAddress) throw IOException("Payload peer unavailable")
        val tls = trust.tls(id).socketFactory.createSocket(raw, address, raw.port, true) as SSLSocket
        try {
            tls.useClientMode = client
            tls.enabledProtocols = arrayOf("TLSv1.2")
            if (!client) tls.needClientAuth = true
            tls.startHandshake()
            val peer = tls.session.peerCertificates.singleOrNull() as? X509Certificate
            if (peer == null || !trust.isPinned(id, peer) ||
                !java.security.MessageDigest.isEqual(certificate.encoded, peer.encoded)) {
                throw IOException("Payload certificate mismatch")
            }
            return tls
        } catch (failure: Exception) {
            tls.closeQuietly()
            throw failure
        }
    }

    fun stillTrusted(): Boolean = !raw.isClosed && trust.isPinned(id, certificate)

    // The service can abort a session from the main thread. Closing the TLS
    // wrapper can write close_notify, so its reader thread owns that cleanup.
    override fun close() = raw.closeQuietly()
}

internal data class ArchLan(val network: Network, val address: Inet4Address, val prefix: Int) {
    private val mask = -1 shl (32 - prefix)
    private val networkAddress = address.toInt() and mask
    val broadcast: InetAddress = (networkAddress or mask.inv()).toAddress()

    fun allows(peer: InetAddress): Boolean = isArchLanPeer(address, prefix, peer)
}


internal fun isArchLanPeer(local: Inet4Address, prefix: Int, peer: InetAddress): Boolean {
    if (prefix !in 1..30 || peer !is Inet4Address || !peer.isArchPrivate() || peer == local) return false
    val mask = -1 shl (32 - prefix)
    val subnet = local.toInt() and mask
    val value = peer.toInt()
    return value and mask == subnet && value != subnet && value != (subnet or mask.inv())
}

@Suppress("DEPRECATION") // Network callbacks trigger a fresh snapshot of all eligible interfaces.
internal fun findArchLan(connectivity: ConnectivityManager): ArchLan? =
    (listOfNotNull(connectivity.activeNetwork) + connectivity.allNetworks).distinct().asSequence()
        .mapNotNull { network ->
            val caps = connectivity.getNetworkCapabilities(network) ?: return@mapNotNull null
            if ((!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@mapNotNull null
            connectivity.getLinkProperties(network)?.linkAddresses?.firstNotNullOfOrNull { link ->
                val address = link.address as? Inet4Address ?: return@firstNotNullOfOrNull null
                if (!address.isArchPrivate() || link.prefixLength !in 1..30) null
                else ArchLan(network, address, link.prefixLength)
            }
        }.firstOrNull()

private fun Inet4Address.isArchPrivate() = isSiteLocalAddress || isLinkLocalAddress
private fun Inet4Address.toInt() = address.fold(0) { number, octet -> (number shl 8) or (octet.toInt() and 255) }
private fun Int.toAddress() = InetAddress.getByAddress(ByteArray(4) { (this ushr ((3 - it) * 8)).toByte() })

internal fun parseArchAddress(text: String): Inet4Address? {
    val parts = text.trim().split('.')
    if (parts.size != 4 || parts.any { it.isEmpty() || it.length > 3 || it.any { c -> c !in '0'..'9' } }) return null
    val values = parts.map { it.toInt() }
    if (values.any { it !in 0..255 }) return null
    return InetAddress.getByAddress(ByteArray(4) { values[it].toByte() }) as Inet4Address
}

private fun Closeable.closeQuietly() {
    try {
        close()
    } catch (_: IOException) {
    }
}

private fun trace(stage: String) {
    if (BuildConfig.DEBUG) Log.d("DroidLabArchLink", stage)
}

private fun Throwable.tlsFailureCategory(): String {
    val causes = generateSequence(this) { it.cause?.takeUnless { cause -> cause === it } }.take(6)
    val description = causes.joinToString(" ") { it.message.orEmpty() }.lowercase(java.util.Locale.ROOT)
    return when {
        "certificate identity mismatch" in description || "unique device certificate" in description -> "certificate identity"
        "certificate changed" in description -> "certificate pin"
        "single self-signed" in description || "invalid self-signed" in description -> "certificate chain"
        "unsupported device certificate" in description -> "certificate algorithm"
        "certificate expired" in description || "not yet valid" in description -> "certificate dates"
        "no shared cipher" in description -> "no shared cipher"
        "wrong version" in description || "protocol version" in description -> "TLS version"
        "no suitable signature" in description || "signature algorithm" in description -> "TLS signature"
        "handshake failure" in description || "handshake_failure" in description -> "TLS alert handshake failure"
        "certificate_unknown" in description || "bad_certificate" in description -> "TLS alert certificate rejected"
        "trust anchor" in description -> "trust anchor"
        "peer closed" in description || "connection reset" in description -> "peer closed"
        else -> ""
    }
}

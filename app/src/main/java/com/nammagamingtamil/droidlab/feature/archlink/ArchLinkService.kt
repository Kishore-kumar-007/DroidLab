package com.nammagamingtamil.droidlab.feature.archlink

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.LinkProperties
import android.net.NetworkRequest
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.app.MainActivity
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ArchStatus { Off, Starting, Running, NoNetwork, Failed }
internal object ArchPeerSlot {
    inline fun replace(
        cancelTransfer: () -> Unit,
        clearQueue: () -> Unit,
        closePeer: () -> Unit,
    ) {
        cancelTransfer()
        clearQueue()
        closePeer()
    }
}
internal data class ArchDeviceCard(
    val id: String,
    val name: String,
    val reachable: Boolean,
    val paired: Boolean,
    val capabilities: Int = 0,
    val code: String? = null,
    val confirmedLocally: Boolean = false,
    val battery: ArchMediaUpdate.Battery? = null,
    val canPing: Boolean = false,
    val players: List<ArchMediaPlayer> = emptyList(),
    val canShareText: Boolean = false,
    val incomingText: String? = null,
    val sinks: List<ArchSink> = emptyList(),
    val transfer: ArchTransferState? = null,
)
internal data class ArchViewState(
    val status: ArchStatus = ArchStatus.Off,
    val devices: List<ArchDeviceCard> = emptyList(),
    val error: Int? = null,
    val displayName: String = "",
    val receiveFiles: Boolean = false,
    val notice: Int? = null,
) {
    fun withPingNotice(message: Int) = copy(notice = message)
}

internal class ArchLinkService : Service() {
    private class Link(val peer: ArchPeer, var paired: Boolean) {
        val pairing = ArchPairing()
        var confirmedLocally = false
        var timeout: Job? = null
        var battery: ArchMediaUpdate.Battery? = null
        var incomingText: String? = null
        var sinks = emptyList<ArchSink>()
        var transfer: ArchTransferState? = null
        var fileJob: ArchFileTransfer? = null
        var fileJobIsReceive: Boolean = false
        val incomingFiles = ArrayDeque<ArchFileOffer>()
        var listedPlayers = emptySet<String>()
        val players = linkedMapOf<String, ArchMediaPlayer>()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val packetQueue = Channel<Triple<Int, ArchPeer, ArchPacket>>(capacity = 64)
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }
    private val links = linkedMapOf<String, Link>()
    private var remembered = emptySet<String>()
    private val knownNames = mutableMapOf<String, String>()
    private lateinit var trust: ArchTrust
    private var transport: ArchTransport? = null
    private var generation = 0
    private var registered = false
    private var retryJob: Job? = null
    private var localNetwork: ArchLan? = null
    private var receiveFiles = false
    private var displayName = "DroidLab"
    private var status = ArchStatus.Starting
    private var error: Int? = null
    private var notice: Int? = null
    private val network = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { scope.launch { syncNetwork() } }
        override fun onLost(network: Network) { scope.launch { syncNetwork() } }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            scope.launch { syncNetwork() }
        }
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            scope.launch { syncNetwork() }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == SEND_FILES) {
            val token = intent.getStringExtra(EXTRA_STAGED_TOKEN)
            val staged = token?.let(::claimStagedBatch)
            if (active === this) {
                val id = intent.getStringExtra("peer")
                val clip = intent.clipData
                val uris = if (clip != null && clip.itemCount in 1..32) {
                    (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                } else emptyList()
                val started = when {
                    id == null -> false
                    staged != null -> sendStagedFiles(id, staged)
                    uris.isEmpty() || uris.any { !validShareStream(it.scheme, it.authority, packageName) } -> false
                    else -> sendFiles(id, uris)
                }
                if (!started) {
                    staged?.let(ArchShareStaging::cleanup)
                    error = R.string.al_share_failed
                    publish()
                } else {
                    error = null
                    publish()
                }
            } else {
                staged?.let(ArchShareStaging::cleanup)
                mutable.update { it.copy(error = R.string.al_share_failed) }
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (intent?.action == STOP) autoStartOnOpen = false
        if (intent?.action != START) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (active === this) return START_NOT_STICKY
        try {
            startNotification()
        } catch (_: IllegalStateException) {
            mutable.value = ArchViewState(ArchStatus.Failed)
            stopSelf()
            return START_NOT_STICKY
        } catch (_: SecurityException) {
            mutable.value = ArchViewState(ArchStatus.Failed)
            stopSelf()
            return START_NOT_STICKY
        }
        active = this
        publish()
        scope.launch {
            for ((pktEpoch, peer, packet) in packetQueue) {
                if (pktEpoch == generation) receive(peer, packet)
            }
        }
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ArchShareStaging.sweep(stagingDir(applicationContext)) }
                trust = withContext(Dispatchers.IO) { ArchTrust(applicationContext) }
                withContext(Dispatchers.IO) { sweepOrphanedPendingDownloads() }
                remembered = withContext(Dispatchers.IO) { trust.trustedIds() }
                receiveFiles = trust.receiveFiles()
                displayName = trust.displayName() ?: defaultDisplayName()
                connectivity.registerNetworkCallback(
                    NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                        .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET).build(), network,
                )
                registered = true
                syncNetwork()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status = ArchStatus.Failed
                publish()
            }
        }
        return START_NOT_STICKY
    }

    private fun syncNetwork() {
        val selected = findArchLan(connectivity)
        if (selected == localNetwork && (transport != null || status != ArchStatus.Starting)) return
        localNetwork = selected
        startTransport()
    }

    private fun startTransport() {
        val epoch = ++generation
        retryJob?.cancel()
        val previous = transport
        transport = null
        if (previous != null) scope.launch(Dispatchers.IO) { previous.close() }
        links.values.forEach { it.timeout?.cancel(); it.fileJob?.cancel() }
        links.clear()
        if (localNetwork == null) {
            status = ArchStatus.NoNetwork
            publish()
            return
        }
        status = ArchStatus.Starting
        publish()
        val next = ArchTransport(
            applicationContext, trust, displayName,
            ArchMedia.INCOMING + setOf(ArchShare.TYPE, ArchSystemVolume.IN),
            ArchMedia.OUTGOING + setOf(ArchShare.TYPE, ArchSystemVolume.OUT),
            onConnected = { peer ->
                scope.launch {
                    if (generation != epoch) peer.close() else connected(peer, epoch)
                }
            },
            onPacket = { peer, packet ->
                packetQueue.trySend(Triple(epoch, peer, packet))
            },
            onDisconnected = { peer ->
                scope.launch {
                    if (generation == epoch && links[peer.id]?.peer === peer) {
                        links.remove(peer.id)?.let { it.timeout?.cancel(); it.fileJob?.cancel() }
                        publish()
                        scheduleDiscovery()
                    }
                }
            },
        )
        transport = next
        scope.launch {
            try {
                withContext(Dispatchers.IO) { next.start() }
                if (epoch != generation) return@launch
                status = ArchStatus.Running
                publish()
                scheduleDiscovery()
            } catch (cancelled: CancellationException) {
                next.close()
                throw cancelled
            } catch (_: Exception) {
                next.close()
                if (epoch == generation) {
                    transport = null
                    status = ArchStatus.Failed
                    publish()
                }
            }
        }
    }

    private fun scheduleDiscovery() {
        if (retryJob?.isActive == true || status != ArchStatus.Running) return
        retryJob = scope.launch {
            for (wait in listOf(0L, 3_000L, 9_000L)) {
                delay(wait)
                val current = transport ?: break
                withContext(Dispatchers.IO) { current.discover() }
            }
        }
    }

    private fun connected(peer: ArchPeer, epoch: Int) {
        if (generation != epoch) {
            peer.close()
            return
        }
        val paired = peer.pairedAtHandshake
        if (!paired && peer.id in remembered) {
            peer.close()
            return
        }
        val link = Link(peer, paired)
        links.put(peer.id, link)?.let { old ->
            ArchPeerSlot.replace(
                cancelTransfer = { old.fileJob?.cancel() },
                clearQueue = { old.incomingFiles.clear() },
                closePeer = {
                    old.timeout?.cancel()
                    old.peer.close()
                },
            )
        }
        if (paired) {
            knownNames[peer.id] = peer.name
            refreshFeatures(link)
        }
        publish()
    }

    private fun refreshFeatures(link: Link) {
        sendFeature(link, ArchMedia.playersRequest())
        sendFeature(link, ArchSystemVolume.request())
    }

    private fun sendFeature(link: Link, packet: ArchPacket?) {
        if (packet != null && link.paired && packet.type in link.peer.incomingCapabilities) {
            scope.launch(Dispatchers.IO) { link.peer.send(packet) }
        }
    }

    private suspend fun receive(peer: ArchPeer, packet: ArchPacket) {
        val link = links[peer.id]?.takeIf { it.peer === peer } ?: return
        if (packet.type == "kdeconnect.pair") {
            applyPair(link, link.pairing.receive(packet, seconds(), link.paired))
            if (link.pairing.pending != null) startPairTimeout(link)
            publish()
            return
        }
        if (!link.paired || packet.type !in peer.outgoingCapabilities) return
        if (packet.type == ArchSystemVolume.IN) {
            link.sinks = ArchSystemVolume.update(link.sinks, packet)
            publish()
            return
        }
        if (packet.type == ArchShare.TYPE) {
            if ("filename" in packet.body) {
                val offer = ArchFileWire.read(packet) ?: return
                if (receiveFiles && link.incomingFiles.size < 32) {
                    link.incomingFiles.addLast(offer)
                    nextIncoming(link)
                }
                return
            }
            link.incomingText = ArchShare.read(packet) ?: return
            publish()
            return
        }
        if (packet.type !in ArchMedia.INCOMING) return
        when (val update = ArchMedia.decode(packet)) {
            is ArchMediaUpdate.Battery -> link.battery = update
            is ArchMediaUpdate.Ping -> notice = R.string.al_ping_received
            is ArchMediaUpdate.Players -> {
                link.listedPlayers = update.ids.toSet()
                link.players.keys.retainAll(link.listedPlayers)
                update.ids.forEach { sendFeature(link, ArchMedia.playerRequest(it)) }
            }
            is ArchMediaUpdate.Player -> updatePlayer(link, update)
            else -> Unit
        }
        publish()
    }

    private fun updatePlayer(link: Link, update: ArchMediaUpdate.Player) {
        val patch = update.patch
        if (patch.id !in link.listedPlayers) return
        link.players[patch.id] = (link.players[patch.id] ?: ArchMediaPlayer(patch.id)).apply(patch)
    }

    private suspend fun applyPair(link: Link, event: ArchPairEvent) {
        when (event) {
            is ArchPairEvent.Trust -> {
                try {
                    withContext(Dispatchers.IO) {
                        trust.pin(link.peer.id, link.peer.certificate)
                    }
                    remembered += link.peer.id
                    knownNames[link.peer.id] = link.peer.name
                    if (links[link.peer.id] === link) {
                        val sent = withContext(Dispatchers.IO) { event.signal?.let(link.peer::send) ?: true }
                        if (sent) {
                            link.paired = true
                            refreshFeatures(link)
                        } else {
                            withContext(Dispatchers.IO) { trust.remove(link.peer.id) }
                            remembered -= link.peer.id
                            link.peer.close()
                            error = R.string.al_pair_failed
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    error = R.string.al_pair_failed
                    link.peer.close()
                }
            }
            ArchPairEvent.RemoveTrust -> removeTrust(link.peer.id, notify = false)
            else -> Unit
        }
    }

    private fun startPairTimeout(link: Link) {
        val pending = link.pairing.pending ?: return
        link.timeout?.cancel()
        val lifetime = if (pending.direction == ArchPairDirection.Incoming) 25 else 30
        link.timeout = scope.launch {
            delay(((pending.startedAt + lifetime - seconds()) * 1000).coerceAtLeast(100))
            link.pairing.expire(seconds())?.let { packet -> withContext(Dispatchers.IO) { link.peer.send(packet) } }
            publish()
        }
    }

    fun discover(address: String?) {
        error = null
        notice = null
        val link = transport
        if (link == null) {
            startTransport()
            return
        }
        scope.launch {
            val sent = withContext(Dispatchers.IO) { link.discover(address) }
            if (!sent && address != null) error = R.string.al_address_error
            publish()
        }
    }

    fun requestPair(id: String) {
        val link = links[id]?.takeUnless { it.paired } ?: return
        val packet = link.pairing.request(seconds()) ?: return
        link.confirmedLocally = false
        startPairTimeout(link)
        publish()
        scope.launch(Dispatchers.IO) { link.peer.send(packet) }
    }

    fun confirm(id: String, code: String) {
        val link = links[id]?.takeUnless { it.paired } ?: return
        val expected = code(link) ?: return
        if (!code.trim().equals(expected, ignoreCase = true)) {
            error = R.string.al_pair_failed
            publish()
            return
        }
        scope.launch {
            link.confirmedLocally = true
            applyPair(link, link.pairing.confirm(code.trim(), trust.certificate.publicKey.encoded,
                link.peer.certificate.publicKey.encoded, seconds()))
            publish()
        }
    }

    fun cancelPair(id: String) {
        val link = links[id]?.takeUnless { it.paired } ?: return
        val packet = link.pairing.cancel() ?: return
        link.timeout?.cancel()
        link.confirmedLocally = false
        publish()
        scope.launch(Dispatchers.IO) { link.peer.send(packet) }
    }

    fun unpair(id: String) {
        scope.launch { removeTrust(id, notify = true); publish() }
    }

    private suspend fun removeTrust(id: String, notify: Boolean) {
        if (id !in remembered) return
        val link = links[id]
        if (link != null) {
            link.paired = false
            link.incomingFiles.clear()
            link.fileJob?.cancel()
            link.timeout?.cancel()
        }
        try {
            withContext(Dispatchers.IO) {
                trust.remove(id)
                if (notify) link?.peer?.send(ArchPacket("kdeconnect.pair", mapOf("pair" to false)))
            }
            remembered -= id
            knownNames.remove(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = R.string.al_pair_failed
        } finally {
            link?.peer?.close()
        }
    }

    private fun defaultDisplayName(): String = sanitizeArchDisplayName(
        android.provider.Settings.Global.getString(contentResolver, "device_name").orEmpty(),
        maxUtf8Bytes = 240,
        fallback = "DroidLab",
    )

    fun rename(raw: String) {
        if (!::trust.isInitialized) return
        val name = sanitizeArchDisplayName(raw, maxUtf8Bytes = 240, fallback = "")
        if (raw.isNotBlank() && name.isEmpty()) return
        scope.launch {
            try {
                trust.setDisplayName(name.ifBlank { null })
                displayName = name.ifBlank { defaultDisplayName() }
                startTransport()
            } catch (_: java.io.IOException) {
                error = R.string.al_failed
                publish()
            }
        }
    }

    suspend fun shareText(id: String, text: String): Boolean {
        val link = links[id]?.takeIf { it.paired && ArchShare.TYPE in it.peer.incomingCapabilities } ?: return false
        val packet = ArchShare.packet(text) ?: return false
        return withContext(Dispatchers.IO) { link.peer.send(packet) }
    }

    fun allowFileReception(enabled: Boolean) {
        if (!::trust.isInitialized) return
        scope.launch {
            try {
                trust.setReceiveFiles(enabled)
                receiveFiles = enabled
                if (!enabled) {
                    links.values.forEach { link ->
                        link.incomingFiles.clear()
                        if (link.fileJobIsReceive) link.fileJob?.cancel()
                    }
                }
                publish()
            } catch (_: java.io.IOException) {
                error = R.string.al_failed
                publish()
            }
        }
    }

    fun systemVolume(id: String, percent: Int) {
        val link = links[id] ?: return
        val sink = link.sinks.singleOrNull { it.default } ?: return
        sendFeature(link, ArchSystemVolume.volume(sink, percent))
    }

    fun muteSystemVolume(id: String) {
        val link = links[id] ?: return
        val sink = link.sinks.singleOrNull { it.default } ?: return
        sendFeature(link, ArchSystemVolume.mute(sink))
    }

    private fun sendFiles(id: String, uris: List<android.net.Uri>): Boolean {
        val link = links[id]?.takeIf { it.paired && ArchShare.TYPE in it.peer.incomingCapabilities } ?: return false
        if (link.fileJob != null || uris.size !in 1..32) return false
        startFileJob(link, isReceive = false) { it.send(uris) }
        return true
    }

    private fun sendStagedFiles(id: String, staged: List<ArchStagedFile>): Boolean {
        val link = links[id]?.takeIf { it.paired && ArchShare.TYPE in it.peer.incomingCapabilities } ?: return false
        if (link.fileJob != null || staged.size !in 1..32) return false
        startFileJob(link, isReceive = false) { it.sendStaged(staged) }
        return true
    }

    fun cancelFiles(id: String) {
        links[id]?.let {
            it.incomingFiles.clear()
            it.fileJob?.cancel()
        }
    }

    private fun nextIncoming(link: Link) {
        if (link.fileJob != null || !link.paired || !receiveFiles) return
        val offer = link.incomingFiles.removeFirstOrNull() ?: return
        startFileJob(link, isReceive = true) { it.receive(offer) }
    }

    private fun startFileJob(link: Link, isReceive: Boolean, run: (ArchFileTransfer) -> Unit) {
        val task = ArchFileTransfer(
            contentResolver,
            link.peer,
            canReceive = { !isReceive || receiveFiles },
            onPendingMediaChanged = { addUri, removeUri ->
                addUri?.let { u ->
                    if (::trust.isInitialized) kotlinx.coroutines.runBlocking {
                        runCatching { trust.addPendingReceiveUri(u.toString()) }
                    }
                }
                removeUri?.let { u ->
                    if (::trust.isInitialized) kotlinx.coroutines.runBlocking {
                        runCatching { trust.removePendingReceiveUri(u.toString()) }
                    }
                }
            },
        ) { update ->
            scope.launch {
                if (links[link.peer.id] === link) {
                    link.transfer = update
                    update.received?.let { notifyReceived(it, update.name) }
                    publish()
                }
            }
        }
        link.fileJob = task
        link.fileJobIsReceive = isReceive
        scope.launch {
            withContext(Dispatchers.IO) { run(task) }
            if (link.fileJob === task) {
                link.fileJob = null
                link.fileJobIsReceive = false
                nextIncoming(link)
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notifyReceived(uri: android.net.Uri, name: String) {
        val manager = getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val channel = "archlink_files"
        manager.createNotificationChannel(NotificationChannel(channel, getString(R.string.al_received_file),
            NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val request = uri.hashCode()
        val open = PendingIntent.getActivity(this, request, intent, PendingIntent.FLAG_IMMUTABLE)
        val safeName = sanitizeArchText(name, 160).ifEmpty { getString(R.string.al_received_file) }
        manager.notify("archlink-file", request, NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.lab_mark).setContentTitle(getString(R.string.al_received_file))
            .setContentText(safeName).setContentIntent(open).setAutoCancel(true).build())
    }

    fun ping(id: String) {
        links[id]?.let { sendFeature(it, ArchMedia.ping()) }
    }

    fun media(id: String, player: String, action: ArchMediaAction) {
        val link = links[id] ?: return
        val target = link.players[player] ?: return
        sendFeature(link, ArchMedia.action(target, action))
    }

    fun seek(id: String, player: String, deltaMillis: Long) {
        val link = links[id] ?: return
        val target = link.players[player] ?: return
        sendFeature(link, ArchMedia.seek(target, deltaMillis))
    }

    fun volume(id: String, player: String, percent: Int) {
        val link = links[id] ?: return
        val target = link.players[player] ?: return
        sendFeature(link, ArchMedia.volume(target, percent))
    }

    private fun code(link: Link): String? = link.pairing.pending?.let {
        archVerificationCode(trust.certificate.publicKey.encoded, link.peer.certificate.publicKey.encoded, it.timestamp)
    }

    private fun publish() {
        if (active !== this) return
        val connected = links.values.map { link ->
            ArchDeviceCard(link.peer.id, link.peer.name, true, link.paired,
                (link.peer.incomingCapabilities + link.peer.outgoingCapabilities).size,
                code(link), link.confirmedLocally, link.battery,
                "kdeconnect.ping" in link.peer.incomingCapabilities, link.players.values.toList(),
                link.paired && ArchShare.TYPE in link.peer.incomingCapabilities, link.incomingText, link.sinks, link.transfer)
        }
        val offline = remembered.filterNot { it in links }.sorted().map { id ->
            ArchDeviceCard(id, knownNames[id] ?: id.take(8), false, true)
        }
        mutable.value = ArchViewState(status, connected + offline, error, displayName, receiveFiles, notice)
    }

    private fun startNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.al_notification_channel),
            NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, NOTIFICATION, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, NOTIFICATION, Intent(this, ArchLinkService::class.java).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.lab_mark)
            .setContentTitle(getString(R.string.al_notification_title))
            .setContentText(getString(R.string.al_notification_status))
            .setOnlyAlertOnce(true).setOngoing(true).setContentIntent(open)
            .addAction(0, getString(R.string.al_stop), stop).build()
        startForeground(NOTIFICATION, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
    }

    override fun onDestroy() {
        if (active === this) {
            active = null
            mutable.value = ArchViewState()
        }
        ++generation
        packetQueue.close()
        if (registered) connectivity.unregisterNetworkCallback(network)
        links.values.forEach { it.fileJob?.cancel() }
        scope.cancel()
        clearStagedBatches()
        runCatching { ArchShareStaging.sweep(stagingDir(applicationContext)) }
        val activeTransport = transport
        transport = null
        if (activeTransport != null) {
            CoroutineScope(Dispatchers.IO).launch { activeTransport.close() }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private suspend fun sweepOrphanedPendingDownloads() {
        if (!::trust.isInitialized) return
        val stale = runCatching { trust.takePendingReceiveUris() }.getOrDefault(emptySet())
        for (rawUri in stale) {
            runCatching {
                val uri = android.net.Uri.parse(rawUri)
                contentResolver.delete(uri, "${android.provider.MediaStore.MediaColumns.IS_PENDING}=1", null)
            }
        }
    }

    private fun seconds(): Long = System.currentTimeMillis() / 1000

    companion object {
        private const val START = "com.nammagamingtamil.droidlab.archlink.START"
        private const val SEND_FILES = "com.nammagamingtamil.droidlab.archlink.SEND_FILES"
        private const val EXTRA_STAGED_TOKEN = "staged_token"
        private const val STOP = "com.nammagamingtamil.droidlab.archlink.STOP"
        private const val CHANNEL = "archlink"
        private const val NOTIFICATION = 620
        private val stagedBatches = mutableMapOf<String, List<ArchStagedFile>>()

        private fun stagingDir(context: Context): File = File(context.cacheDir, "archlink_send")

        private fun claimStagedBatch(token: String): List<ArchStagedFile>? =
            synchronized(stagedBatches) { stagedBatches.remove(token) }

        private fun clearStagedBatches() {
            val all = synchronized(stagedBatches) {
                val values = stagedBatches.values.flatten()
                stagedBatches.clear()
                values
            }
            ArchShareStaging.cleanup(all)
        }
        private val mutable = MutableStateFlow(ArchViewState())
        val state = mutable.asStateFlow()
        var active: ArchLinkService? = null
            private set

        private var autoStartOnOpen = true

        fun startOnOpen(context: Context) {
            if (autoStartOnOpen) start(context)
        }

        fun start(context: Context) {
            if (active != null) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, ArchLinkService::class.java).setAction(START))
            } catch (_: IllegalStateException) {
                mutable.value = ArchViewState(ArchStatus.Failed)
            } catch (_: SecurityException) {
                mutable.value = ArchViewState(ArchStatus.Failed)
            }
        }

        suspend fun submitPreparedFiles(context: Context, id: String, uris: List<android.net.Uri>): Boolean {
            if (active == null || uris.size !in 1..32 || uris.any { !validShareStream(it.scheme, it.authority, context.packageName) }) {
                mutable.update { it.copy(error = R.string.al_share_failed) }
                return false
            }
            val resolver = context.contentResolver
            uris.forEach { uri ->
                runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            val persistedUris = runCatching {
                resolver.persistedUriPermissions.filter { it.isReadPermission }.mapTo(hashSetOf()) { it.uri }
            }.getOrDefault(emptySet())
            if (uris.all { it in persistedUris }) {
                return submitFiles(context, id, uris)
            }
            val staged = withContext(Dispatchers.IO) {
                runCatching {
                    val sources = uris.mapNotNull { uri ->
                        resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)
                            ?.use { cursor ->
                                if (!cursor.moveToFirst() || cursor.isNull(1)) return@use null
                                val name = cursor.getString(0) ?: return@use null
                                val size = cursor.getLong(1)
                                ArchStageSource(name, size) { resolver.openInputStream(uri) }
                            }
                    }
                    if (sources.size != uris.size) return@runCatching null
                    val total = sources.sumOf { it.size.coerceAtLeast(0L) }
                    if (total > ArchShareStaging.MAX_STAGED_BYTES) return@runCatching null
                    ArchShareStaging.stage(stagingDir(context), sources)
                }.getOrNull()
            }
            if (staged != null) {
                val token = UUID.randomUUID().toString()
                synchronized(stagedBatches) { stagedBatches[token] = staged }
                val intent = Intent(context, ArchLinkService::class.java)
                    .setAction(SEND_FILES)
                    .putExtra("peer", id)
                    .putExtra(EXTRA_STAGED_TOKEN, token)
                val submitted = try {
                    context.startService(intent) != null
                } catch (_: SecurityException) {
                    false
                } catch (_: IllegalStateException) {
                    false
                }
                if (!submitted) {
                    claimStagedBatch(token)?.let(ArchShareStaging::cleanup)
                    mutable.update { it.copy(error = R.string.al_share_failed) }
                }
                return submitted
            }
            return submitFiles(context, id, uris)
        }

        fun submitFiles(context: Context, id: String, uris: List<android.net.Uri>): Boolean {
            if (active == null || uris.size !in 1..32 || uris.any { !validShareStream(it.scheme, it.authority, context.packageName) }) {
                mutable.update { it.copy(error = R.string.al_share_failed) }
                return false
            }
            val clip = android.content.ClipData.newRawUri("ArchLink", uris.first())
            uris.drop(1).forEach { clip.addItem(android.content.ClipData.Item(it)) }
            val intent = Intent(context, ArchLinkService::class.java).setAction(SEND_FILES)
                .putExtra("peer", id).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = clip }
            val submitted = try {
                context.startService(intent) != null
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalStateException) {
                false
            }
            if (!submitted) mutable.update { it.copy(error = R.string.al_share_failed) }
            return submitted
        }

        fun stop(context: Context) {
            autoStartOnOpen = false
            context.stopService(Intent(context, ArchLinkService::class.java))
        }
    }
}

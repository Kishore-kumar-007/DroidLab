package com.nammagamingtamil.droidlab.feature.audioscope

import android.app.Application
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import com.nammagamingtamil.droidlab.app.LabApplication
import kotlinx.coroutines.CoroutineScope
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

internal data class AudioDevice(val id: String, val name: String, val audioConnected: Boolean?, val supportedCandidate: Boolean)
internal enum class AudioLink { Idle, Connecting, Syncing, Ready, Reconnecting, Disconnected, Unsupported, Error }
internal enum class AudioControl(val part: AudioPart? = null, val tapGesture: AudioTapGesture? = null) {
    Noise, AncStrength, Equalizer, Gaming, Spatial, Dual, Wear, Wind, Voice, HighQuality,
    LeftDouble(AudioPart.LEFT, AudioTapGesture.DOUBLE), RightDouble(AudioPart.RIGHT, AudioTapGesture.DOUBLE),
    LeftTriple(AudioPart.LEFT, AudioTapGesture.TRIPLE), RightTriple(AudioPart.RIGHT, AudioTapGesture.TRIPLE),
}
internal enum class AudioError { Connection, Timeout, Rejected, Unconfirmed, Permission, BluetoothOff }
internal data class AudioScopeState(
    val permissionNeeded: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val devices: List<AudioDevice> = emptyList(),
    val selected: AudioDevice? = null,
    val status: AudioLink = AudioLink.Idle,
    val battery: AudioBattery = AudioBattery(),
    val settings: Map<AudioControl, Int> = emptyMap(),
    val firmware: String? = null,
    val negotiatedCodec: AudioCodec? = null,
    val supportedCodecs: Set<AudioCodec> = emptySet(),
    val busy: AudioControl? = null,
    val error: AudioError? = null,
)

internal fun <C : Any> releaseActiveController(
    current: C?,
    target: C,
    stopTarget: (C) -> Unit,
): C? {
    stopTarget(target)
    return if (current === target) null else current
}

internal class AudioScopeRuntime(app: Application) {
    val mutable = MutableStateFlow(AudioScopeState(permissionNeeded = app.needsAudioBluetoothPermission()))
    val state = mutable.asStateFlow()
    val jobs = AudioSessionJobs()
    var controller: AudioScopeController? = null

    fun releaseActiveController(target: AudioScopeController) {
        controller = releaseActiveController(controller, target) { it.stop() }
    }
}

internal class AudioScopeModel(private val app: Application) : AndroidViewModel(app) {
    private val runtime = (app as LabApplication).audioScope
    private val discovery = AudioBluetooth(app)
    val state = runtime.state
    private var visible = false
    private val changes = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshDevices()
    }

    fun start() {
        if (visible) return
        visible = true
        registerAudioChanges(app, changes)
        refreshDevices()
    }

    fun stop() {
        if (!visible) return
        visible = false
        app.unregisterReceiver(changes)
        discovery.closeProfiles()
    }

    override fun onCleared() = stop()

    fun refreshDevices() {
        if (!visible) return
        runtime.controller?.let {
            discovery.closeProfiles()
            it.refreshDevices()
            return
        }
        val needsPermission = app.needsAudioBluetoothPermission()
        try {
            val enabled = discovery.enabled
            if (enabled) discovery.observeProfiles(::refreshDevices) else discovery.closeProfiles()
            val devices = if (enabled) discovery.devices() else emptyList()
            runtime.mutable.update { old ->
                old.copy(permissionNeeded = needsPermission, bluetoothEnabled = enabled, devices = devices,
                    selected = old.selected?.let { selection -> devices.find { it.id == selection.id } ?: selection.copy(audioConnected = null) })
            }
        } catch (_: SecurityException) {
            runtime.mutable.update { it.copy(permissionNeeded = true, bluetoothEnabled = false, devices = emptyList()) }
        }
    }

    fun connect(device: AudioDevice) {
        if (!visible || !state.value.bluetoothEnabled || !device.supportedCandidate || runtime.controller != null) return
        try {
            AudioScopeService.connect(app, device.id)
        } catch (_: SecurityException) {
            refreshDevices()
        } catch (_: IllegalStateException) {
            runtime.mutable.update { it.copy(error = AudioError.Connection) }
        }
    }

    fun disconnect() {
        runtime.controller?.disconnect()
    }

    fun refresh() {
        refreshDevices()
        runtime.controller?.refresh()
    }

    fun set(control: AudioControl, value: Int) {
        runtime.controller?.set(control, value)
    }
}

private fun registerAudioChanges(context: Context, receiver: BroadcastReceiver) {
    val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED).apply {
        addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
        addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
    }
    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
}

internal class AudioScopeController(
    private val app: Application,
    private val runtime: AudioScopeRuntime,
    private val scope: CoroutineScope,
    private val endService: () -> Unit,
) {
    private val bluetooth = AudioBluetooth(app)
    private val mutable = runtime.mutable
    private val state = runtime.state
    private var caseScan: Job? = null
    private var lastCaseScanAt: Long? = null
    private var actions: Channel<AudioAction>? = null
    private var foreground = false
    private val changes = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshDevices()
    }

    fun start() {
        if (foreground) return
        foreground = true
        registerAudioChanges(app, changes)
        refreshDevices()
    }

    fun stop() {
        if (!foreground) return
        foreground = false
        app.unregisterReceiver(changes)
        runtime.jobs.stop(this)
        actions?.close()
        actions = null
        caseScan?.cancel()
        val current = state.value.status
        if (runtime.controller === this &&
            current in setOf(AudioLink.Connecting, AudioLink.Syncing, AudioLink.Ready, AudioLink.Reconnecting)) {
            disconnected(AudioLink.Disconnected)
        }
        bluetooth.closeProfiles()
    }

    fun refreshDevices() {
        if (!foreground) return
        try {
            if (app.needsAudioBluetoothPermission()) {
                unavailable(AudioError.Permission)
                return
            }
            if (!bluetooth.enabled) {
                unavailable(AudioError.BluetoothOff)
                return
            }
            bluetooth.observeProfiles(::refreshDevices)
            val devices = bluetooth.devices()
            mutable.update { old ->
                old.copy(permissionNeeded = false, bluetoothEnabled = true, devices = devices,
                    selected = old.selected?.let { selection -> devices.find { it.id == selection.id } ?: selection.copy(audioConnected = null) },
                    error = old.error?.takeUnless { it == AudioError.Permission || it == AudioError.BluetoothOff })
            }
        } catch (_: SecurityException) {
            unavailable(AudioError.Permission)
        }
    }

    private fun unavailable(reason: AudioError) {
        runtime.jobs.release(this)
        runtime.jobs.stop(this)
        actions?.close()
        actions = null
        bluetooth.closeProfiles()
        mutable.update { it.copy(permissionNeeded = reason == AudioError.Permission, bluetoothEnabled = false,
            devices = emptyList(), selected = null, battery = AudioBattery(), status = AudioLink.Disconnected,
            settings = emptyMap(), negotiatedCodec = null, supportedCodecs = emptySet(), busy = null, error = reason) }
        endService()
    }

    fun connect(address: String) {
        if (!foreground || !state.value.bluetoothEnabled || actions != null) return
        val device = state.value.devices.firstOrNull { it.id == address && it.supportedCandidate }
        if (device == null) {
            disconnected(AudioLink.Unsupported)
            endService()
            return
        }
        mutable.update { it.copy(selected = device, battery = if (it.selected?.id == address) it.battery.stale() else AudioBattery(), error = null,
            status = if (device.supportedCandidate) AudioLink.Connecting else AudioLink.Unsupported) }
        val queue = Channel<AudioAction>(1)
        actions = queue
        if (!runtime.jobs.start(scope, this) {
            try {
                var reconnects = 0
                while (true) {
                    var wasReady = false
                    try {
                        runLink(device, queue) { wasReady = true }
                        runtime.jobs.release(this)
                        endService()
                        return@start
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: UnsupportedAudioDevice) {
                        disconnected(AudioLink.Unsupported)
                        runtime.jobs.release(this)
                        endService()
                        return@start
                    } catch (_: SecurityException) {
                        unavailable(AudioError.Permission)
                        return@start
                    } catch (failure: IOException) {
                        if ((!wasReady && reconnects == 0) || reconnects >= 2) {
                            disconnected(AudioLink.Error, if (failure is AudioHandshakeTimeout) AudioError.Timeout else AudioError.Connection)
                            runtime.jobs.release(this)
                            endService()
                            return@start
                        }
                        disconnected(AudioLink.Reconnecting)
                        reconnects++
                        delay(2000L * reconnects * reconnects)
                    }
                }
            } finally {
                if (actions === queue) {
                    queue.close()
                    actions = null
                }
            }
        }) {
            queue.close()
            actions = null
        }
    }

    fun disconnect() {
        runtime.jobs.release(this)
        runtime.jobs.stop(this)
        actions?.close()
        actions = null
        disconnected(if (state.value.selected == null) AudioLink.Idle else AudioLink.Disconnected)
        endService()
    }

    private fun disconnected(status: AudioLink, error: AudioError? = null) {
        caseScan?.cancel()
        mutable.update { it.copy(status = status, settings = emptyMap(), firmware = null, negotiatedCodec = null, supportedCodecs = emptySet(), busy = null, battery = it.battery.stale(), error = error) }
    }

    fun refresh() {
        refreshDevices()
        if (state.value.status == AudioLink.Ready && state.value.busy == null) actions?.trySend(AudioAction.Refresh)
    }

    fun set(control: AudioControl, value: Int) {
        val snapshot = state.value
        if (snapshot.status != AudioLink.Ready || snapshot.busy != null || control !in snapshot.settings ||
            snapshot.settings[control] == value || value !in control.range()) return
        if (actions?.trySend(AudioAction.Setting(control, value))?.isSuccess == true) {
            mutable.update { it.copy(busy = control, error = null) }
        }
    }

    private suspend fun runLink(device: AudioDevice, queue: Channel<AudioAction>, onReady: () -> Unit) = coroutineScope {
        val socket = bluetooth.connect(device)
        try {
            mutable.update { it.copy(status = AudioLink.Syncing) }
            val incoming = Channel<AudioPacket>(32)
            val reader = launch {
                try {
                    val framer = AudioFramer()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = socketOperation(socket) { socket.inputStream.read(buffer) }
                        if (count < 0) throw IOException("RFCOMM closed")
                        for (frame in framer.feed(buffer, count)) {
                            if (frame.command == 0x812f) AudioProtocol.batchReplies(frame).forEach { incoming.send(it) }
                            else incoming.send(frame)
                        }
                    }
                } catch (failure: IOException) {
                    incoming.close(failure)
                }
            }
            try {
                val session = AudioControlSession(incoming, send = { packet ->
                    val wire = AudioProtocol.encode(packet)
                    val sent = withTimeoutOrNull(2_000) {
                        socketOperation(socket) { socket.outputStream.write(wire); socket.outputStream.flush() }
                        true
                    }
                    if (sent == null) throw AudioHandshakeTimeout()
                }, settingChanged = { values -> mutable.update { it.copy(settings = values) } },
                    batteryChanged = ::batteryChanged,
                    firmwareChanged = { version -> mutable.update { it.copy(firmware = version) } },
                    codecChanged = { negotiated, supported ->
                        mutable.update { it.copy(negotiatedCodec = negotiated, supportedCodecs = supported) }
                    })
                session.synchronize()
                mutable.update { it.copy(status = AudioLink.Ready, error = null) }
                onReady()
                maybeScanCase()
                while (true) {
                    select<Unit> {
                        incoming.onReceive { session.observe(it) }
                        queue.onReceive { action ->
                            val error = when (action) {
                                AudioAction.Refresh -> {
                                    session.refresh()
                                    maybeScanCase()
                                    null
                                }
                                is AudioAction.Setting -> session.change(action.control, action.value)
                            }
                            mutable.update { it.copy(busy = null, error = error) }
                        }
                    }
                }
            } finally {
                reader.cancel()
                incoming.cancel()
            }
        } finally {
            closeAudioSocket(socket)
        }
    }

    private fun batteryChanged(levels: Map<AudioPart, AudioBatteryReading?>) {
        val now = SystemClock.elapsedRealtime()
        mutable.update { it.copy(battery = it.battery.merge(levels, now)) }
        maybeScanCase()
    }

    private fun maybeScanCase() {
        val snapshot = state.value
        val device = snapshot.selected ?: return
        val now = SystemClock.elapsedRealtime()
        if (snapshot.status != AudioLink.Ready || !hasAudioCaseScanPermission(app) ||
            snapshot.battery.case?.freshness(now) == AudioBatteryFreshness.Live ||
            caseScan?.isActive == true || lastCaseScanAt?.let { now - it < 300_000 } == true) return
        lastCaseScanAt = now
        val previousCase = snapshot.battery.case
        caseScan = scope.launch {
            val result = scanAir7Case(app, device.id) ?: return@launch
            mutable.update {
                if (it.status != AudioLink.Ready || it.selected?.id != device.id || it.battery.case != previousCase) it
                else it.copy(battery = it.battery.merge(mapOf(AudioPart.CASE to result), SystemClock.elapsedRealtime()))
            }
        }
    }
}

internal fun AudioControl.range(): IntRange = when (this) {
    AudioControl.Noise -> 0..2
    AudioControl.AncStrength, AudioControl.Equalizer -> 0..3
    else -> tapGesture?.choices?.indices ?: 0..1
}

private sealed interface AudioAction {
    data object Refresh : AudioAction
    data class Setting(val control: AudioControl, val value: Int) : AudioAction
}

internal class AudioHandshakeTimeout : IOException()
internal class UnsupportedAudioDevice : IOException()

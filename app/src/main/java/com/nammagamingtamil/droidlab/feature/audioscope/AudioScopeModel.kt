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
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
    Noise, AncStrength, Equalizer, Gaming, Spatial, Dual, Wear, Wind, Voice,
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
    val busy: AudioControl? = null,
    val error: AudioError? = null,
)

internal class AudioScopeModel(private val app: Application) : AndroidViewModel(app) {
    private val bluetooth = AudioBluetooth(app)
    private val mutable = MutableStateFlow(AudioScopeState(permissionNeeded = app.needsAudioBluetoothPermission()))
    val state = mutable.asStateFlow()
    private var connection: Job? = null
    private var batteryExpiry: Job? = null
    private var actions: Channel<AudioAction>? = null
    private var foreground = false
    private val changes = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshDevices()
    }

    fun start() {
        if (foreground) return
        foreground = true
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED).apply {
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        }
        // Android Bluetooth broadcasts can originate in the privileged Bluetooth process.
        ContextCompat.registerReceiver(app, changes, filter, ContextCompat.RECEIVER_EXPORTED)
        refreshDevices()
    }

    fun stop() {
        if (!foreground) return
        foreground = false
        app.unregisterReceiver(changes)
        disconnect()
        bluetooth.closeProfiles()
    }

    override fun onCleared() {
        stop()
        super.onCleared()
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
        disconnect()
        bluetooth.closeProfiles()
        mutable.update { it.copy(permissionNeeded = reason == AudioError.Permission, bluetoothEnabled = false,
            devices = emptyList(), selected = null, battery = AudioBattery(), error = reason) }
    }

    fun connect(device: AudioDevice) {
        if (!foreground || !state.value.bluetoothEnabled) return
        val previous = connection
        disconnect()
        mutable.update { it.copy(selected = device, battery = AudioBattery(), error = null,
            status = if (device.supportedCandidate) AudioLink.Connecting else AudioLink.Unsupported) }
        if (!device.supportedCandidate) return

        val queue = Channel<AudioAction>(1)
        actions = queue
        connection = viewModelScope.launch {
            previous?.join()
            var reconnects = 0
            while (true) {
                var wasReady = false
                try {
                    runLink(device, queue) { wasReady = true }
                    return@launch
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: UnsupportedAudioDevice) {
                    disconnected(AudioLink.Unsupported)
                    return@launch
                } catch (_: SecurityException) {
                    unavailable(AudioError.Permission)
                    return@launch
                } catch (failure: IOException) {
                    if ((!wasReady && reconnects == 0) || reconnects >= 2) {
                        disconnected(AudioLink.Error, if (failure is AudioHandshakeTimeout) AudioError.Timeout else AudioError.Connection)
                        return@launch
                    }
                    disconnected(AudioLink.Reconnecting)
                    reconnects++
                    delay(1500L * reconnects)
                }
            }
        }
    }

    fun disconnect() {
        connection?.cancel()
        actions?.close()
        actions = null
        disconnected(if (state.value.selected == null) AudioLink.Idle else AudioLink.Disconnected)
    }

    private fun disconnected(status: AudioLink, error: AudioError? = null) {
        batteryExpiry?.cancel()
        mutable.update { it.copy(status = status, settings = emptyMap(), firmware = null, busy = null, battery = it.battery.stale(), error = error) }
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
                    batteryChanged = ::batteryChanged, firmwareChanged = { version -> mutable.update { it.copy(firmware = version) } })
                session.synchronize()
                mutable.update { it.copy(status = AudioLink.Ready, error = null) }
                onReady()
                while (true) {
                    select<Unit> {
                        incoming.onReceive { session.observe(it) }
                        queue.onReceive { action ->
                            val error = when (action) {
                                AudioAction.Refresh -> {
                                    session.refresh()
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
        mutable.update { it.copy(battery = it.battery.merge(levels)) }
        batteryExpiry?.cancel()
        batteryExpiry = viewModelScope.launch {
            delay(7 * 60_000L)
            mutable.update { it.copy(battery = it.battery.stale()) }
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

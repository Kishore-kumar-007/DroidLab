// SPDX-License-Identifier: GPL-3.0-or-later
// RFCOMM service selection and socket watchdog adapted from QuickBuds v6.5.1,
// Copyright (C) 2026 spizganed and QuickBuds contributors.
package com.nammagamingtamil.droidlab.feature.audioscope

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private val vendorServices = listOf(
    UUID.fromString("0000079a-d102-11e1-9b23-00025b00a5a5"),
    UUID.fromString("00001107-d102-11e1-9b23-00025b00a5a5"),
)
private val serialService = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

internal fun Context.needsAudioBluetoothPermission(): Boolean =
    Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED

internal fun audioScopeCandidate(name: String, offersVendorService: Boolean): Boolean =
    offersVendorService || name.filter(Char::isLetterOrDigit).equals("realmeBudsAir7", ignoreCase = true)

/** An RFCOMM socket belongs to one foreground control session. No A2DP or HFP changes. */
@SuppressLint("MissingPermission")
internal class AudioBluetooth(private val context: Context) {
    private val adapter: BluetoothAdapter?
        get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var listening = false
    private val profiles = mutableMapOf<Int, BluetoothProfile>()
    private var listener: BluetoothProfile.ServiceListener? = null

    val enabled: Boolean get() = !context.needsAudioBluetoothPermission() && adapter?.isEnabled == true

    fun devices(): List<AudioDevice> {
        if (!enabled) return emptyList()
        return adapter?.bondedDevices.orEmpty().map { device ->
            val name = device.name.orEmpty()
            val audio = profiles.values.takeIf { it.isNotEmpty() }?.any {
                it.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED
            }
            AudioDevice(device.address, name, audio, audioScopeCandidate(name, device.uuids.orEmpty().any { it.uuid in vendorServices }))
        }.sortedWith(compareByDescending<AudioDevice> { it.audioConnected == true }.thenByDescending { it.supportedCandidate }.thenBy { it.name })
    }

    fun observeProfiles(changed: () -> Unit) {
        if (listening || !enabled) return
        listening = true
        val observer = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (listener !== this) {
                    adapter?.closeProfileProxy(profile, proxy)
                    return
                }
                profiles[profile] = proxy
                changed()
            }
            override fun onServiceDisconnected(profile: Int) {
                if (listener !== this) return
                profiles.remove(profile)
                changed()
            }
        }
        listener = observer
        adapter?.getProfileProxy(context, observer, BluetoothProfile.A2DP)
        adapter?.getProfileProxy(context, observer, BluetoothProfile.HEADSET)
    }

    fun closeProfiles() {
        listening = false
        listener = null
        for ((type, profile) in profiles) adapter?.closeProfileProxy(type, profile)
        profiles.clear()
    }

    suspend fun connect(device: AudioDevice): BluetoothSocket {
        val remote = adapter?.getRemoteDevice(device.id) ?: throw IOException()
        val offered = remote.uuids.orEmpty().map { it.uuid }
        val services = if (offered.isNotEmpty() && vendorServices.none { it in offered } && serialService in offered)
            vendorServices + serialService else vendorServices
        for (insecure in listOf(false, true)) for (uuid in services) {
            val socket = try {
                if (insecure) remote.createInsecureRfcommSocketToServiceRecord(uuid)
                else remote.createRfcommSocketToServiceRecord(uuid)
            } catch (_: IOException) { continue }
            try {
                val connected = withTimeoutOrNull(12_000) { socketOperation(socket) { socket.connect(); true } }
                if (connected == true) return socket
            } catch (_: IOException) {
                closeAudioSocket(socket)
            }
        }
        throw IOException("No compatible RFCOMM socket")
    }
}

internal fun closeAudioSocket(socket: BluetoothSocket) {
    try { socket.close() } catch (_: IOException) { }
}

internal suspend fun <T> socketOperation(socket: BluetoothSocket, operation: () -> T): T =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { closeAudioSocket(socket) }
        Dispatchers.IO.dispatch(continuation.context) {
            if (continuation.isActive) {
                try {
                    continuation.resume(operation())
                } catch (failure: Exception) {
                    continuation.resumeWithException(failure)
                }
            }
        }
    }

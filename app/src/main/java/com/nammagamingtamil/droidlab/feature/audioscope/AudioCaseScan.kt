package com.nammagamingtamil.droidlab.feature.audioscope

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal fun hasAudioCaseScanPermission(context: Context): Boolean = Build.VERSION.SDK_INT >= 31 &&
    context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED

/** A single identity-filtered scan after the RFCOMM session has verified the Air 7 product. */
@SuppressLint("MissingPermission")
internal suspend fun scanAir7Case(context: Context, pairedAddress: String): AudioBatteryReading? {
    if (!hasAudioCaseScanPermission(context)) return null
    val address = pairedAddress.uppercase(Locale.ROOT)
    if (!BluetoothAdapter.checkBluetoothAddress(address)) return null
    val scanner = try {
        context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner
    } catch (_: SecurityException) { null } ?: return null
    val service = ParcelUuid.fromString(AudioCaseAdvert.fastPairService)
    val filters = AudioCaseAdvert.companyIds.map { id ->
        ScanFilter.Builder().setDeviceAddress(address).setManufacturerData(id, byteArrayOf()).build()
    } + ScanFilter.Builder().setDeviceAddress(address).setServiceData(service, byteArrayOf()).build()

    return withTimeoutOrNull(10_000L) {
        suspendCancellableCoroutine { continuation ->
            val finished = AtomicBoolean(false)
            val callback = object : ScanCallback() {
                fun finish(reading: AudioBatteryReading?) {
                    if (finished.compareAndSet(false, true)) {
                        runCatching { scanner.stopScan(this) }
                        continuation.resume(reading)
                    }
                }

                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val record = result.scanRecord ?: return
                    val sender = try { result.device.address } catch (_: SecurityException) { return }
                    val manufacturer = AudioCaseAdvert.companyIds.firstNotNullOfOrNull(record::getManufacturerSpecificData)
                    val reading = AudioCaseAdvert.readCase(address, sender, manufacturer, record.getServiceData(service))
                    if (reading != null) finish(reading)
                }

                override fun onScanFailed(errorCode: Int) = finish(null)
            }

            continuation.invokeOnCancellation {
                if (finished.compareAndSet(false, true)) runCatching { scanner.stopScan(callback) }
            }
            try {
                if (continuation.isActive) scanner.startScan(filters,
                    ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build(), callback)
                // Also stop if cancellation happened between checking activity and registering the scan.
                if (!continuation.isActive) runCatching { scanner.stopScan(callback) }
            } catch (_: SecurityException) {
                callback.finish(null)
            } catch (_: IllegalStateException) {
                callback.finish(null)
            }
        }
    }
}

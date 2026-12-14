package com.nammagamingtamil.droidlab.feature.systemlab

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.view.WindowManager
import java.io.File
import java.net.NetworkInterface

internal data class Capacity(val total: Long, val available: Long)
internal data class MonitorSample(val uptime: Long, val ram: Capacity, val storage: List<Pair<Int, Capacity>>,
    val battery: BatteryReading, val batteryStatus: Int, val plugged: Boolean?,
    val thermal: Int?, val rx: Long, val tx: Long, val elapsed: Long)
internal data class LinkReading(val name: String, val active: Boolean, val addresses: List<String>,
    val gateways: List<String>, val dns: List<String>)
internal data class NetworkReading(val transports: List<Int>, val metered: Boolean?,
    val validated: Boolean?, val links: List<LinkReading>, val wifi: WifiInfo?)

@Suppress("DEPRECATION") // SDK 29 display fallback and package flag overloads.
internal class AndroidMeasurements(private val context: Context) {
    private val packages = context.packageManager
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val batteryManager = context.getSystemService(BatteryManager::class.java)

    val display get() = context.getSystemService(WindowManager::class.java).defaultDisplay
    fun sensors(): List<Sensor> = sensorManager.getSensorList(Sensor.TYPE_ALL).sortedBy { it.name }
    fun capabilities(): List<String> = packages.systemAvailableFeatures.mapNotNull { it.name }.sorted()
    fun deviceSecure(): Boolean = context.getSystemService(KeyguardManager::class.java).isDeviceSecure
    fun apps(): List<Pair<String, String>> = packages.getInstalledApplications(0)
        .map { it.packageName to it.loadLabel(packages).toString() }.sortedBy { it.second.lowercase() }

    fun permissions(name: String): List<Pair<String, Boolean?>>? = try {
        val pkg = packages.getPackageInfo(name, PackageManager.GET_PERMISSIONS)
        com.nammagamingtamil.droidlab.core.model.requestedPermissions(pkg)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }

    fun frequencies(): List<Pair<String, Long>> = runCatching {
        val policies = File("/sys/devices/system/cpu/cpufreq").listFiles().orEmpty()
        policies.filter { it.name.matches(Regex("policy[0-9]+")) }.sortedBy { it.name }
            .take(64).mapNotNull { policy ->
                runCatching { policy.resolve("scaling_cur_freq").bufferedReader().use { it.readLine() }
                    .trim().toLong().takeIf { it > 0 }?.let { policy.name to it } }.getOrNull()
            }
    }.getOrDefault(emptyList())

    fun monitor(): MonitorSample {
        val ram = ActivityManager.MemoryInfo().apply { activityManager.getMemoryInfo(this) }
        val charge = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = charge?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN) ?: 1
        val storage = mutableListOf<Pair<Int, Capacity>>()
        stat(Environment.getDataDirectory())?.let { storage += 0 to it }
        context.getExternalFilesDirs(null).drop(1).forEachIndexed { index, file ->
            file?.let(::stat)?.let { storage += index + 1 to it }
        }
        return MonitorSample(SystemClock.elapsedRealtime(), Capacity(ram.totalMem, ram.availMem),
            storage, batteryReading(
                charge?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1,
                charge?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1,
                charge?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE,
                charge?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1,
                batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
                status == BatteryManager.BATTERY_STATUS_CHARGING,
            ), status, charge?.takeIf { it.hasExtra(BatteryManager.EXTRA_PLUGGED) }
                ?.let { it.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0 },
            runCatching { power.currentThermalStatus }.getOrNull(),
            TrafficStats.getTotalRxBytes(), TrafficStats.getTotalTxBytes(), SystemClock.elapsedRealtime())
    }

    fun network(): NetworkReading? = try {
        val active = connectivity.activeNetwork
        val caps = active?.let(connectivity::getNetworkCapabilities)
        val transports = listOf(NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_CELLULAR,
            NetworkCapabilities.TRANSPORT_ETHERNET, NetworkCapabilities.TRANSPORT_VPN,
            NetworkCapabilities.TRANSPORT_BLUETOOTH).filter { caps?.hasTransport(it) == true }
        val links = connectivity.allNetworks.mapNotNull { network ->
            val properties = connectivity.getLinkProperties(network) ?: return@mapNotNull null
            LinkReading(properties.interfaceName.orEmpty(), network == active,
                properties.linkAddresses.map { "${it.address.hostAddress}/${it.prefixLength}" },
                properties.routes.filter { it.isDefaultRoute }.mapNotNull { it.gateway?.hostAddress },
                properties.dnsServers.mapNotNull { it.hostAddress })
        }.sortedByDescending { it.active }
        val known = links.map { it.name }.toSet()
        val localOnly = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().filter { it.name !in known && it.isUp }
                .mapNotNull { iface ->
                    val addresses = iface.interfaceAddresses.mapNotNull { entry ->
                        entry.address?.hostAddress?.let { "$it/${entry.networkPrefixLength}" }
                    }
                    if (addresses.isEmpty()) null else LinkReading(iface.name, false, addresses, emptyList(), emptyList())
                }
        }.getOrDefault(emptyList())
        NetworkReading(transports, active?.let { connectivity.isActiveNetworkMetered },
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED), links + localOnly,
            caps?.transportInfo as? WifiInfo)
    } catch (_: SecurityException) {
        null
    }

    private fun stat(file: File): Capacity? = runCatching {
        StatFs(file.path).let { Capacity(it.totalBytes, it.availableBytes) }
    }.getOrNull()
}

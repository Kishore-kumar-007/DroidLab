// SPDX-License-Identifier: GPL-3.0-or-later
package com.nammagamingtamil.droidlab.feature.archlink

import android.content.Context
import android.net.Network
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.net.Inet4Address

/** DNS-SD provides discovery hints only. UDP and mutual TLS establish identity. */
@Suppress("DEPRECATION")
internal class ArchMdns(context: Context, private val onAddress: (Inet4Address) -> Unit) {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val multicast = context.getSystemService(WifiManager::class.java)
        ?.createMulticastLock("DroidLab ArchLink")?.apply { setReferenceCounted(false) }
    private val handler = Handler(Looper.getMainLooper())
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null
    private var closed = false
    private var network: Network? = null
    private val timeout = Runnable { stopDiscovery() }

    fun announce(identity: ArchIdentity, port: Int, localNetwork: Network) {
        handler.post {
            if (closed || registration != null) return@post
            network = localNetwork
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) = Unit
                override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
                override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) {
                    handler.post { if (registration === this) registration = null }
                }
                override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) = Unit
            }
            registration = listener
            runCatching {
                val safeName = sanitizeArchDisplayName(identity.name, 240, "DroidLab")
                val info = NsdServiceInfo().apply {
                    serviceName = identity.id
                    serviceType = type
                    setPort(port)
                    if (Build.VERSION.SDK_INT >= 33) setNetwork(localNetwork)
                    setAttribute("id", identity.id)
                    setAttribute("name", safeName)
                    setAttribute("type", identity.type)
                    setAttribute("protocol", identity.protocol.toString())
                }
                nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
            }.onFailure { registration = null }
        }
    }

    fun refresh(selfId: String) {
        handler.post {
            if (closed || discovery != null) return@post
            val seen = mutableSetOf<String>()
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStopDiscoveryFailed(serviceType: String, error: Int) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, error: Int) {
                    handler.post { if (discovery === this) stopDiscovery() }
                }
                override fun onServiceLost(info: NsdServiceInfo) = Unit
                override fun onServiceFound(info: NsdServiceInfo) {
                    val session = this
                    if (info.serviceType.trimEnd('.') != type || info.serviceName == selfId) return
                    handler.post found@{
                        if (discovery !== session || seen.size >= 24 || !seen.add(info.serviceName)) return@found
                        runCatching { nsd.resolveService(info, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, error: Int) = Unit
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                handler.post resolved@{
                                    if (discovery !== session) return@resolved
                                    if (Build.VERSION.SDK_INT >= 33 && info.network?.let { it != network } == true) {
                                        return@resolved
                                    }
                                    val addresses = if (Build.VERSION.SDK_INT >= 34) info.hostAddresses
                                        else listOfNotNull(info.host)
                                    addresses.filterIsInstance<Inet4Address>().firstOrNull()?.let(onAddress)
                                }
                            }
                        }) }
                    }
                }
            }
            discovery = listener
            runCatching {
                multicast?.acquire()
                val localNetwork = network
                if (Build.VERSION.SDK_INT >= 33 && localNetwork != null) {
                    nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, localNetwork, handler::post, listener)
                } else {
                    nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
                }
                handler.postDelayed(timeout, 12_000)
            }.onFailure { stopDiscovery() }
        }
    }

    private fun stopDiscovery() {
        handler.removeCallbacks(timeout)
        discovery?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        discovery = null
        if (multicast?.isHeld == true) multicast.release()
    }

    fun close() {
        val shutdown = {
            closed = true
            stopDiscovery()
            registration?.let { runCatching { nsd.unregisterService(it) } }
            registration = null
        }
        if (Looper.myLooper() == Looper.getMainLooper()) shutdown() else handler.post(shutdown)
    }

    private companion object {
        const val type = "_kdeconnect._udp"
    }
}

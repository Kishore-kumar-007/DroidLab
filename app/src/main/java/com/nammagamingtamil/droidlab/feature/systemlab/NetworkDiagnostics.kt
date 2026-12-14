package com.nammagamingtamil.droidlab.feature.systemlab

import android.net.ConnectivityManager
import android.net.DnsResolver
import android.net.InetAddresses
import android.net.Network
import android.os.CancellationSignal
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal enum class NetworkCheck { Dns, Tcp, Ping }
internal enum class CheckOutcome { Invalid, NoNetwork, Timeout, NoAnswer, Unavailable, Success, Failed }

internal data class CheckResult(val outcome: CheckOutcome, val addresses: List<String> = emptyList(),
    val millis: Long? = null, val rttMillis: Double? = null, val replies: Int? = null, val count: Int? = null)

internal class NetworkDiagnostics(private val connectivity: ConnectivityManager) {
    suspend fun run(check: NetworkCheck, host: String, port: Int?, count: Int?, timeout: Int?): CheckResult {
        val target = host.trim()
        if (!validTarget(target) || (check == NetworkCheck.Tcp && (port == null || port !in 1..65535)) ||
            (check == NetworkCheck.Ping && (count == null || count !in 1..5)) ||
            (check != NetworkCheck.Dns && (timeout == null || timeout !in 1..5))) return CheckResult(CheckOutcome.Invalid)
        return try {
            val numeric = runCatching { InetAddresses.parseNumericAddress(target) }.getOrNull()
            if (numeric == null && ':' in target) return CheckResult(CheckOutcome.Invalid)
            val network = connectivity.activeNetwork ?: return CheckResult(CheckOutcome.NoNetwork)
            val addresses = if (numeric != null) listOf(numeric)
                else diagnosticWithin(5000) { resolve(network, target) }
                    ?: return CheckResult(CheckOutcome.Timeout)
            val address = addresses.firstOrNull() ?: return CheckResult(CheckOutcome.NoAnswer)
            when (check) {
                NetworkCheck.Dns -> CheckResult(CheckOutcome.Success, addresses.mapNotNull { it.hostAddress }.distinct())
                NetworkCheck.Tcp -> tcp(network, address, port!!, timeout!! * 1000)
                NetworkCheck.Ping -> ping(address, count!!, timeout!!)
            }
        } catch (_: java.net.SocketTimeoutException) {
            CheckResult(CheckOutcome.Timeout)
        } catch (_: DnsResolver.DnsException) {
            CheckResult(CheckOutcome.NoAnswer)
        } catch (_: IOException) {
            CheckResult(CheckOutcome.Failed)
        } catch (_: SecurityException) {
            CheckResult(CheckOutcome.Unavailable)
        }
    }

    private suspend fun resolve(network: Network, host: String): List<InetAddress> =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            DnsResolver.getInstance().query(network, host, DnsResolver.FLAG_EMPTY,
                { action -> Dispatchers.IO.dispatch(EmptyCoroutineContext, action) }, signal,
                object : DnsResolver.Callback<List<InetAddress>> {
                    override fun onAnswer(answer: List<InetAddress>, rcode: Int) {
                        cont.resume(if (rcode == 0) answer else emptyList())
                    }
                    override fun onError(error: DnsResolver.DnsException) = cont.resumeWithException(error)
                })
        }

    private suspend fun tcp(network: Network, address: InetAddress, port: Int, timeout: Int): CheckResult =
        suspendCancellableCoroutine { cont ->
            val socket = Socket()
            cont.invokeOnCancellation { runCatching { socket.close() } }
            Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                try {
                    val duration = socket.use {
                        network.bindSocket(it)
                        val start = SystemClock.elapsedRealtime()
                        it.connect(InetSocketAddress(address, port), timeout)
                        SystemClock.elapsedRealtime() - start
                    }
                    cont.resume(CheckResult(CheckOutcome.Success, millis = duration))
                } catch (error: Exception) {
                    cont.resumeWithException(error)
                }
            }
        }

    private suspend fun ping(address: InetAddress, count: Int, timeout: Int): CheckResult =
        suspendCancellableCoroutine { cont ->
            val active = java.util.concurrent.atomic.AtomicReference<Process?>()
            cont.invokeOnCancellation { active.get()?.destroyForcibly() }
            Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                try {
                    val binary = if (address is java.net.Inet6Address) "/system/bin/ping6" else "/system/bin/ping"
                    val target = address.hostAddress
                    if (target == null || !validTarget(target) || !File(binary).canExecute()) {
                        cont.resume(CheckResult(CheckOutcome.Unavailable))
                        return@dispatch
                    }
                    if (!cont.isActive) return@dispatch
                    val process = ProcessBuilder(binary, "-n", "-c", count.toString(), "-W", timeout.toString(), target)
                        .redirectErrorStream(true).apply { environment()["LC_ALL"] = "C" }.start()
                    active.set(process)
                    try {
                        if (!cont.isActive) return@dispatch
                        if (!process.waitFor((count * (timeout + 1) + 2).toLong(), TimeUnit.SECONDS)) {
                            cont.resume(CheckResult(CheckOutcome.Timeout))
                        } else {
                            val output = process.inputStream.bufferedReader().use { it.readText() }
                            cont.resume(readPingResult(output, count))
                        }
                    } finally {
                        process.destroyForcibly()
                        active.set(null)
                    }
                } catch (_: IOException) {
                    cont.resume(CheckResult(CheckOutcome.Unavailable))
                } catch (_: SecurityException) {
                    cont.resume(CheckResult(CheckOutcome.Unavailable))
                }
            }
        }
}

internal fun readPingResult(output: String, count: Int): CheckResult {
    val replies = Regex("([0-9]+) (?:packets? )?received").find(output)
        ?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 0..count }
        ?: return CheckResult(CheckOutcome.Unavailable)
    val average = Regex("min/avg/max(?:/\\w+)? = [0-9.]+/([0-9.]+)/")
        .find(output)?.groupValues?.get(1)?.toDoubleOrNull()
    return CheckResult(CheckOutcome.Success, rttMillis = average, replies = replies, count = count)
}

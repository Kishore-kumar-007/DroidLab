package com.nammagamingtamil.droidlab.feature.systemlab

import kotlinx.coroutines.withTimeoutOrNull

internal fun usedBytes(total: Long, available: Long): Long? =
    if (total > 0 && available in 0..total) total - available else null

internal data class BatteryReading(
    val percent: Int?, val temperatureC: Double?, val volts: Double?, val milliamps: Double?,
    val chargingWatts: Double?,
)

internal fun batteryReading(level: Int, scale: Int, tenthsC: Int, millivolts: Int,
    microamps: Long, charging: Boolean): BatteryReading {
    val volts = millivolts.takeIf { it > 0 }?.div(1000.0)
    val current = microamps.takeIf { it in -100_000_000L..100_000_000L }?.div(1000.0)
    return BatteryReading(
        if (scale > 0 && level in 0..scale) (100L * level / scale).toInt() else null,
        tenthsC.takeIf { it in -1000..2000 }?.div(10.0), volts, current,
        if (charging && current != null && current > 0 && volts != null) volts * current / 1000 else null,
    )
}

internal fun rate(previous: Long, current: Long, millis: Long): Double? =
    if (millis > 0 && previous >= 0 && current >= previous) (current - previous) * 1000.0 / millis else null

internal data class Ipv4Subnet(val network: String, val broadcast: String, val mask: String,
    val addresses: Long, val usable: Long)

private fun ipv4Number(value: String): Long? {
    val octets = value.split('.')
    if (octets.size != 4) return null
    var address = 0L
    for (octet in octets) {
        if (!octet.matches(Regex("0|[1-9][0-9]{0,2}"))) return null
        val number = octet.toInt()
        if (number > 255) return null
        address = address * 256 + number
    }
    return address
}

internal fun ipv4Subnet(value: String): Ipv4Subnet? {
    val (ip, bits) = value.trim().split('/', limit = 2).takeIf { it.size == 2 } ?: return null
    val address = ipv4Number(ip) ?: return null
    val prefix = bits.takeIf { it.matches(Regex("0|[1-9][0-9]?")) }?.toInt()?.takeIf { it in 0..32 } ?: return null
    val count = 1L shl (32 - prefix)
    val mask = 0xffffffffL xor (count - 1)
    val network = address and mask
    fun dotted(number: Long) = (3 downTo 0).joinToString(".") { ((number shr (it * 8)) and 255).toString() }
    return Ipv4Subnet(dotted(network), dotted(network + count - 1), dotted(mask), count,
        if (prefix >= 31) count else count - 2)
}

internal fun validTarget(value: String): Boolean {
    if (value.length !in 1..253) return false
    if (':' in value) return value.matches(Regex("[0-9A-Fa-f:.]+"))
    if (value.all { it in "0123456789." }) return ipv4Number(value) != null
    return value.removeSuffix(".").split('.').all { it.matches(Regex("[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?")) }
}

internal data class ReportField(val label: String, val value: String, val sensitive: Boolean = false)

internal fun diagnosticReport(fields: List<ReportField>, includeSensitive: Boolean): String =
    fields.filter { includeSensitive || !it.sensitive }.joinToString("\n") { "${it.label}: ${it.value}" }

internal suspend fun <T> diagnosticWithin(timeoutMillis: Long, run: suspend () -> T): T? =
    withTimeoutOrNull(timeoutMillis) { run() }

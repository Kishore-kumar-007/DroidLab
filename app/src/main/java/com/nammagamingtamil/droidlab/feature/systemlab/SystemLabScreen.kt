package com.nammagamingtamil.droidlab.feature.systemlab

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTab
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTabBar
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.Page
import com.nammagamingtamil.droidlab.core.designsystem.Section
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.onModuleAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val sections = listOf(R.string.sl_device, R.string.sl_monitor, R.string.sl_network, R.string.sl_security)

private val systemTabs = listOf(
    LabModuleTab(0, LabIcons.SystemLab, R.string.sl_device),
    LabModuleTab(1, LabIcons.Monitor, R.string.sl_monitor),
    LabModuleTab(2, LabIcons.Network, R.string.sl_network),
    LabModuleTab(3, LabIcons.Shield, R.string.sl_security),
)

@Composable
internal fun SystemLabScreen() {
    val context = LocalContext.current
    val readings = remember(context) { AndroidMeasurements(context) }
    var section by rememberSaveable { mutableIntStateOf(0) }
    val holder = rememberSaveableStateHolder()
    val tokens = LabThemeTokens.current
    val colors = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = colors.copy(
        primary = moduleAccent(systemlab, tokens.isDark),
        onPrimary = onModuleAccent(systemlab, tokens.isDark),
    )) {
        Column(Modifier.fillMaxSize()) {
            LabModuleTabBar(
                module = systemlab,
                tabs = systemTabs,
                selected = section,
                onSelect = { section = it },
            )
            holder.SaveableStateProvider(section) {
                key(section) {
                    Page(sections[section]) {
                        when (section) {
                            0 -> Device(readings)
                            1 -> Monitor(readings)
                            2 -> Network(readings)
                            3 -> Security(readings)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Reading(label: Int, value: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(value?.takeIf(String::isNotBlank) ?: stringResource(R.string.sl_unavailable)) }
    }
}

@Composable
private fun Device(readings: AndroidMeasurements) {
    val display = readings.display
    val sensorList by produceState(emptyList<Sensor>(), readings) {
        value = withContext(Dispatchers.IO) { readings.sensors() }
    }
    val renderer by produceState<String?>(null, readings) {
        value = withContext(Dispatchers.IO) { gpuRenderer() }
    }
    val frequencies by produceState(emptyList<Pair<String, Long>>(), readings) {
        value = withContext(Dispatchers.IO) { readings.frequencies() }
    }
    val features by produceState(emptyList<String>(), readings) {
        value = withContext(Dispatchers.IO) { readings.capabilities() }
    }
    Reading(R.string.sl_model, "${Build.MANUFACTURER} ${Build.MODEL} · ${Build.DEVICE}")
    Reading(R.string.sl_soc, if (Build.VERSION.SDK_INT >= 31) {
        listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL).filterNot { it.equals("unknown", true) }.joinToString(" ")
    } else null)
    Reading(R.string.sl_cpu, Build.SUPPORTED_ABIS.joinToString(" / "))
    Reading(R.string.sl_cores, Runtime.getRuntime().availableProcessors().toString())
    Reading(R.string.sl_frequency, frequencies.takeIf { it.isNotEmpty() }?.map { (name, khz) ->
        stringResource(R.string.sl_cpu_mhz, name, khz / 1000.0)
    }?.joinToString("\n"))
    Reading(R.string.sl_gpu, renderer)
    Reading(R.string.sl_android, stringResource(R.string.sl_android_value, Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
    Reading(R.string.sl_patch, Build.VERSION.SECURITY_PATCH)
    Reading(R.string.sl_build, "${Build.ID} · ${Build.DISPLAY}")
    Reading(R.string.sl_kernel, System.getProperty("os.version"))
    Reading(R.string.sl_resolution, stringResource(R.string.sl_resolution_value, display.mode.physicalWidth, display.mode.physicalHeight))
    Reading(R.string.sl_density, stringResource(R.string.sl_dpi, LocalContext.current.resources.displayMetrics.densityDpi))
    Reading(R.string.sl_refresh, stringResource(R.string.sl_hz, display.refreshRate.toDouble()))
    Reading(R.string.sl_supported_refresh, display.supportedModes.map { it.refreshRate }.distinct().sorted().map {
        stringResource(R.string.sl_hz, it.toDouble())
    }.joinToString(" / "))
    Reading(R.string.sl_uptime, uptime(SystemClock.elapsedRealtime()))
    Section(R.string.sl_sensors)
    if (sensorList.isEmpty()) Text(stringResource(R.string.sl_no_sensors))
    sensorList.forEach { Text(it.name) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton({ expanded = !expanded }) { Text(stringResource(R.string.sl_features)) }
    if (expanded) features.forEach { Text(it) }
}

@Composable
private fun uptime(millis: Long): String {
    val minutes = millis / 60_000
    return stringResource(R.string.sl_uptime_value, minutes / 1440, minutes / 60 % 24, minutes % 60)
}

@Composable
private fun Monitor(readings: AndroidMeasurements) {
    val owner = LocalLifecycleOwner.current
    var sample by remember { mutableStateOf<MonitorSample?>(null) }
    var prior by remember { mutableStateOf<MonitorSample?>(null) }
    LaunchedEffect(readings, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            sample = null
            prior = null
            while (true) {
                val next = withContext(Dispatchers.IO) { readings.monitor() }
                prior = sample
                sample = next
                delay(2000)
            }
        }
    }
    val current = sample
    if (current == null) {
        Text(stringResource(R.string.sl_reading))
        return
    }
    CapacityReading(R.string.sl_ram, current.ram)
    current.storage.forEach { (index, capacity) ->
        CapacityReading(if (index == 0) R.string.sl_storage else R.string.sl_extra_storage, capacity, index)
    }
    Reading(R.string.sl_uptime, uptime(current.uptime))
    Section(R.string.sl_battery)
    val b = current.battery
    Reading(R.string.sl_charge, b.percent?.let { stringResource(R.string.sl_percent, it) })
    Reading(R.string.sl_charge_state, stringResource(when (current.batteryStatus) {
        BatteryManager.BATTERY_STATUS_CHARGING -> R.string.sl_charging
        BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.sl_discharging
        BatteryManager.BATTERY_STATUS_FULL -> R.string.sl_full
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.sl_not_charging
        else -> R.string.sl_unavailable
    }))
    Reading(R.string.sl_power_connected, yesNo(current.plugged))
    Reading(R.string.sl_temperature, b.temperatureC?.let { stringResource(R.string.sl_celsius, it) })
    Reading(R.string.sl_voltage, b.volts?.let { stringResource(R.string.sl_volts, it) })
    Reading(R.string.sl_current, b.milliamps?.let { stringResource(R.string.sl_ma, it) })
    Reading(R.string.sl_power, b.chargingWatts?.let { stringResource(R.string.sl_watts, it) })
    Reading(R.string.sl_thermal, current.thermal?.let {
        val labels = listOf(R.string.sl_thermal_none, R.string.sl_thermal_light, R.string.sl_thermal_moderate,
            R.string.sl_thermal_severe, R.string.sl_thermal_critical, R.string.sl_thermal_emergency, R.string.sl_thermal_shutdown)
        labels.getOrNull(it)?.let { label -> stringResource(label) }
    })
    val last = prior
    Reading(R.string.sl_download_rate, last?.let { bytesPerSecond(rate(it.rx, current.rx, current.elapsed - it.elapsed)) })
    Reading(R.string.sl_upload_rate, last?.let { bytesPerSecond(rate(it.tx, current.tx, current.elapsed - it.elapsed)) })
}

@Composable
private fun CapacityReading(label: Int, capacity: Capacity, index: Int = 0) {
    val context = LocalContext.current
    val used = usedBytes(capacity.total, capacity.available)
    val title = if (index == 0) stringResource(label) else stringResource(label, index)
    Text(title, style = MaterialTheme.typography.titleMedium)
    if (used == null) {
        Text(stringResource(R.string.sl_unavailable))
    } else {
        Text(stringResource(R.string.sl_capacity, Formatter.formatFileSize(context, used),
            Formatter.formatFileSize(context, capacity.available), Formatter.formatFileSize(context, capacity.total)))
        LinearProgressIndicator(progress = { used.toFloat() / capacity.total }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun bytesPerSecond(bytes: Double?): String? =
    bytes?.let { stringResource(R.string.sl_per_second, Formatter.formatFileSize(LocalContext.current, it.toLong())) }

@Composable
private fun yesNo(value: Boolean?): String? =
    value?.let { stringResource(if (it) R.string.sl_yes else R.string.sl_no) }

@Composable
private fun Network(readings: AndroidMeasurements) {
    val owner = LocalLifecycleOwner.current
    var network by remember { mutableStateOf<NetworkReading?>(null) }
    var counters by remember { mutableStateOf<Triple<Long, Long, Long>?>(null) }
    var previous by remember { mutableStateOf<Triple<Long, Long, Long>?>(null) }
    LaunchedEffect(readings, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            counters = null
            previous = null
            while (true) {
                network = withContext(Dispatchers.IO) { readings.network() }
                previous = counters
                counters = Triple(android.net.TrafficStats.getTotalRxBytes(),
                    android.net.TrafficStats.getTotalTxBytes(), SystemClock.elapsedRealtime())
                delay(3000)
            }
        }
    }
    val transports = network?.transports.orEmpty().map {
        stringResource(when (it) {
            NetworkCapabilities.TRANSPORT_WIFI -> R.string.sl_wifi
            NetworkCapabilities.TRANSPORT_CELLULAR -> R.string.sl_cellular
            NetworkCapabilities.TRANSPORT_ETHERNET -> R.string.sl_ethernet
            NetworkCapabilities.TRANSPORT_VPN -> R.string.sl_vpn
            else -> R.string.sl_bluetooth
        })
    }
    Reading(R.string.sl_active, transports.joinToString(" / "))
    Reading(R.string.sl_validated, yesNo(network?.validated))
    Reading(R.string.sl_metered, yesNo(network?.metered))
    val context = LocalContext.current
    Reading(R.string.sl_rx_total, counters?.first?.takeIf { it >= 0 }?.let { Formatter.formatFileSize(context, it) })
    Reading(R.string.sl_tx_total, counters?.second?.takeIf { it >= 0 }?.let { Formatter.formatFileSize(context, it) })
    val latest = counters
    val before = previous
    Reading(R.string.sl_download_rate, if (latest != null && before != null)
        bytesPerSecond(rate(before.first, latest.first, latest.third - before.third)) else null)
    Reading(R.string.sl_upload_rate, if (latest != null && before != null)
        bytesPerSecond(rate(before.second, latest.second, latest.third - before.third)) else null)
    Diagnostics()
    Subnet()
    Section(R.string.sl_interfaces)
    network?.wifi?.let { wifi ->
        Reading(R.string.sl_wifi_signal, wifi.rssi.takeIf { it in -126..0 }?.let { stringResource(R.string.sl_dbm, it) })
        Reading(R.string.sl_wifi_frequency, wifi.frequency.takeIf { it > 0 }?.let { stringResource(R.string.sl_mhz, it) })
        Reading(R.string.sl_wifi_speed, wifi.linkSpeed.takeIf { it > 0 }?.let { stringResource(R.string.sl_mbps, it) })
    }
    if (network?.wifi == null) Text(stringResource(R.string.sl_wifi_unavailable))
    network?.links.orEmpty().forEach { link ->
        Text(if (link.active) stringResource(R.string.sl_active_link, link.name) else link.name,
            style = MaterialTheme.typography.titleMedium)
        Reading(R.string.sl_addresses, link.addresses.joinToString("\n"))
        Reading(R.string.sl_gateway, link.gateways.joinToString("\n"))
        Reading(R.string.sl_dns_servers, link.dns.joinToString("\n"))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Diagnostics() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val engine = remember(context) { NetworkDiagnostics(context.getSystemService(ConnectivityManager::class.java)) }
    val scope = rememberCoroutineScope()
    var target by rememberSaveable { mutableStateOf("") }
    var port by rememberSaveable { mutableStateOf("443") }
    var count by rememberSaveable { mutableStateOf("3") }
    var timeout by rememberSaveable { mutableStateOf("2") }
    var job by remember { mutableStateOf<Job?>(null) }
    var result by remember { mutableStateOf<Pair<NetworkCheck, CheckResult>?>(null) }
    DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                job?.cancel()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); job?.cancel() }
    }
    fun start(kind: NetworkCheck) {
        if (job != null) return
        val host = target
        result = null
        job = scope.launch {
            try {
                result = kind to engine.run(kind, host, port.toIntOrNull(), count.toIntOrNull(), timeout.toIntOrNull())
            } finally {
                job = null
            }
        }
    }
    Section(R.string.sl_diagnostics)
    OutlinedTextField(target, { target = it.take(253) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(R.string.sl_target)) })
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, Modifier.weight(1f), singleLine = true,
            label = { Text(stringResource(R.string.sl_port)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        OutlinedTextField(count, { count = it.filter(Char::isDigit).take(1) }, Modifier.weight(1f), singleLine = true,
            label = { Text(stringResource(R.string.sl_count)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        OutlinedTextField(timeout, { timeout = it.filter(Char::isDigit).take(1) }, Modifier.weight(1f), singleLine = true,
            label = { Text(stringResource(R.string.sl_timeout)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(NetworkCheck.Dns to R.string.sl_lookup, NetworkCheck.Tcp to R.string.sl_tcp,
            NetworkCheck.Ping to R.string.sl_ping).forEach { (check, label) ->
            OutlinedButton({ start(check) }, enabled = job == null && target.isNotBlank()) { Text(stringResource(label)) }
        }
    }
    if (job != null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton({ job?.cancel() }) { Text(stringResource(android.R.string.cancel)) }
    }
    result?.let { (kind, answer) ->
        val message = when (answer.outcome) {
            CheckOutcome.Invalid -> stringResource(R.string.sl_invalid_target)
            CheckOutcome.NoNetwork -> stringResource(R.string.sl_no_network)
            CheckOutcome.Timeout -> stringResource(R.string.sl_timed_out)
            CheckOutcome.NoAnswer -> stringResource(R.string.sl_no_dns)
            CheckOutcome.Unavailable -> stringResource(if (kind == NetworkCheck.Ping) R.string.sl_icmp_unavailable else R.string.sl_unavailable)
            CheckOutcome.Failed -> stringResource(R.string.sl_check_failed)
            CheckOutcome.Success -> when (kind) {
                NetworkCheck.Dns -> answer.addresses.joinToString("\n")
                NetworkCheck.Tcp -> stringResource(R.string.sl_tcp_result, answer.millis ?: 0L)
                NetworkCheck.Ping -> stringResource(R.string.sl_ping_result, answer.replies ?: 0, answer.count ?: 0) +
                    (answer.rttMillis?.let { " " + stringResource(R.string.sl_ping_rtt, it) } ?: "")
            }
        }
        SelectionContainer { Text(message) }
    }
}

@Composable
private fun Subnet() {
    var cidr by rememberSaveable { mutableStateOf("") }
    Section(R.string.sl_subnet)
    OutlinedTextField(cidr, { cidr = it.take(18) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(R.string.sl_cidr)) }, placeholder = { Text("192.0.2.0/24") })
    if (cidr.isNotBlank()) {
        val subnet = ipv4Subnet(cidr)
        if (subnet == null) Text(stringResource(R.string.sl_bad_cidr))
        else {
            Reading(R.string.sl_network_address, subnet.network)
            Reading(R.string.sl_broadcast, subnet.broadcast)
            Reading(R.string.sl_mask, subnet.mask)
            Reading(R.string.sl_host_count, stringResource(R.string.sl_host_count_value, subnet.usable, subnet.addresses))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Security(readings: AndroidMeasurements) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var include by rememberSaveable { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    val secure = remember(readings) { readings.deviceSecure() }
    Reading(R.string.sl_patch, Build.VERSION.SECURITY_PATCH)
    Reading(R.string.sl_secure_lock, yesNo(secure))
    Section(R.string.sl_report)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(stringResource(R.string.sl_include_addresses), Modifier.weight(1f))
        Switch(include, { include = it; report = null })
    }
    OutlinedButton({
        val requested = include
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) { readings.monitor() }
            val network = if (requested) withContext(Dispatchers.IO) { readings.network() } else null
            val fields = mutableListOf(
                ReportField(context.getString(R.string.sl_model), "${Build.MANUFACTURER} ${Build.MODEL}"),
                ReportField(context.getString(R.string.sl_android), Build.VERSION.RELEASE),
                ReportField(context.getString(R.string.sl_patch), Build.VERSION.SECURITY_PATCH),
                ReportField(context.getString(R.string.sl_uptime), (snapshot.uptime / 1000).toString() + " s"),
                ReportField(context.getString(R.string.sl_ram), Formatter.formatFileSize(context, snapshot.ram.total)),
            )
            network?.links?.forEach { link ->
                fields += ReportField(context.getString(R.string.sl_addresses), link.addresses.joinToString(), true)
                fields += ReportField(context.getString(R.string.sl_gateway), link.gateways.joinToString(), true)
                fields += ReportField(context.getString(R.string.sl_dns_servers), link.dns.joinToString(), true)
            }
            if (requested == include) report = diagnosticReport(fields, requested)
        }
    }) { Text(stringResource(R.string.sl_create_report)) }
    report?.let { content ->
        SelectionContainer { Text(content) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton({
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.sl_report), content))
            }) { Text(stringResource(R.string.sl_copy_report)) }
            TextButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, content)
                try {
                    context.startActivity(Intent.createChooser(send, context.getString(R.string.sl_report)))
                } catch (_: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(context, R.string.sl_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                }
            }) { Text(stringResource(R.string.sl_share_report)) }
        }
    }
    PermissionReview(readings)
    SensorTest(readings)
}

@Composable
private fun PermissionReview(readings: AndroidMeasurements) {
    var search by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val apps by produceState<List<Pair<String, String>>?>(null, readings) {
        value = withContext(Dispatchers.IO) { readings.apps() }
    }
    val permissions by produceState<List<Pair<String, Boolean?>>?>(null, readings, selected) {
        value = null
        value = selected?.let { name -> withContext(Dispatchers.IO) { readings.permissions(name) } }
    }
    Section(R.string.sl_permissions)
    Text(stringResource(R.string.sl_visible_packages))
    OutlinedTextField(search, { search = it.take(100); selected = null }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(R.string.sl_find_apps)) })
    val matches = apps.orEmpty().filter { it.first.contains(search, true) || it.second.contains(search, true) }
    if (apps != null && matches.isEmpty()) Text(stringResource(R.string.sl_no_apps))
    matches.take(6).forEach { (id, label) ->
        TextButton({ selected = id }) { Text("$label · $id") }
    }
    selected?.let { name ->
        Text(name, style = MaterialTheme.typography.titleSmall)
        val rows = permissions
        if (rows.isNullOrEmpty()) Text(stringResource(if (rows == null) R.string.sl_unavailable else R.string.sl_no_permissions))
        rows?.forEach { (permission, granted) ->
            Text(stringResource(R.string.sl_permission_status, permission,
                stringResource(when (granted) {
                    true -> R.string.sl_granted
                    false -> R.string.sl_not_granted
                    null -> R.string.sl_unavailable
                })))
        }
    }
}

@Composable
private fun SensorTest(readings: AndroidMeasurements) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val manager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val loadedSensors by produceState<List<Sensor>?>(null, readings) {
        value = null
        value = withContext(Dispatchers.IO) {
            readings.sensors().filter {
                it.reportingMode == Sensor.REPORTING_MODE_CONTINUOUS || it.reportingMode == Sensor.REPORTING_MODE_ON_CHANGE
            }
        }
    }
    val sensors = loadedSensors.orEmpty()
    var expanded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Sensor?>(null) }
    var values by remember { mutableStateOf<List<Float>?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    LaunchedEffect(selected, owner) {
        values = null
        unavailable = false
        val sensor = selected ?: return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            val listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
                override fun onSensorChanged(event: SensorEvent) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - last >= 250) {
                        values = event.values.take(6)
                        last = now
                    }
                }
            }
            val registered = try {
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            } catch (_: SecurityException) {
                false
            }
            if (!registered) {
                unavailable = true
                return@repeatOnLifecycle
            }
            try { awaitCancellation() } finally { manager.unregisterListener(listener) }
        }
    }
    Section(R.string.sl_sensor_test)
    Box {
        OutlinedButton({ expanded = true }, enabled = sensors.isNotEmpty()) {
            Text(selected?.name ?: stringResource(R.string.sl_choose_sensor))
        }
        DropdownMenu(expanded, { expanded = false }) {
            sensors.forEach { sensor ->
                DropdownMenuItem(text = { Text(sensor.name) }, onClick = { selected = sensor; expanded = false })
            }
        }
    }
    if (sensors.isEmpty()) Text(stringResource(R.string.sl_no_sensors))
    if (selected != null) {
        Reading(R.string.sl_sensor_values,
            if (unavailable) null else values?.joinToString(" / ") { "%.3f".format(it) }
                ?: stringResource(R.string.sl_reading))
        TextButton({ selected = null }) { Text(stringResource(R.string.sl_stop_sensor)) }
    }
}

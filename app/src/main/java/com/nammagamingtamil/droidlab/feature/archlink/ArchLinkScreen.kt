package com.nammagamingtamil.droidlab.feature.archlink

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.text.selection.SelectionContainer
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabCard
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTab
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTabBar
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.onModuleAccent

private enum class ArchTab { Devices, Settings }

private val archTabs = listOf(
    LabModuleTab(ArchTab.Devices, LabIcons.Devices, R.string.al_tab_devices),
    LabModuleTab(ArchTab.Settings, LabIcons.Tune, R.string.al_settings),
)

@Composable
internal fun ArchLinkScreen() {
    val context = LocalContext.current
    val state by ArchLinkService.state.collectAsStateWithLifecycle()
    LaunchedEffect(context) { ArchLinkService.startOnOpen(context) }
    var tab by rememberSaveable { mutableStateOf(ArchTab.Devices) }
    var address by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable(state.displayName) { mutableStateOf(state.displayName) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }
    val holder = rememberSaveableStateHolder()
    val tokens = LabThemeTokens.current
    val colors = MaterialTheme.colorScheme
    BackHandler(tab != ArchTab.Devices) { tab = ArchTab.Devices }
    MaterialTheme(colorScheme = colors.copy(
        primary = moduleAccent(archlink, tokens.isDark),
        onPrimary = onModuleAccent(archlink, tokens.isDark),
    )) {
        Column(Modifier.fillMaxSize()) {
            LabModuleTabBar(
                module = archlink,
                tabs = archTabs,
                selected = tab,
                onSelect = { tab = it },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                holder.SaveableStateProvider(tab.name) {
                    when (tab) {
                        ArchTab.Devices -> {
                            LazyColumn(
                                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                            item {
                                val message = when (state.status) {
                                    ArchStatus.Off -> R.string.al_intro
                                    ArchStatus.Starting -> R.string.al_starting
                                    ArchStatus.Running -> R.string.al_ready
                                    ArchStatus.NoNetwork -> R.string.al_network
                                    ArchStatus.Failed -> R.string.al_failed
                                }
                                Text(stringResource(message), modifier = Modifier.padding(top = 8.dp))
                                state.notice?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.primary) }
                                state.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                                TextButton({
                                    if (ArchLinkService.active == null) ArchLinkService.start(context)
                                    else ArchLinkService.active?.discover(null)
                                }, enabled = state.status != ArchStatus.Starting) {
                                    Text(stringResource(R.string.al_discover))
                                }
                            }
                            item { Text(stringResource(R.string.al_trusted), style = MaterialTheme.typography.titleMedium) }
                            items(state.devices.filter { it.paired }, key = { it.id }) { card ->
                                ArchCard(card, expanded = expandedId == card.id, onOpen = {
                                    expandedId = if (expandedId == card.id) null else card.id
                                }, onUnpair = { removeId = card.id })
                            }
                            item { Text(stringResource(R.string.al_available), style = MaterialTheme.typography.titleMedium) }
                            if (state.devices.none { !it.paired && it.reachable }) {
                                item { Text(stringResource(R.string.al_no_devices)) }
                            }
                            items(state.devices.filter { !it.paired && it.reachable }, key = { it.id }) { card ->
                                ArchCard(card, expanded = false, onOpen = {
                                    ArchLinkService.active?.requestPair(card.id)
                                }, onUnpair = {})
                            }
                        }
                    }
                    ArchTab.Settings -> {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LabCard(Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.al_receive_setting),
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Switch(
                                        checked = state.receiveFiles,
                                        onCheckedChange = { ArchLinkService.active?.allowFileReception(it) },
                                        enabled = ArchLinkService.active != null,
                                    )
                                }
                            }
                            LabCard(Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.al_advanced), style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(
                                    value = address,
                                    onValueChange = { address = it.take(15) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.al_manual)) },
                                    singleLine = true,
                                )
                                Button(
                                    onClick = { ArchLinkService.active?.discover(address.trim()) },
                                    enabled = address.isNotBlank() && state.status == ArchStatus.Running,
                                ) {
                                    Text(stringResource(R.string.al_probe))
                                }
                            }
                            if (ArchLinkService.active != null) {
                                LabCard(Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it.take(64) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text(stringResource(R.string.al_device_name)) },
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { ArchLinkService.active?.rename(name) },
                                            enabled = name.isNotBlank(),
                                        ) {
                                            Text(stringResource(R.string.al_apply_name))
                                        }
                                        TextButton(onClick = { ArchLinkService.stop(context) }) {
                                            Text(stringResource(R.string.al_stop))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
        state.devices.firstOrNull { it.id == removeId }?.let { card ->
            AlertDialog(
                onDismissRequest = { removeId = null },
                text = { Text(stringResource(R.string.al_unpair_confirm, card.name)) },
                confirmButton = {
                    TextButton({ removeId = null; ArchLinkService.active?.unpair(card.id) }) {
                        Text(stringResource(R.string.al_unpair))
                    }
                },
                dismissButton = {
                    TextButton({ removeId = null }) { Text(stringResource(android.R.string.cancel)) }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchCard(card: ArchDeviceCard, expanded: Boolean, onOpen: () -> Unit, onUnpair: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (card.code == null) {
                TextButton(onOpen) { Text(card.name, style = MaterialTheme.typography.titleMedium) }
            } else {
                Text(card.name, style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(when {
                !card.reachable -> R.string.al_offline
                card.paired -> R.string.al_paired
                else -> R.string.al_unpaired
            }))
            if (card.paired && expanded) {
                if (card.reachable) {
                    ArchDesktopVolume(card)
                    ArchFileControls(card)
                    card.battery?.let { battery ->
                        battery.percent?.let {
                            Text(stringResource(if (battery.charging == true) R.string.al_battery_charging
                                else R.string.al_battery_level, it))
                        }
                    }
                    if (card.canPing) TextButton({ ArchLinkService.active?.ping(card.id) }) {
                        Text(stringResource(R.string.al_ping))
                    }
                    if (card.canShareText || card.incomingText != null) ArchShareControls(card)
                    card.players.forEach { player -> MediaPlayerCard(card.id, player) }
                }
                TextButton(onUnpair) { Text(stringResource(R.string.al_unpair)) }
            } else if (card.code != null) {
                var entered by rememberSaveable(card.code) { mutableStateOf("") }
                Text(stringResource(R.string.al_pair_code, card.code))
                Text(stringResource(R.string.al_compare_code))
                if (card.confirmedLocally) Text(stringResource(R.string.al_pair_wait)) else {
                    OutlinedTextField(entered, { entered = it.take(8) }, Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.al_enter_code)) }, singleLine = true)
                    Button({ ArchLinkService.active?.confirm(card.id, entered) }, enabled = entered.length == 8) {
                        Text(stringResource(R.string.al_code_matches))
                    }
                }
                TextButton({ ArchLinkService.active?.cancelPair(card.id) }) {
                    Text(stringResource(R.string.al_reject))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaPlayerCard(id: String, player: ArchMediaPlayer) {
    Text(player.id, style = MaterialTheme.typography.titleSmall)
    player.title?.let { Text(it) }
    player.artist?.let { Text(it) }
    FlowRow {
        for ((available, action, title) in listOf(
            Triple(player.canPrevious, ArchMediaAction.PREVIOUS, R.string.al_previous),
            Triple(player.canPlay && player.playing != true, ArchMediaAction.PLAY, R.string.al_play),
            Triple(player.canPause && player.playing == true, ArchMediaAction.PAUSE, R.string.al_pause),
            Triple(player.canNext, ArchMediaAction.NEXT, R.string.al_next),
        )) {
            if (available) TextButton({ ArchLinkService.active?.media(id, player.id, action) }) {
                Text(stringResource(title))
            }
        }
        if (player.canSeek && player.position != null && player.length != null) {
            TextButton({ ArchLinkService.active?.seek(id, player.id, -10_000) }) {
                Text(stringResource(R.string.al_seek_back))
            }
            TextButton({ ArchLinkService.active?.seek(id, player.id, 10_000) }) {
                Text(stringResource(R.string.al_seek_forward))
            }
        }
        player.volume?.let { level ->
            TextButton({ ArchLinkService.active?.volume(id, player.id, (level - 5).coerceAtLeast(0)) },
                enabled = level > 0) { Text(stringResource(R.string.al_volume_down)) }
            TextButton({ ArchLinkService.active?.volume(id, player.id, (level + 5).coerceAtMost(100)) },
                enabled = level < 100) { Text(stringResource(R.string.al_volume_up)) }
        }
    }
}

@Composable
private fun ArchShareControls(card: ArchDeviceCard) {
    var draft by rememberSaveable(card.id) { mutableStateOf("") }
    var result by rememberSaveable(card.id) { mutableStateOf<Int?>(null) }
    var sending by rememberSaveable(card.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    card.incomingText?.let { shared ->
        Text(stringResource(R.string.al_received_text))
        SelectionContainer { Text(shared) }
    }
    if (card.canShareText) {
        OutlinedTextField(draft, { draft = it.take(ArchShare.MAX_TEXT) }, Modifier.fillMaxWidth(),
            minLines = 1, maxLines = 3, label = { Text(stringResource(R.string.al_share_text_hint)) })
        TextButton({
            sending = true
            scope.launch {
                val sent = ArchLinkService.active?.shareText(card.id, draft) == true
                if (sent) draft = ""
                result = if (sent) R.string.al_share_sent else R.string.al_share_failed
                sending = false
            }
        }, enabled = !sending && draft.isNotBlank()) { Text(stringResource(R.string.al_send_text)) }
        result?.let { Text(stringResource(it)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchDesktopVolume(card: ArchDeviceCard) {
    val sink = card.sinks.singleOrNull { it.default } ?: return
    val actual = ((sink.volume.toLong() * 100 + sink.maximum / 2) / sink.maximum).toInt()
    var requested by rememberSaveable(sink.name, sink.volume) { mutableFloatStateOf(actual.coerceIn(0, 100).toFloat()) }
    Text(stringResource(R.string.al_desktop_volume, sink.description, actual))
    Slider(requested, { requested = it }, valueRange = 0f..100f,
        onValueChangeFinished = { ArchLinkService.active?.systemVolume(card.id, requested.toInt()) })
    FlowRow {
        TextButton({ ArchLinkService.active?.systemVolume(card.id, actual - 5) }) {
            Text(stringResource(R.string.al_system_down))
        }
        TextButton({ ArchLinkService.active?.systemVolume(card.id, actual + 5) }) {
            Text(stringResource(R.string.al_system_up))
        }
        TextButton({ ArchLinkService.active?.muteSystemVolume(card.id) }) {
            Text(stringResource(if (sink.muted) R.string.al_unmute else R.string.al_mute))
        }
    }
}

@Composable
private fun ArchFileControls(card: ArchDeviceCard) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                if (!ArchLinkService.submitPreparedFiles(context, card.id, uris)) {
                    android.widget.Toast.makeText(context, R.string.al_share_failed, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    if (card.canShareText) TextButton({ picker.launch(arrayOf("*/*")) }, enabled = card.transfer?.running != true) {
        Text(stringResource(R.string.al_send_files))
    }
    card.transfer?.let { transfer ->
        Text(stringResource(when {
            transfer.failed -> R.string.al_transfer_failed
            transfer.running -> R.string.al_transfer_progress
            else -> R.string.al_transfer_done
        }, transfer.name, transfer.copied, transfer.size))
        if (transfer.running) TextButton({ ArchLinkService.active?.cancelFiles(card.id) }) {
            Text(stringResource(android.R.string.cancel))
        }
        transfer.received?.let { uri ->
            TextButton({
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                try {
                    context.startActivity(intent)
                } catch (_: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(context, R.string.al_no_opener, android.widget.Toast.LENGTH_SHORT).show()
                }
            }) { Text(stringResource(R.string.al_open_file)) }
        }
    }
}

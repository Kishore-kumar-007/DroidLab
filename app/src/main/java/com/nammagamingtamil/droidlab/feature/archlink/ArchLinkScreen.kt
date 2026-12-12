package com.nammagamingtamil.droidlab.feature.archlink

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArchLinkScreen() {
    val context = LocalContext.current
    val state by ArchLinkService.state.collectAsStateWithLifecycle()
    var address by rememberSaveable { mutableStateOf("") }
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.4f
    MaterialTheme(colorScheme = colors.copy(
        primary = if (dark) Color(archlink.accent) else Color(0xFF14634B),
        onPrimary = if (dark) Color(0xFF022A1C) else Color.White,
    )) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(stringResource(R.string.archlink), style = MaterialTheme.typography.headlineMedium)
                val message = when (state.status) {
                    ArchStatus.Off -> R.string.al_intro
                    ArchStatus.Starting -> R.string.al_starting
                    ArchStatus.Running -> R.string.al_ready
                    ArchStatus.NoNetwork -> R.string.al_network
                    ArchStatus.Failed -> R.string.al_failed
                }
                Text(stringResource(message))
                state.error?.let { Text(stringResource(it)) }
                FlowRow {
                    if (state.status == ArchStatus.Off ||
                        (state.status == ArchStatus.Failed && ArchLinkService.active == null)) {
                        Button({ ArchLinkService.start(context) }) { Text(stringResource(R.string.al_start)) }
                    } else {
                        TextButton({ ArchLinkService.stop(context) }) { Text(stringResource(R.string.al_stop)) }
                        TextButton({ ArchLinkService.active?.discover(null) }, enabled = state.status != ArchStatus.Starting) {
                            Text(stringResource(R.string.al_discover))
                        }
                    }
                }
                if (state.status == ArchStatus.Running) {
                    OutlinedTextField(address, { address = it.take(15) }, Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.al_manual)) }, singleLine = true)
                    TextButton({ ArchLinkService.active?.discover(address.trim()) }, enabled = address.isNotBlank()) {
                        Text(stringResource(R.string.al_probe))
                    }
                    if (state.devices.none { it.reachable }) Text(stringResource(R.string.al_no_devices))
                }
            }
            items(state.devices, key = { it.id }) { card ->
                ArchCard(card, onUnpair = { removeId = card.id })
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
private fun ArchCard(card: ArchDeviceCard, onUnpair: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(card.name, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(when {
                !card.reachable -> R.string.al_offline
                card.paired -> R.string.al_paired
                else -> R.string.al_unpaired
            }))
            if (card.paired) {
                if (card.reachable) {
                    Text(stringResource(R.string.al_capabilities, card.capabilities))
                    card.battery?.let { battery ->
                        battery.percent?.let {
                            Text(stringResource(if (battery.charging == true) R.string.al_battery_charging
                                else R.string.al_battery_level, it))
                        }
                    }
                    if (card.canPing) TextButton({ ArchLinkService.active?.ping(card.id) }) {
                        Text(stringResource(R.string.al_ping))
                    }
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
            } else if (card.reachable) {
                Button({ ArchLinkService.active?.requestPair(card.id) }) { Text(stringResource(R.string.al_pair)) }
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
        player.volume?.let { level ->
            TextButton({ ArchLinkService.active?.volume(id, player.id, (level - 5).coerceAtLeast(0)) },
                enabled = level > 0) { Text(stringResource(R.string.al_volume_down)) }
            TextButton({ ArchLinkService.active?.volume(id, player.id, (level + 5).coerceAtMost(100)) },
                enabled = level < 100) { Text(stringResource(R.string.al_volume_up)) }
        }
    }
}

package com.nammagamingtamil.droidlab.feature.archlink

import android.content.Intent
import android.os.Bundle
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.BuildConfig
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabTheme
import com.nammagamingtamil.droidlab.core.designsystem.useDarkTheme
import com.nammagamingtamil.droidlab.core.model.ThemeMode
import kotlinx.coroutines.launch

class ArchShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val streams = try {
            when (intent.action) {
                Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
                Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                else -> emptyList()
            }.distinct().also { uris ->
                if (uris.size > 32 ||
                    (uris.isNotEmpty() && !hasStreamReadGrant(intent.flags, callingPackage == packageName)) ||
                    uris.any { !validShareStream(it.scheme, it.authority) }
                ) {
                    finish()
                    return
                }
            }
        } catch (_: RuntimeException) {
            // The exported share target can receive malformed Parcelable data from another app.
            finish()
            return
        }
        val shared = if (intent.action == Intent.ACTION_SEND && isPlainTextMime(intent.type)) {
            runCatching { intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() }.getOrNull()
        } else null
        if (streams.isEmpty() && (shared == null || ArchShare.packet(shared) == null)) {
            finish()
            return
        }
        setContent {
            val state by ArchLinkService.state.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            var sending by remember { mutableStateOf(false) }
            var failed by remember { mutableStateOf(false) }
            var transferPeer by remember { mutableStateOf<String?>(null) }
            LabTheme(useDarkTheme(ThemeMode.System)) {
                Surface {
                    Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.al_send_text))
                        if (streams.isEmpty()) Text(shared.orEmpty().take(240))
                        else Text(stringResource(R.string.al_selected_files, streams.size))
                        state.devices.firstOrNull { it.id == transferPeer }?.transfer?.let { transfer ->
                            Text(stringResource(
                                if (transfer.failed) R.string.al_transfer_failed
                                else if (transfer.running) R.string.al_transfer_progress else R.string.al_transfer_done,
                                transfer.name, transfer.copied, transfer.size))
                            if (transfer.running) Button({ transferPeer?.let { ArchLinkService.active?.cancelFiles(it) } }) {
                                Text(stringResource(android.R.string.cancel))
                            }
                        }
                        val peers = state.devices.filter { it.paired && it.reachable && it.canShareText }
                        if (peers.isEmpty()) {
                            Text(stringResource(R.string.al_no_share_peers))
                            if (ArchLinkService.active == null) Button({ ArchLinkService.start(this@ArchShareActivity) }) {
                                Text(stringResource(R.string.al_start))
                            }
                        }
                        peers.forEach { peer ->
                            Button({
                                sending = true
                                scope.launch {
                                    if (streams.isNotEmpty()) {
                                        if (ArchLinkService.submitPreparedFiles(this@ArchShareActivity, peer.id, streams)) transferPeer = peer.id
                                        else failed = true
                                    } else if (ArchLinkService.active?.shareText(peer.id, shared.orEmpty()) == true) finish()
                                    else failed = true
                                    sending = false
                                }
                            }, enabled = !sending && transferPeer == null) { Text(peer.name) }
                        }
                        if (failed) Text(stringResource(R.string.al_share_failed))
                        Button({
                            val activeTransfer = state.devices.firstOrNull { it.id == transferPeer }?.transfer?.running == true
                            if (activeTransfer) transferPeer?.let { ArchLinkService.active?.cancelFiles(it) }
                            finish()
                        }) { Text(stringResource(android.R.string.cancel)) }
                    }
                }
            }
        }
    }
}

internal fun isPlainTextMime(mimeType: String?): Boolean =
    mimeType?.substringBefore(';')?.trim()?.equals("text/plain", ignoreCase = true) == true

internal fun hasStreamReadGrant(flags: Int, samePackageCaller: Boolean): Boolean =
    samePackageCaller || (flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0

internal fun validShareStream(
    scheme: String?,
    authority: String?,
    ownAppId: String = BuildConfig.APPLICATION_ID,
): Boolean {
    if (scheme != "content" || authority.isNullOrBlank()) return false
    val normalized = authority.lowercase(java.util.Locale.ROOT)
    val own = ownAppId.lowercase(java.util.Locale.ROOT)
    return normalized != own && !normalized.startsWith("$own.")
}

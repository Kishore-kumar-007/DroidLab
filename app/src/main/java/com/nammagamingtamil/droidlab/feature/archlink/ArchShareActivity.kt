package com.nammagamingtamil.droidlab.feature.archlink

import android.content.Intent
import android.os.Bundle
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
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabTheme
import com.nammagamingtamil.droidlab.core.designsystem.useDarkTheme
import com.nammagamingtamil.droidlab.core.model.ThemeMode
import kotlinx.coroutines.launch

class ArchShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            runCatching { intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() }.getOrNull()
        } else null
        if (shared == null || ArchShare.packet(shared) == null) {
            finish()
            return
        }
        setContent {
            val state by ArchLinkService.state.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            var sending by remember { mutableStateOf(false) }
            var failed by remember { mutableStateOf(false) }
            LabTheme(useDarkTheme(ThemeMode.System)) {
                Surface {
                    Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.al_send_text))
                        Text(shared.take(240))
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
                                    if (ArchLinkService.active?.shareText(peer.id, shared) == true) finish()
                                    else failed = true
                                    sending = false
                                }
                            }, enabled = !sending) { Text(peer.name) }
                        }
                        if (failed) Text(stringResource(R.string.al_share_failed))
                        Button({ finish() }) { Text(stringResource(android.R.string.cancel)) }
                    }
                }
            }
        }
    }
}

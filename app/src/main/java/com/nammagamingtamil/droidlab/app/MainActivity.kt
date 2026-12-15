package com.nammagamingtamil.droidlab.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.core.model.*
import com.nammagamingtamil.droidlab.core.navigation.LabShell
import com.nammagamingtamil.droidlab.feature.filelab.FileLabModel
import com.nammagamingtamil.droidlab.feature.audioscope.AudioScopeModel

class MainActivity : ComponentActivity() {
    private val model by viewModels<LabViewModel>()
    private val files by viewModels<FileLabModel>()
    private val audio by viewModels<AudioScopeModel>()

    override fun onResume() {
        super.onResume()
        val noti = (application as LabApplication).noti
        noti.refresh()
        lifecycleScope.launch { runCatching { (application as LabApplication).focus.reconcile() } }
        lifecycleScope.launch {
            try {
                noti.repository.clean(noti.preferences.settings.first().days)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                noti.captureError.value = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val ready = state as? ScreenState.Ready
            val dark = useDarkTheme(ready?.choices?.theme ?: ThemeMode.Dark)
            val style = ready?.choices?.style ?: ThemeStyle.MaterialExpressive
            val effects = ready?.choices?.effects ?: VisualEffects.Standard
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                enableEdgeToEdge(bars, bars)
                onDispose { }
            }
            val messages = remember { SnackbarHostState() }
            val saveError = stringResource(R.string.save_error)
            LaunchedEffect(saveError) {
                model.writeFailures.collect { messages.showSnackbar(saveError) }
            }
            LabTheme(isDark = dark, style = style, effects = effects) {
                if (ready != null) {
                    CompositionLocalProvider(
                        LocalLabThemeActions provides LabThemeActions(
                            onMode = model::theme,
                            onStyle = model::style,
                            onEffects = model::effects,
                        )
                    ) {
                        LabShell(ready.choices, model::profile, model::theme, model::visibility, messages, (application as LabApplication).noti, (application as LabApplication).focus, files, audio)
                    }
                } else {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.safeDrawingPadding(), verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            if (state == ScreenState.ReadError) {
                                Text(stringResource(R.string.read_error))
                                Button(model::load) { Text(stringResource(R.string.retry)) }
                            } else Text(stringResource(R.string.loading))
                        }
                    }
                }
            }
        }
    }
}

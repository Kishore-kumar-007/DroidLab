package com.nammagamingtamil.droidlab.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.feature.archlink.ArchLinkScreen
import com.nammagamingtamil.droidlab.feature.archlink.archlink
import com.nammagamingtamil.droidlab.feature.systemlab.SystemLabScreen
import com.nammagamingtamil.droidlab.feature.systemlab.systemlab
import com.nammagamingtamil.droidlab.feature.audioscope.AudioScopeModel
import com.nammagamingtamil.droidlab.feature.audioscope.AudioScopeScreen
import com.nammagamingtamil.droidlab.feature.audioscope.audioscope
import com.nammagamingtamil.droidlab.feature.focusos.*
import com.nammagamingtamil.droidlab.feature.filelab.FileLabModel
import com.nammagamingtamil.droidlab.feature.filelab.FileLabScreen
import com.nammagamingtamil.droidlab.feature.filelab.filelab
import com.nammagamingtamil.droidlab.feature.notiflow.notiflow
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.ui.NotiScreen
import com.nammagamingtamil.droidlab.core.model.*
import com.nammagamingtamil.droidlab.feature.home.Dashboard
import com.nammagamingtamil.droidlab.feature.settings.Settings
import com.nammagamingtamil.droidlab.feature.automation.Automation
import com.nammagamingtamil.droidlab.feature.modules.ModuleDetails

private enum class Tab(val title: Int, val icon: ImageVector) {
    Home(R.string.home, Icons.Default.Home),
    Automation(R.string.automation, Icons.Default.PlayArrow),
    Settings(R.string.settings, Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LabShell(
    choices: Choices, profile: (Profile) -> Unit, theme: (ThemeMode) -> Unit,
    visibility: (String, Boolean) -> Unit, messages: SnackbarHostState, noti: NotiAccess, focus: FocusStore, files: FileLabModel,
    audio: AudioScopeModel,
) {
    var route by rememberSaveable { mutableStateOf(Tab.Home.name) }
    val module = modules.find { it.route == route }
    val holder = rememberSaveableStateHolder()
    BackHandler(route != Tab.Home.name) { route = Tab.Home.name }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                navigationIcon = {
                    if (module != null) IconButton(onClick = { route = Tab.Home.name }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
        bottomBar = {
            if (module == null) NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(route == tab.name, { route = tab.name },
                        icon = { Icon(tab.icon, null) }, label = { Text(stringResource(tab.title)) })
                }
            }
        },
        snackbarHost = { SnackbarHost(messages) },
    ) { insets ->
        Box(Modifier.padding(insets).consumeWindowInsets(insets)) {
            holder.SaveableStateProvider(route) {
                when {
                    module == notiflow -> NotiScreen(noti) { route = Tab.Home.name }
                    module == focusos -> FocusScreen(focus, choices.profile)
                    module == filelab -> FileLabScreen(files)
                    module == audioscope -> AudioScopeScreen(audio)
                    module == archlink -> ArchLinkScreen()
                    module == systemlab -> SystemLabScreen()
                    module != null -> ModuleDetails(module)
                    route == Tab.Settings.name -> Settings(choices, theme, visibility)
                    route == Tab.Automation.name -> Automation(choices.profile, profile)
                    else -> Dashboard(choices, profile, noti, focus) { route = it }
                }
            }
        }
    }
}

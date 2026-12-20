package com.nammagamingtamil.droidlab.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.ComponentPolicy
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.core.designsystem.LabBrandMark
import com.nammagamingtamil.droidlab.core.designsystem.LabIconBox
import com.nammagamingtamil.droidlab.core.designsystem.LabIconButton
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabStatusBadge
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.moduleBadgeContainer
import com.nammagamingtamil.droidlab.core.model.Choices
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.core.model.ThemeMode
import com.nammagamingtamil.droidlab.core.model.modules
import com.nammagamingtamil.droidlab.feature.archlink.ArchLinkScreen
import com.nammagamingtamil.droidlab.feature.archlink.archlink
import com.nammagamingtamil.droidlab.feature.audioscope.AudioScopeModel
import com.nammagamingtamil.droidlab.feature.audioscope.AudioScopeScreen
import com.nammagamingtamil.droidlab.feature.audioscope.audioscope
import com.nammagamingtamil.droidlab.feature.automation.Automation
import com.nammagamingtamil.droidlab.feature.filelab.FileLabModel
import com.nammagamingtamil.droidlab.feature.filelab.FileLabScreen
import com.nammagamingtamil.droidlab.feature.filelab.filelab
import com.nammagamingtamil.droidlab.feature.focusos.FocusScreen
import com.nammagamingtamil.droidlab.feature.focusos.FocusStore
import com.nammagamingtamil.droidlab.feature.focusos.focusos
import com.nammagamingtamil.droidlab.feature.home.Dashboard
import com.nammagamingtamil.droidlab.feature.modules.ModuleDetails
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.notiflow
import com.nammagamingtamil.droidlab.feature.notiflow.ui.NotiScreen
import com.nammagamingtamil.droidlab.feature.settings.Settings
import com.nammagamingtamil.droidlab.feature.systemlab.SystemLabScreen
import com.nammagamingtamil.droidlab.feature.systemlab.systemlab

private enum class Tab(val title: Int, val icon: ImageVector) {
    Home(R.string.home, Icons.Default.Home),
    Automation(R.string.automation, Icons.Default.PlayArrow),
    Settings(R.string.settings, Icons.Default.Settings),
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
    val activeTab = Tab.entries.find { it.name == route } ?: Tab.Home
    val holder = rememberSaveableStateHolder()
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    BackHandler(route != Tab.Home.name) { route = Tab.Home.name }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = ComponentPolicy.useNavigationRail(maxWidth.value)
        Scaffold(
            containerColor = scheme.background,
            topBar = {
                if (module != filelab) TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = scheme.background,
                        titleContentColor = scheme.onBackground,
                    ),
                    navigationIcon = {
                        if (module != null) {
                            LabIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                onClick = { route = Tab.Home.name },
                                tint = scheme.onBackground,
                            )
                        }
                    },
                    title = {
                        if (module == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
                            ) {
                                LabBrandMark(size = 24.dp)
                                Text(
                                    text = stringResource(activeTab.title),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(module.name),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        if (module == null) {
                            LabStatusBadge(
                                text = stringResource(choices.profile.label),
                                tone = LabBadgeTone.Accent,
                                icon = LabIcons.QuickAction,
                                modifier = Modifier.padding(end = tokens.spacingSm),
                            )
                        } else {
                            LabIconBox(
                                icon = LabIcons.moduleIcon(module.id),
                                tint = moduleAccent(module, tokens.isDark),
                                containerColor = moduleBadgeContainer(module, tokens.isDark),
                                size = 34.dp,
                                modifier = Modifier.padding(end = tokens.spacingMd),
                            )
                        }
                    },
                )
            },
            bottomBar = {
                if (module == null && !useRail) {
                    NavigationBar(
                        containerColor = tokens.surfaceCard,
                        contentColor = scheme.onSurface,
                    ) {
                        val navColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = scheme.onPrimaryContainer,
                            selectedTextColor = scheme.primary,
                            indicatorColor = scheme.primaryContainer,
                            unselectedIconColor = scheme.onSurfaceVariant,
                            unselectedTextColor = scheme.onSurfaceVariant,
                        )
                        Tab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = route == tab.name,
                                onClick = { route = tab.name },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        text = stringResource(tab.title),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = navColors,
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(messages) },
        ) { insets ->
            Row(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
                if (module == null && useRail) {
                    NavigationRail(
                        containerColor = tokens.surfaceCard,
                        contentColor = scheme.onSurface,
                    ) {
                        val railColors = NavigationRailItemDefaults.colors(
                            selectedIconColor = scheme.onPrimaryContainer,
                            selectedTextColor = scheme.primary,
                            indicatorColor = scheme.primaryContainer,
                            unselectedIconColor = scheme.onSurfaceVariant,
                            unselectedTextColor = scheme.onSurfaceVariant,
                        )
                        Tab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = route == tab.name,
                                onClick = { route = tab.name },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        text = stringResource(tab.title),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = railColors,
                            )
                        }
                    }
                    VerticalDivider(color = tokens.cardBorder)
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    holder.SaveableStateProvider(route) {
                        when {
                            module == notiflow -> NotiScreen(noti) { route = Tab.Home.name }
                            module == focusos -> FocusScreen(focus, choices.profile)
                            module == filelab -> FileLabScreen(files) { route = Tab.Home.name }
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
    }
}

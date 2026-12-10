package com.nammagamingtamil.droidlab.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.feature.focusos.*
import com.nammagamingtamil.droidlab.feature.notiflow.notiflow
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.ui.DashboardNotiSummary
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.core.model.*

@Composable
fun Dashboard(choices: Choices, select: (Profile) -> Unit, noti: NotiAccess, focus: FocusStore, open: (String) -> Unit) {
    Page(R.string.home) {
        ChoiceMenu(R.string.profile, choices.profile, Profile.entries, Profile::label, select)
        Text(stringResource(R.string.automation_info), style = MaterialTheme.typography.bodyMedium)
        Section(R.string.shortcuts)
        if (choices.visibleModules.isEmpty()) Text(stringResource(R.string.empty))
        BoxWithConstraints {
            val columns = if (maxWidth >= 500.dp) 2 else 1
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.visibleModules.chunked(columns).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        group.forEach { module ->
                            Surface(
                                onClick = { open(module.route) }, modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Box(Modifier.padding(top = 7.dp).size(10.dp).background(Color(module.accent), CircleShape))
                                    Column {
                                        Text(stringResource(module.name), style = MaterialTheme.typography.titleMedium)
                                        if (module == notiflow) DashboardNotiSummary(noti)
                                        else if (module == focusos) FocusSummary(focus)
                                        else Text(stringResource(module.category), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        if (group.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

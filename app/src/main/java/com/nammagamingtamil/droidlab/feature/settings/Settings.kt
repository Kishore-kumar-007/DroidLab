package com.nammagamingtamil.droidlab.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.BuildConfig
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.core.model.*

@Composable
fun Settings(choices: Choices, theme: (ThemeMode) -> Unit, visibility: (String, Boolean) -> Unit) {
    Page(R.string.settings) {
        ChoiceMenu(R.string.theme, choices.theme, ThemeMode.entries, ThemeMode::label, theme)
        Section(R.string.visibility)
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                modules.forEach { module ->
                    val visible = module.id !in choices.hidden
                    Row(Modifier.fillMaxWidth().toggleable(visible, role = Role.Switch) { visibility(module.id, it) }
                        .heightIn(min = 56.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(module.name), Modifier.weight(1f))
                        Switch(visible, onCheckedChange = null)
                    }
                }
            }
        }
        Section(R.string.privacy)
        Text(stringResource(R.string.privacy_info))
        Section(R.string.about)
        Text(stringResource(R.string.version, BuildConfig.VERSION_NAME))
    }
}

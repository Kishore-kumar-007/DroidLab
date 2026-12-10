package com.nammagamingtamil.droidlab.feature.modules

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.core.model.LabModule

@Composable
fun ModuleDetails(module: LabModule) {
    Page(module.name) {
        Text(stringResource(module.availability), color = MaterialTheme.colorScheme.primary)
        Text(stringResource(module.description))
        Section(R.string.planned)
        Surface(shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                module.plannedFeatures.forEach { Text(stringResource(it)) }
            }
        }
    }
}

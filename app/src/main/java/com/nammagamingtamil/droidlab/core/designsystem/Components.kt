package com.nammagamingtamil.droidlab.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun Page(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
            content()
        }
    }
}

@Composable
fun Section(@StringRes title: Int) {
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
fun <T> ChoiceMenu(
    @StringRes title: Int, selected: T, options: List<T>,
    label: (T) -> Int, select: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Section(title)
            Box {
                OutlinedButton(onClick = { expanded = true }) {
                    Text(stringResource(label(selected)))
                    Icon(androidx.compose.material.icons.Icons.Default.ArrowDropDown, null)
                }
                DropdownMenu(expanded, { expanded = false }) {
                    options.forEach { option ->
                        DropdownMenuItem(text = { Text(stringResource(label(option))) }, onClick = {
                            expanded = false
                            select(option)
                        })
                    }
                }
            }
        }
    }
}

package com.nammagamingtamil.droidlab.feature.filelab

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R

internal data class HashedFile(val name: String?, val hash: String)

internal class IntegrityState {
    var first by mutableStateOf<HashedFile?>(null)
    var second by mutableStateOf<HashedFile?>(null)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IntegrityScreen(model: FileLabModel, busy: Boolean, back: (() -> Unit)?) {
    val state = model.integrity
    var expected by rememberSaveable { mutableStateOf("") }
    val reference = expected.trim()
    val valid = reference.matches(Regex("[0-9a-fA-F]{64}"))
    val first = documentPicker(model, arrayOf("*/*")) { uri ->
        model.run({ p -> HashedFile(model.documents.displayName(uri), hash(model.documents.input(uri), p)) },
            result = { state.first = it })
    }
    val second = documentPicker(model, arrayOf("*/*")) { uri ->
        model.run({ p -> HashedFile(model.documents.displayName(uri), hash(model.documents.input(uri), p)) },
            result = { state.second = it })
    }

    FilePage(R.string.fl_integrity, back?.let { { model.clearMessage(); it() } }, busy) {
        item {
            Text(stringResource(R.string.fl_hash_context))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FileAction(R.string.fl_choose_first, !busy, first)
                FileAction(R.string.fl_choose_second, !busy && state.first != null, second)
            }
            state.first?.let {
                Text(it.name ?: stringResource(R.string.fl_first_file), style = MaterialTheme.typography.titleMedium)
                HashValue(it.hash)
            }
        }
        item {
            OutlinedTextField(expected, { expected = it }, Modifier.fillMaxWidth(), enabled = !busy,
                label = { Text(stringResource(R.string.fl_expected)) }, isError = reference.isNotEmpty() && !valid,
                supportingText = { if (reference.isNotEmpty() && !valid) Text(stringResource(R.string.fl_hash_invalid)) })
            if (valid) state.first?.let {
                Text(stringResource(if (reference.equals(it.hash, true)) R.string.fl_hash_match else R.string.fl_hash_mismatch))
            }
        }
        state.second?.let { file ->
            item {
                Text(file.name ?: stringResource(R.string.fl_second_file), style = MaterialTheme.typography.titleMedium)
                HashValue(file.hash)
                state.first?.let {
                    Text(stringResource(if (it.hash == file.hash) R.string.fl_files_match else R.string.fl_files_mismatch))
                }
            }
        }
    }
}

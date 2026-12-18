package com.nammagamingtamil.droidlab.feature.notiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.data.NotiSettings

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotiIntelligenceSection(
    access: NotiAccess,
    settings: NotiSettings,
    run: Run,
    onFeedbackMessage: (String) -> Unit,
) {
    val revision by access.learnedRevision.collectAsStateWithLifecycle()
    val learned = remember(revision) { access.learner.summarizeLearned() }
    var techInput by rememberSaveable { mutableStateOf("") }
    var unwantedInput by rememberSaveable { mutableStateOf("") }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val resetDoneText = stringResource(R.string.nf_intel_reset_done)

    LabSectionHeader(R.string.nf_intel_section)
    LabCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.nf_intel_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (access.learner.hadCorruptBackup) {
            LabInfoBanner(
                text = stringResource(R.string.nf_intel_corrupt_notice),
                icon = LabIcons.Warning,
                tone = LabBadgeTone.Warning,
            )
        }
        Toggle(R.string.nf_intel_enable, settings.intelligenceEnabled) { enabled ->
            run { access.preferences.intelligenceEnabled(enabled) }
        }
        Toggle(R.string.nf_intel_auto_cat, settings.autoCategorizeLearned) { enabled ->
            run { access.preferences.autoCategorizeLearned(enabled) }
        }
    }

    TopicKeywordCard(
        titleRes = R.string.nf_intel_kept_topics,
        topics = settings.techTopics,
        input = techInput,
        onInputChange = { techInput = it.take(40) },
        onAdd = { term ->
            run {
                access.preferences.updateTechTopics(settings.techTopics + term)
                techInput = ""
            }
        },
        onRemove = { term ->
            run { access.preferences.updateTechTopics(settings.techTopics - term) }
        },
    )

    TopicKeywordCard(
        titleRes = R.string.nf_intel_unwanted_topics,
        topics = settings.unwantedTopics,
        input = unwantedInput,
        onInputChange = { unwantedInput = it.take(40) },
        onAdd = { term ->
            run {
                access.preferences.updateUnwantedTopics(settings.unwantedTopics + term)
                unwantedInput = ""
            }
        },
        onRemove = { term ->
            run { access.preferences.updateUnwantedTopics(settings.unwantedTopics - term) }
        },
    )

    LabCompactAction(
        text = stringResource(R.string.nf_intel_reset_topics),
        onClick = { run { access.preferences.resetTopics() } },
        tone = LabBadgeTone.Neutral,
    )

    LabSectionHeader(R.string.nf_intel_learned_list)
    if (learned.isEmpty()) {
        LabCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.nf_intel_none_learned),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        learned.take(25).forEach { entry ->
            LabCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(entry.displayLabel, style = MaterialTheme.typography.titleSmall)
                        val cats = entry.categoryCounts.entries.joinToString(", ") { "${it.key} (${it.value})" }
                        val ints = entry.interestCounts.entries.joinToString(", ") { "${it.key} (${it.value})" }
                        val summaryText = listOfNotNull(
                            cats.takeIf(String::isNotBlank),
                            ints.takeIf(String::isNotBlank),
                        ).joinToString(" · ")
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LabCompactAction(
                        text = stringResource(R.string.nf_intel_remove_pattern),
                        onClick = { run { access.removeLearnedFeature(entry.key) } },
                        tone = LabBadgeTone.Neutral,
                    )
                }
            }
        }
    }

    LabSecondaryButton(
        text = stringResource(R.string.nf_intel_reset_all),
        onClick = { confirmReset = true },
        modifier = Modifier.fillMaxWidth(),
    )

    if (confirmReset) {
        LabDialog(
            onDismissRequest = { confirmReset = false },
            title = stringResource(R.string.nf_intel_reset_all),
            confirmLabel = stringResource(R.string.nf_confirm),
            dismissLabel = stringResource(R.string.nf_cancel),
            onConfirm = {
                confirmReset = false
                run {
                    access.resetLearning()
                    onFeedbackMessage(resetDoneText)
                }
            },
        ) {
            Text(stringResource(R.string.nf_intel_reset_confirm), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicKeywordCard(
    titleRes: Int,
    topics: Set<String>,
    input: String,
    onInputChange: (String) -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val cleanInput = input.trim().lowercase()
    LabCard(modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text(stringResource(R.string.nf_intel_topic_hint)) },
            )
            LabCompactAction(
                text = stringResource(R.string.nf_intel_add),
                onClick = { if (cleanInput.isNotEmpty()) onAdd(cleanInput) },
                enabled = cleanInput.isNotEmpty() && cleanInput !in topics,
                tone = LabBadgeTone.Accent,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            topics.sorted().forEach { term ->
                val removeDesc = stringResource(R.string.nf_intel_chip_remove_cd, term)
                LabCompactAction(
                    text = "$term ×",
                    onClick = { onRemove(term) },
                    modifier = Modifier.semantics { contentDescription = removeDesc },
                    tone = LabBadgeTone.Neutral,
                )
            }
        }
    }
}

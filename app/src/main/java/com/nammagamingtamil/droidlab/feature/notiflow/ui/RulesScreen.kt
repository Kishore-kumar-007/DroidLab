package com.nammagamingtamil.droidlab.feature.notiflow.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.data.*
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*

@Composable
internal fun RulesScreen(access: NotiAccess, run: Run) {
    val repository = access.repository
    val data = observe(repository.rules)
    val metrics = observe(remember(repository) { repository.dao.metrics(0) }).value.orEmpty()
    val apps = observe(remember(repository) { repository.dao.apps() }).value.orEmpty()
    var editing by remember { mutableStateOf<Rule?>(null) }
    var deleting by remember { mutableStateOf<Rule?>(null) }
    val draft = editing
    if (draft != null) {
        BackHandler { editing = null }
        RuleEditor(draft, apps, { editing = it }, { editing = null }, repository, run)
        return
    }
    Body {
        Text(stringResource(R.string.nf_precedence))
        Button(onClick = { editing = Rule() }) { Text(stringResource(R.string.nf_new_rule)) }
        if (data.failed) Text(stringResource(R.string.nf_error))
        else if (data.value == null) CircularProgressIndicator()
        else if (data.value.orEmpty().isEmpty()) Text(stringResource(R.string.nf_no_rules))
        data.value.orEmpty().forEach { rule ->
            key(rule.id) {
                Panel {
                    Text(rule.name, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.nf_rule_for, actionLabel(rule.action), rule.pkg))
                    val matches = metrics.filter { it.ruleId == rule.id }
                    Text(stringResource(R.string.nf_rule_stats, matches.size, summarize(matches).filtered))
                    for (condition in rule.conditions) {
                        Text(stringResource(R.string.nf_condition_summary, fieldLabel(condition.field),
                            operatorLabel(condition.operator), condition.value))
                    }
                    Toggle(R.string.nf_enabled, rule.enabled) { enabled -> run { repository.save(rule.copy(enabled = enabled)) } }
                    Menu(stringResource(R.string.nf_manage_rule),
                        listOf(R.string.nf_edit, R.string.nf_duplicate, R.string.nf_up, R.string.nf_down, R.string.nf_delete_rule),
                        { stringResource(it) }) {
                        when (it) {
                            R.string.nf_edit -> editing = rule
                            R.string.nf_duplicate -> editing = rule.copy(id = 0, enabled = false)
                            R.string.nf_up -> run { repository.move(rule.id, -1) }
                            R.string.nf_down -> run { repository.move(rule.id, 1) }
                            else -> deleting = rule
                        }
                    }
                }
            }
        }
    }
    deleting?.let { rule ->
        Confirm(R.string.nf_delete_rule, R.string.nf_delete_rule_detail, { deleting = null }) {
            deleting = null
            run { repository.dao.deleteRule(rule.id) }
        }
    }
}

@Composable
private fun RuleEditor(rule: Rule, apps: List<AppCount>, change: (Rule) -> Unit, close: () -> Unit,
    repository: NotiRepository, run: Run) {
    var start by rememberSaveable { mutableStateOf(clock(rule.start)) }
    var end by rememberSaveable { mutableStateOf(clock(rule.end)) }
    var minutes by rememberSaveable { mutableStateOf(rule.minutes.toString()) }
    var simulation by remember { mutableStateOf<Pair<Int, List<Entry>>?>(null) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val from = parseClock(start)
    val to = parseClock(end)
    val duration = minutes.toIntOrNull()?.takeIf { it in 1..1440 }
    val valid = rule.name.isNotBlank() && rule.pkg.isNotBlank() &&
        (rule.conditions.all { it.value.isNotBlank() }) &&
        (start.isBlank() && end.isBlank() || from != null && to != null && from != to) &&
        (rule.action != Action.Snooze || duration != null)
    val saved = rule.copy(name = rule.name.trim(), pkg = rule.pkg.trim(), start = from, end = to, minutes = duration ?: 30)
    Body {
        Heading(R.string.nf_edit)
        TextButton(onClick = close) { Text(stringResource(R.string.nf_cancel)) }
        FieldText(rule.name, { change(rule.copy(name = it.take(100))) }, R.string.nf_rule_name)
        FieldText(rule.pkg, { change(rule.copy(pkg = it.take(256))) }, R.string.nf_package)
        Menu(stringResource(R.string.nf_pick_app), listOf("*") + apps.map { it.pkg },
            { pkg -> apps.find { it.pkg == pkg }?.label ?: stringResource(R.string.nf_all_apps) }) { change(rule.copy(pkg = it)) }
        Toggle(R.string.nf_enabled, rule.enabled) { change(rule.copy(enabled = it)) }
        Menu(stringResource(if (rule.any) R.string.nf_any else R.string.nf_every), listOf(false, true),
            { stringResource(if (it) R.string.nf_any else R.string.nf_every) }) { change(rule.copy(any = it)) }
        rule.conditions.forEachIndexed { index, condition ->
            Panel {
                val update: (Condition) -> Unit = { updated ->
                    change(rule.copy(conditions = rule.conditions.mapIndexed { i, item -> if (i == index) updated else item }))
                }
                Menu(fieldLabel(condition.field), Field.entries, { fieldLabel(it) }) { update(condition.copy(field = it)) }
                Menu(operatorLabel(condition.operator), Operator.entries, { operatorLabel(it) }) { update(condition.copy(operator = it)) }
                FieldText(condition.value, { update(condition.copy(value = it.take(160))) }, R.string.nf_keyword)
                TextButton(onClick = { change(rule.copy(conditions = rule.conditions.filterIndexed { i, _ -> i != index })) }) {
                    Text(stringResource(R.string.nf_remove_condition))
                }
            }
        }
        if (rule.conditions.isEmpty()) Text(stringResource(R.string.nf_no_conditions))
        OutlinedButton(enabled = rule.conditions.size < 12, onClick = { change(rule.copy(conditions = rule.conditions + Condition())) }) {
            Text(stringResource(R.string.nf_add_condition))
        }
        Heading(R.string.fo_rule_profiles)
        Text(stringResource(R.string.fo_rule_scope))
        Profile.entries.forEach { profile ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(profile in rule.profiles, { included ->
                    change(rule.copy(profiles = if (included) rule.profiles + profile else rule.profiles - profile))
                })
                Text(stringResource(profile.label))
            }
        }
        Heading(R.string.nf_time_range)
        FieldText(start, { start = it.take(5) }, R.string.nf_start)
        FieldText(end, { end = it.take(5) }, R.string.nf_end)
        Menu(actionLabel(rule.action), Action.entries, { actionLabel(it) }) { change(rule.copy(action = it)) }
        if (rule.action == Action.Categorize) {
            Menu(categoryLabel(rule.category), Category.entries, { categoryLabel(it) }) { change(rule.copy(category = it)) }
        }
        if (rule.action == Action.Snooze) FieldText(minutes, { minutes = it.take(4) }, R.string.nf_duration)
        if (!valid) Text(stringResource(R.string.nf_rule_validation))
        OutlinedButton(enabled = valid, onClick = { run { simulation = repository.simulate(saved.copy(enabled = true)) } }) {
            Text(stringResource(R.string.nf_simulate))
        }
        simulation?.let { (size, matched) ->
            Text(stringResource(R.string.nf_preview_result, matched.size, size))
            matched.take(10).forEach { entry ->
                Text(stringResource(R.string.nf_simulated_entry, entry.label, entry.title.ifBlank { entry.pkg }))
            }
        }
        Button(enabled = valid, onClick = {
            if (saved.enabled && saved.destructive) confirm = true
            else run { repository.save(saved); close() }
        }) { Text(stringResource(R.string.nf_save_rule)) }
    }
    if (confirm) Confirm(R.string.nf_save_rule, R.string.nf_destructive_rule, { confirm = false }) {
        confirm = false
        run { repository.save(saved); close() }
    }
}

@Composable
internal fun FieldText(value: String, update: (String) -> Unit, label: Int) {
    OutlinedTextField(value, update, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(label)) })
}

@Composable
private fun fieldLabel(field: Field) = stringResource(when (field) {
    Field.Title -> R.string.nf_title
    Field.Body -> R.string.nf_body
    Field.Package -> R.string.nf_package_field
    Field.Channel -> R.string.nf_channel
})

@Composable
private fun operatorLabel(operator: Operator) = stringResource(when (operator) {
    Operator.Contains -> R.string.nf_contains
    Operator.Equals -> R.string.nf_equals
    Operator.StartsWith -> R.string.nf_starts
    Operator.EndsWith -> R.string.nf_ends
})

private fun clock(minute: Int?) = minute?.let { "%02d:%02d".format(java.util.Locale.ROOT, it / 60, it % 60) }.orEmpty()
private fun parseClock(value: String): Int? = runCatching {
    java.time.LocalTime.parse(value.trim()).let { it.hour * 60 + it.minute }
}.getOrNull()

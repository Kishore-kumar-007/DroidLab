package com.nammagamingtamil.droidlab.feature.notiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.feature.notiflow.data.Entry
import com.nammagamingtamil.droidlab.feature.notiflow.data.NotiRepository
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*

@Composable
internal fun originLabel(origin: NotificationOrigin): String = stringResource(
    when (origin) {
        NotificationOrigin.Subscription -> R.string.nf_origin_subscription
        NotificationOrigin.Recommendation -> R.string.nf_origin_recommendation
        NotificationOrigin.SocialOrComment -> R.string.nf_origin_social
        NotificationOrigin.Transactional -> R.string.nf_origin_transactional
        NotificationOrigin.AlertOrSafety -> R.string.nf_origin_alert
        NotificationOrigin.SystemOrOther -> R.string.nf_origin_system
        NotificationOrigin.Unknown -> R.string.nf_origin_unknown
    },
)

internal fun describeConditionTree(node: ConditionNode?, depth: Int = 0): String {
    if (node == null || depth > 4) return ""
    return when (node) {
        is ConditionNode.Leaf -> "${node.condition.field.name} ${node.condition.operator.name} \"${node.condition.value}\""
        is ConditionNode.Not -> "NOT (${describeConditionTree(node.child, depth + 1)})"
        is ConditionNode.And -> node.children.joinToString(" AND ") { child ->
            val part = describeConditionTree(child, depth + 1)
            if (child is ConditionNode.Or) "($part)" else part
        }
        is ConditionNode.Or -> node.children.joinToString(" OR ") { child ->
            val part = describeConditionTree(child, depth + 1)
            if (child is ConditionNode.And) "($part)" else part
        }
    }
}

@Composable
internal fun ConditionTreeEditor(
    node: ConditionNode,
    onChange: (ConditionNode) -> Unit,
    onRemove: (() -> Unit)? = null,
    depth: Int = 0,
) {
    val tokens = LabThemeTokens.current
    LabCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth.coerceAtMost(3) * 10).dp),
        accentColor = if (depth == 0) null else MaterialTheme.colorScheme.primary,
    ) {
        when (node) {
            is ConditionNode.Leaf -> {
                val condition = node.condition
                Menu(fieldLabel(condition.field), Field.entries, { fieldLabel(it) }) { field ->
                    onChange(ConditionNode.Leaf(condition.copy(field = field)))
                }
                Menu(operatorLabel(condition.operator), Operator.entries, { operatorLabel(it) }) { op ->
                    onChange(ConditionNode.Leaf(condition.copy(operator = op)))
                }
                FieldText(condition.value, { value ->
                    onChange(ConditionNode.Leaf(condition.copy(value = value.take(160))))
                }, R.string.nf_keyword)
                if (onRemove != null) {
                    LabCompactAction(
                        text = stringResource(R.string.nf_remove_condition),
                        onClick = onRemove,
                        tone = LabBadgeTone.Neutral,
                    )
                }
            }
            is ConditionNode.Not -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LabStatusBadge(text = stringResource(R.string.nf_group_not), tone = LabBadgeTone.Warning)
                    if (onRemove != null) {
                        LabCompactAction(
                            text = stringResource(R.string.nf_remove_group),
                            onClick = onRemove,
                            tone = LabBadgeTone.Neutral,
                        )
                    }
                }
                ConditionTreeEditor(
                    node = node.child,
                    onChange = { updated -> onChange(ConditionNode.Not(updated)) },
                    depth = depth + 1,
                )
            }
            is ConditionNode.And, is ConditionNode.Or -> {
                val isOr = node is ConditionNode.Or
                val children = if (node is ConditionNode.Or) node.children else (node as ConditionNode.And).children
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LabCompactAction(
                        text = stringResource(if (isOr) R.string.nf_group_or else R.string.nf_group_and),
                        onClick = {
                            val toggled = if (isOr) ConditionNode.And(children) else ConditionNode.Or(children)
                            onChange(toggled)
                        },
                        tone = LabBadgeTone.Accent,
                    )
                    if (onRemove != null) {
                        LabCompactAction(
                            text = stringResource(R.string.nf_remove_group),
                            onClick = onRemove,
                            tone = LabBadgeTone.Neutral,
                        )
                    }
                }
                if (children.isEmpty()) {
                    Text(
                        text = stringResource(R.string.nf_group_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                children.forEachIndexed { index, child ->
                    ConditionTreeEditor(
                        node = child,
                        onChange = { updated ->
                            val next = children.mapIndexed { i, item -> if (i == index) updated else item }
                            onChange(if (isOr) ConditionNode.Or(next) else ConditionNode.And(next))
                        },
                        onRemove = if (children.size > 1) {
                            {
                                val next = children.filterIndexed { i, _ -> i != index }
                                onChange(if (isOr) ConditionNode.Or(next) else ConditionNode.And(next))
                            }
                        } else null,
                        depth = depth + 1,
                    )
                }
                if (children.size < 10) {
                    FlowRowActions {
                        LabCompactAction(
                            text = stringResource(R.string.nf_add_condition),
                            onClick = {
                                val next = children + ConditionNode.Leaf(Condition())
                                onChange(if (isOr) ConditionNode.Or(next) else ConditionNode.And(next))
                            },
                            tone = LabBadgeTone.Neutral,
                        )
                        if (depth < 3) {
                            LabCompactAction(
                                text = stringResource(R.string.nf_add_group),
                                onClick = {
                                    val next = children + ConditionNode.Or(listOf(ConditionNode.Leaf(Condition())))
                                    onChange(if (isOr) ConditionNode.Or(next) else ConditionNode.And(next))
                                },
                                tone = LabBadgeTone.Neutral,
                            )
                            LabCompactAction(
                                text = stringResource(R.string.nf_group_not),
                                onClick = {
                                    val next = children + ConditionNode.Not(ConditionNode.Leaf(Condition()))
                                    onChange(if (isOr) ConditionNode.Or(next) else ConditionNode.And(next))
                                },
                                tone = LabBadgeTone.Warning,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlowRowActions(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LabThemeTokens.current.spacingSm),
        verticalArrangement = Arrangement.spacedBy(LabThemeTokens.current.spacingSm),
        content = { content() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FullRuleSetSimulationSheet(
    rules: List<Rule>,
    topicConfig: TopicConfig,
    repository: NotiRepository,
    onDismiss: () -> Unit,
) {
    var includeDisabledPreset by rememberSaveable { mutableStateOf(true) }
    var results by remember { mutableStateOf<List<Pair<Entry, Decision>>?>(null) }

    LaunchedEffect(rules, topicConfig, includeDisabledPreset) {
        val includeIds = if (includeDisabledPreset) {
            rules.filter { it.presetId == PERSONAL_SMART_FILTER_PRESET_ID }.mapTo(mutableSetOf()) { it.id }
        } else emptySet()
        results = repository.simulateAll(
            overrideRules = rules,
            topicConfig = topicConfig,
            includeDisabledIds = includeIds,
        )
    }

    LabModalSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.nf_sim_title),
    ) {
        Toggle(R.string.nf_sim_include_preset, includeDisabledPreset) { includeDisabledPreset = it }
        val items = results
        if (items == null) {
            CircularProgressIndicator()
        } else if (items.isEmpty()) {
            Text(stringResource(R.string.nf_sim_empty), style = MaterialTheme.typography.bodyMedium)
        } else {
            val allowed = items.count { it.second.rule?.action == Action.Allow }
            val filtered = items.count { it.second.rule?.destructive == true }
            val categorized = items.count { it.second.rule?.action in setOf(Action.Categorize, Action.Priority) }
            val protected = items.count { it.second.protected }
            val untouched = items.size - allowed - filtered - categorized - protected
            LabInfoBanner(
                text = stringResource(R.string.nf_sim_summary, items.size, allowed, categorized, filtered, protected, untouched),
                icon = LabIcons.Shield,
                tone = LabBadgeTone.Accent,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.filter { it.second.rule != null || it.second.protected }.ifEmpty { items }.take(25).forEach { (entry, decision) ->
                    LabCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.title.ifBlank { entry.label },
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val tone = when {
                                decision.protected -> LabBadgeTone.Accent
                                decision.rule?.destructive == true -> LabBadgeTone.Warning
                                decision.rule?.action == Action.Allow -> LabBadgeTone.Active
                                else -> LabBadgeTone.Neutral
                            }
                            LabStatusBadge(
                                text = decision.rule?.action?.let { actionLabel(it) }
                                    ?: if (decision.protected) stringResource(R.string.nf_protected) else categoryLabel(decision.category),
                                tone = tone,
                            )
                        }
                        Text(
                            text = stringResource(R.string.nf_explain_entry, entry.label, decision.explanation),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            LabCompactAction(
                text = stringResource(R.string.nf_close),
                onClick = onDismiss,
                tone = LabBadgeTone.Neutral,
            )
        }
    }
}

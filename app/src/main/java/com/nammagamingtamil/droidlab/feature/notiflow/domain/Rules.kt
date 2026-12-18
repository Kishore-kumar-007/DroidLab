package com.nammagamingtamil.droidlab.feature.notiflow.domain

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nammagamingtamil.droidlab.core.model.Profile
import java.time.LocalTime

enum class Category { Priority, Personal, Work, Promotions, Media, System, Unknown }

enum class NotificationOrigin {
    Subscription,
    Recommendation,
    SocialOrComment,
    Transactional,
    AlertOrSafety,
    SystemOrOther,
    Unknown,
}

enum class Field {
    Title,
    Body,
    Package,
    Channel,
    ChannelName,
    Sender,
    Category,
    Topic,
    Origin,
}

enum class Operator { Contains, Equals, StartsWith, EndsWith, ContainsWord }

enum class Action { Allow, Priority, Categorize, Dismiss, Snooze }

data class TopicConfig(
    val techKeywords: Set<String> = DEFAULT_TECH_KEYWORDS,
    val unwantedKeywords: Set<String> = DEFAULT_UNWANTED_KEYWORDS,
) {
    companion object {
        val DEFAULT_TECH_KEYWORDS = setOf(
            "ai",
            "artificial intelligence",
            "local model",
            "local models",
            "ollama",
            "llm",
            "llms",
            "cybersecurity",
            "infosec",
            "linux",
            "programming",
            "coding",
            "software",
            "developer",
            "java",
            "python",
            "kotlin",
            "android development",
            "android dev",
            "computer",
            "computers",
            "hardware",
            "kernel",
            "open source",
            "self-hosted",
            "docker",
            "git",
        )
        val DEFAULT_UNWANTED_KEYWORDS = setOf(
            "recipe",
            "recipes",
            "cooking",
            "cook",
            "street food",
            "mukbang",
            "asmr eating",
            "baking",
            "kitchen",
            "food vlog",
            "food review",
        )
        val DEFAULT = TopicConfig()
    }
}

data class Notice(
    val pkg: String,
    val title: String = "",
    val body: String = "",
    val channel: String = "",
    val platformCategory: String = "",
    val critical: Boolean = false,
    val channelName: String = "",
    val sender: String = "",
    val topics: Set<String> = emptySet(),
    val origin: NotificationOrigin = NotificationOrigin.Unknown,
    val assignedCategory: Category? = null,
)

data class Condition(
    val field: Field = Field.Title,
    val operator: Operator = Operator.Contains,
    val value: String = "",
)

sealed interface ConditionNode {
    data class Leaf(val condition: Condition) : ConditionNode
    data class And(val children: List<ConditionNode>) : ConditionNode
    data class Or(val children: List<ConditionNode>) : ConditionNode
    data class Not(val child: ConditionNode) : ConditionNode
}

object ConditionTreeCodec {
    fun encode(node: ConditionNode?): String = node?.let { toJson(it).toString() }.orEmpty()

    fun decode(json: String): ConditionNode? {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val root = JsonParser.parseString(trimmed)
            if (!root.isJsonObject) return@runCatching null
            fromJson(root.asJsonObject)
        }.getOrNull()
    }

    private fun toJson(node: ConditionNode): JsonObject = JsonObject().apply {
        when (node) {
            is ConditionNode.Leaf -> {
                addProperty("type", "leaf")
                addProperty("field", node.condition.field.name)
                addProperty("operator", node.condition.operator.name)
                addProperty("value", node.condition.value)
            }
            is ConditionNode.And -> {
                addProperty("type", "and")
                add("children", JsonArray().apply { node.children.forEach { add(toJson(it)) } })
            }
            is ConditionNode.Or -> {
                addProperty("type", "or")
                add("children", JsonArray().apply { node.children.forEach { add(toJson(it)) } })
            }
            is ConditionNode.Not -> {
                addProperty("type", "not")
                add("child", toJson(node.child))
            }
        }
    }

    private fun fromJson(obj: JsonObject, depth: Int = 0): ConditionNode? {
        if (depth > MAX_TREE_DEPTH) return null
        return when (obj.get("type")?.asString) {
            "leaf" -> {
                val field = obj.get("field")?.asString?.let { name ->
                    Field.entries.firstOrNull { it.name == name }
                } ?: return null
                val operator = obj.get("operator")?.asString?.let { name ->
                    Operator.entries.firstOrNull { it.name == name }
                } ?: return null
                val value = obj.get("value")?.asString ?: return null
                ConditionNode.Leaf(Condition(field, operator, value))
            }
            "and" -> {
                val array = obj.getAsJsonArray("children") ?: return null
                if (array.isEmpty) return null
                val children = mutableListOf<ConditionNode>()
                for (elem in array) {
                    if (!elem.isJsonObject) return null
                    val decoded = fromJson(elem.asJsonObject, depth + 1) ?: return null
                    children += decoded
                }
                ConditionNode.And(children)
            }
            "or" -> {
                val array = obj.getAsJsonArray("children") ?: return null
                if (array.isEmpty) return null
                val children = mutableListOf<ConditionNode>()
                for (elem in array) {
                    if (!elem.isJsonObject) return null
                    val decoded = fromJson(elem.asJsonObject, depth + 1) ?: return null
                    children += decoded
                }
                ConditionNode.Or(children)
            }
            "not" -> {
                val child = obj.getAsJsonObject("child") ?: return null
                fromJson(child, depth + 1)?.let(ConditionNode::Not)
            }
            else -> null
        }
    }

    private const val MAX_TREE_DEPTH = 16
}

data class Rule(
    val id: Long = 0,
    val name: String = "",
    val enabled: Boolean = true,
    val pkg: String = "*",
    val conditions: List<Condition> = listOf(Condition()),
    val any: Boolean = false,
    val start: Int? = null,
    val end: Int? = null,
    val action: Action = Action.Priority,
    val category: Category = Category.Unknown,
    val minutes: Int = 30,
    val order: Int = 0,
    val profiles: Set<Profile> = emptySet(),
    val conditionTree: ConditionNode? = null,
    val presetId: String = "",
    val corrupt: Boolean = false,
) {
    fun appliesTo(profile: Profile) = profiles.isEmpty() || profile in profiles
    val destructive get() = action == Action.Dismiss || action == Action.Snooze

    fun effectiveTree(): ConditionNode? = conditionTree ?: when {
        conditions.isEmpty() -> null
        any -> ConditionNode.Or(conditions.map(ConditionNode::Leaf))
        else -> ConditionNode.And(conditions.map(ConditionNode::Leaf))
    }
}

data class Decision(
    val category: Category,
    val rule: Rule? = null,
    val protected: Boolean = false,
    val explanation: String = "",
    val origin: NotificationOrigin = NotificationOrigin.Unknown,
    val topics: Set<String> = emptySet(),
)

data class SimulatedItem(
    val index: Int,
    val decision: Decision,
)

fun matches(
    rule: Rule,
    notice: Notice,
    time: LocalTime,
    topicConfig: TopicConfig = TopicConfig.DEFAULT,
): Boolean {
    if (!rule.enabled) return false
    return matchesPreEnriched(rule, enrichNotice(notice, topicConfig), time)
}

internal fun matchesPreEnriched(
    rule: Rule,
    enriched: Notice,
    time: LocalTime,
): Boolean {
    if (!rule.enabled || rule.corrupt) return false
    if (rule.pkg != "*" && !rule.pkg.equals(enriched.pkg, true)) return false
    val minute = time.hour * 60 + time.minute
    val start = rule.start
    val end = rule.end
    if (start != null && end != null) {
        val active = if (start < end) minute in start until end else minute >= start || minute < end
        if (!active) return false
    }
    val tree = rule.effectiveTree()
    if (tree == null) {
        // Empty conditions are permitted only for explicit non-destructive app-scoped Allow rules.
        return !rule.destructive && rule.action == Action.Allow && rule.pkg != "*" && rule.pkg.isNotBlank()
    }
    return evaluateNode(tree, enriched)
}

internal fun matchesIgnoringEnabled(
    rule: Rule,
    notice: Notice,
    time: LocalTime,
    topicConfig: TopicConfig = TopicConfig.DEFAULT,
): Boolean = matchesPreEnriched(rule.copy(enabled = true), enrichNotice(notice, topicConfig), time)

private fun evaluateNode(node: ConditionNode, notice: Notice): Boolean = when (node) {
    is ConditionNode.Leaf -> matchCondition(node.condition, notice)
    is ConditionNode.And -> node.children.isNotEmpty() && node.children.all { evaluateNode(it, notice) }
    is ConditionNode.Or -> node.children.isNotEmpty() && node.children.any { evaluateNode(it, notice) }
    is ConditionNode.Not -> !evaluateNode(node.child, notice)
}

private fun matchCondition(condition: Condition, notice: Notice): Boolean {
    val text = condition.value.trim()
    if (text.isEmpty()) return false
    if (condition.field == Field.Topic) {
        return notice.topics.any { topic -> matchText(topic, condition.operator, text) }
    }
    val actual = when (condition.field) {
        Field.Title -> notice.title
        Field.Body -> notice.body
        Field.Package -> notice.pkg
        Field.Channel -> notice.channel
        Field.ChannelName -> notice.channelName
        Field.Sender -> notice.sender
        Field.Category -> (notice.assignedCategory ?: classify(notice)).name
        Field.Origin -> notice.origin.name
        Field.Topic -> ""
    }
    if (condition.field == Field.Category &&
        matchText(notice.platformCategory, condition.operator, text)
    ) {
        return true
    }
    return matchText(actual, condition.operator, text)
}

private fun matchText(actual: String, operator: Operator, target: String): Boolean = when (operator) {
    Operator.Contains -> actual.contains(target, ignoreCase = true)
    Operator.Equals -> actual.equals(target, ignoreCase = true)
    Operator.StartsWith -> actual.startsWith(target, ignoreCase = true)
    Operator.EndsWith -> actual.endsWith(target, ignoreCase = true)
    Operator.ContainsWord -> containsWholeWord(actual, target)
}

private val sensitive = Regex(
    """\b(otp|one[ -]time|verification code|security code|passcode|authentication|2fa|banking|bank|upi|transaction|password|login code|sign.in|payment)\b""",
    RegexOption.IGNORE_CASE,
)
private val digits = Regex("""(?<!\d)\d(?:[ -]?\d){3,9}(?!\d)""")

fun isSensitive(notice: Notice): Boolean = sensitive.containsMatchIn(
    "${notice.pkg.replace('.', ' ')} ${notice.title} ${notice.body} ${notice.channel} ${notice.channelName} ${notice.sender}",
)

fun redact(text: String): String = digits.replace(text, "••••")

fun classify(notice: Notice): Category {
    val text = "${notice.pkg} ${notice.channel} ${notice.channelName} ${notice.title} ${notice.body}".lowercase()
    return when {
        notice.platformCategory in setOf("call", "alarm", "emergency") -> Category.Priority
        notice.platformCategory in setOf("progress", "transport") || listOf("download", "playback", "media").any(text::contains) -> Category.Media
        notice.platformCategory in setOf("promo", "recommendation") || listOf("discount", "sale ends", "special offer").any(text::contains) -> Category.Promotions
        listOf("class", "assignment", "meeting", "calendar", "work profile").any(text::contains) -> Category.Work
        notice.platformCategory in setOf("msg", "social", "email") -> Category.Personal
        notice.pkg == "android" || notice.pkg.startsWith("com.android.") || notice.platformCategory in setOf("sys", "service", "err") -> Category.System
        else -> Category.Unknown
    }
}

fun evaluate(notice: Notice, ordered: List<Rule>, time: LocalTime): Decision {
    val detailed = evaluateDetailed(notice, ordered, time)
    return Decision(detailed.category, detailed.rule, detailed.protected)
}

fun evaluateDetailed(
    notice: Notice,
    ordered: List<Rule>,
    time: LocalTime,
    topicConfig: TopicConfig = TopicConfig.DEFAULT,
): Decision = evaluateDetailedPreEnriched(enrichNotice(notice, topicConfig), ordered, time)

internal fun evaluateDetailedPreEnriched(
    enriched: Notice,
    ordered: List<Rule>,
    time: LocalTime,
): Decision {
    val defaultCategory = classify(enriched)
    if (enriched.critical || isSensitive(enriched)) {
        val why = if (enriched.critical) {
            "Protected: critical or urgent notification"
        } else {
            "Protected: sensitive security or payment content"
        }
        return Decision(
            category = defaultCategory,
            protected = true,
            explanation = why,
            origin = enriched.origin,
            topics = enriched.topics,
        )
    }
    val allowRule = ordered.firstOrNull { it.action == Action.Allow && matchesPreEnriched(it, enriched, time) }
    val candidate = allowRule ?: ordered.firstOrNull { matchesPreEnriched(it, enriched, time) }
    if (candidate != null &&
        candidate.destructive &&
        (enriched.origin == NotificationOrigin.AlertOrSafety ||
            "severe_weather" in enriched.topics ||
            "security_alert" in enriched.topics)
    ) {
        return Decision(
            category = defaultCategory,
            protected = true,
            explanation = "Protected: safety or emergency alert notification",
            origin = enriched.origin,
            topics = enriched.topics,
        )
    }
    val rule = candidate
    val category = when (rule?.action) {
        Action.Priority -> Category.Priority
        Action.Categorize -> rule.category
        else -> defaultCategory
    }
    val why = if (rule != null) {
        buildRuleExplanation(rule, enriched)
    } else if (enriched.origin == NotificationOrigin.Unknown && enriched.topics.isEmpty()) {
        "Untouched: uncertain origin and no explicit rule match"
    } else {
        val tags = buildContextSummary(enriched)
        if (tags.isBlank()) "Default heuristic classification (${category.name})"
        else "Untouched by rules ($tags)"
    }
    return Decision(
        category = category,
        rule = rule,
        protected = false,
        explanation = why,
        origin = enriched.origin,
        topics = enriched.topics,
    )
}

private fun buildRuleExplanation(rule: Rule, notice: Notice): String {
    val title = rule.name.ifBlank { "#${rule.id}" }
    val context = buildContextSummary(notice)
    return if (context.isBlank()) {
        "Matched rule \"$title\" (${rule.action.name})"
    } else {
        "Matched rule \"$title\" (${rule.action.name}; $context)"
    }
}

private fun buildContextSummary(notice: Notice): String = buildList {
    if (notice.origin != NotificationOrigin.Unknown) add("Origin: ${notice.origin.name}")
    if (notice.topics.isNotEmpty()) add("Topics: ${notice.topics.sorted().joinToString(", ")}")
}.joinToString(", ")

fun preview(rule: Rule, history: List<Pair<Notice, LocalTime>>): List<Int> =
    history.indices.filter { index ->
        val (notice, time) = history[index]
        evaluate(notice, listOf(rule), time).rule != null
    }

fun simulateRuleSet(
    ordered: List<Rule>,
    history: List<Pair<Notice, LocalTime>>,
    topicConfig: TopicConfig = TopicConfig.DEFAULT,
    includeDisabledIds: Set<Long> = emptySet(),
): List<SimulatedItem> {
    val effectiveRules = ordered.map { rule ->
        if (!rule.enabled && rule.id in includeDisabledIds) rule.copy(enabled = true) else rule
    }
    return history.mapIndexed { index, (notice, time) ->
        SimulatedItem(index, evaluateDetailed(notice, effectiveRules, time, topicConfig))
    }
}

fun isNewDelivery(exists: Boolean, imported: Boolean, snoozeReturn: Boolean) =
    !exists && !imported && !snoozeReturn

fun isStaleReplay(lastPost: Long?, posted: Long, active: Boolean, imported: Boolean, snoozeReturn: Boolean) =
    lastPost != null && posted <= lastPost && !active && !imported && !snoozeReturn

const val DAY = 86_400_000L
fun retentionCutoff(now: Long, days: Int): Long? = if (days == 0) null else now - days * DAY
fun filteredPercent(filtered: Int, total: Int) = if (total == 0) 0 else (100L * filtered / total).toInt()

package com.nammagamingtamil.droidlab.feature.notiflow.domain

import java.time.LocalTime
import com.nammagamingtamil.droidlab.core.model.Profile

enum class Category { Priority, Personal, Work, Promotions, Media, System, Unknown }
enum class Field { Title, Body, Package, Channel }
enum class Operator { Contains, Equals, StartsWith, EndsWith }
enum class Action { Allow, Priority, Categorize, Dismiss, Snooze }

data class Notice(
    val pkg: String,
    val title: String = "",
    val body: String = "",
    val channel: String = "",
    val platformCategory: String = "",
    val critical: Boolean = false,
)

data class Condition(val field: Field = Field.Title, val operator: Operator = Operator.Contains, val value: String = "")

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
) {
    fun appliesTo(profile: Profile) = profiles.isEmpty() || profile in profiles
    val destructive get() = action == Action.Dismiss || action == Action.Snooze
}

data class Decision(val category: Category, val rule: Rule? = null, val protected: Boolean = false)

fun matches(rule: Rule, notice: Notice, time: LocalTime): Boolean {
    if (!rule.enabled || (rule.pkg != "*" && !rule.pkg.equals(notice.pkg, true))) return false
    val minute = time.hour * 60 + time.minute
    val start = rule.start
    val end = rule.end
    if (start != null && end != null) {
        val active = if (start < end) minute in start until end else minute >= start || minute < end
        if (!active) return false
    }
    val outcomes = rule.conditions.map { condition ->
        val actual = when (condition.field) {
            Field.Title -> notice.title
            Field.Body -> notice.body
            Field.Package -> notice.pkg
            Field.Channel -> notice.channel
        }
        val text = condition.value.trim()
        text.isNotEmpty() && when (condition.operator) {
            Operator.Contains -> actual.contains(text, true)
            Operator.Equals -> actual.equals(text, true)
            Operator.StartsWith -> actual.startsWith(text, true)
            Operator.EndsWith -> actual.endsWith(text, true)
        }
    }
    return outcomes.isEmpty() || if (rule.any) outcomes.any { it } else outcomes.all { it }
}

private val sensitive = Regex(
    """\b(otp|one[ -]time|verification code|security code|passcode|authentication|2fa|banking|bank|upi|transaction|password|login code|sign.in|payment)\b""",
    RegexOption.IGNORE_CASE,
)
private val digits = Regex("""(?<!\d)\d(?:[ -]?\d){3,9}(?!\d)""")
fun isSensitive(notice: Notice) =
    sensitive.containsMatchIn("${notice.pkg.replace('.', ' ')} ${notice.title} ${notice.body} ${notice.channel}")

fun redact(text: String): String = digits.replace(text, "••••")

fun classify(notice: Notice): Category {
    val text = "${notice.pkg} ${notice.channel} ${notice.title} ${notice.body}".lowercase()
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
    val default = classify(notice)
    if (notice.critical || isSensitive(notice)) return Decision(default, protected = true)
    val rule = ordered.firstOrNull { it.action == Action.Allow && matches(it, notice, time) }
        ?: ordered.firstOrNull { matches(it, notice, time) }
    val category = when (rule?.action) {
        Action.Priority -> Category.Priority
        Action.Categorize -> rule.category
        else -> default
    }
    return Decision(category, rule)
}

fun preview(rule: Rule, history: List<Pair<Notice, LocalTime>>): List<Int> =
    history.indices.filter { index ->
        val (notice, time) = history[index]
        evaluate(notice, listOf(rule), time).rule != null
    }

fun isNewDelivery(exists: Boolean, imported: Boolean, snoozeReturn: Boolean) =
    !exists && !imported && !snoozeReturn

fun isStaleReplay(lastPost: Long?, posted: Long, active: Boolean, imported: Boolean, snoozeReturn: Boolean) =
    lastPost != null && posted <= lastPost && !active && !imported && !snoozeReturn

const val DAY = 86_400_000L
fun retentionCutoff(now: Long, days: Int): Long? = if (days == 0) null else now - days * DAY
fun filteredPercent(filtered: Int, total: Int) = if (total == 0) 0 else (100L * filtered / total).toInt()

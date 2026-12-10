package com.nammagamingtamil.droidlab.feature.focusos

import com.nammagamingtamil.droidlab.core.model.Profile
import java.time.LocalDate
import java.time.ZoneId

internal const val MINUTE = 60_000L

data class FocusSession(
    val id: String, val label: String, val profile: Profile, val previous: Profile,
    val target: Long, val work: Long, val rest: Long, val started: Long,
    val boot: Int, val anchor: Long, val elapsed: Long = 0, val paused: Boolean = false,
    val dnd: Boolean = false,
) {
    val total: Long get() = target + ((target - 1) / work) * rest

    fun elapsedAt(now: Long, bootNow: Int): Long =
        (elapsed + if (paused || boot != bootNow) 0 else (now - anchor).coerceAtLeast(0)).coerceIn(0, total)

    fun focusedAt(elapsed: Long): Long {
        val cycle = work + rest
        return ((elapsed / cycle) * work + (elapsed % cycle).coerceAtMost(work)).coerceAtMost(target)
    }

    fun onBreak(elapsed: Long): Boolean = elapsed < total && elapsed % (work + rest) >= work

    fun phaseRemaining(elapsed: Long): Long {
        val phaseEnd = (elapsed / (work + rest)) * (work + rest) +
            if (onBreak(elapsed)) work + rest else work
        return (minOf(total, phaseEnd) - elapsed).coerceAtLeast(0)
    }

    fun effectiveProfile(current: Profile): Profile = if (current == previous) profile else current
}

data class FocusRecord(val id: String, val label: String, val profile: Profile, val end: Long, val focused: Long, val complete: Boolean)

internal fun dayBoundary(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

data class UsageEvent(val time: Long, val pkg: String, val activity: String, val kind: Int)
data class UsageSpan(val pkg: String, val start: Long, val end: Long)

// One foreground interval per package even if several activities overlap.
fun foregroundSpans(events: List<UsageEvent>, from: Long, until: Long): List<UsageSpan> {
    val active = mutableMapOf<String, MutableSet<String>>()
    val opened = mutableMapOf<String, Long>()
    val spans = mutableListOf<UsageSpan>()
    fun close(pkg: String, at: Long) {
        val begin = maxOf(opened.remove(pkg) ?: return, from)
        val finish = minOf(at, until)
        if (finish > begin) spans += UsageSpan(pkg, begin, finish)
    }
    events.forEach { event ->
        when (event.kind) {
            1 -> {
                val activities = active.getOrPut(event.pkg) { mutableSetOf() }
                if (activities.isEmpty()) opened[event.pkg] = event.time
                activities.add(event.activity)
            }
            2 -> {
                val activities = active[event.pkg]
                if (activities?.remove(event.activity) == true && activities.isEmpty()) close(event.pkg, event.time)
            }
            3 -> {
                opened.keys.toList().forEach { close(it, event.time) }
                active.clear()
            }
        }
    }
    opened.keys.toList().forEach { close(it, until) }
    return spans
}


internal fun ownedDndRuleIds(condition: String, rules: Map<String, String>): Set<String> =
    rules.filterValues { it == condition }.keys

internal fun recordSession(history: List<FocusRecord>, finished: FocusRecord): List<FocusRecord> =
    (listOf(finished) + history.filterNot { it.id == finished.id }).take(1000)

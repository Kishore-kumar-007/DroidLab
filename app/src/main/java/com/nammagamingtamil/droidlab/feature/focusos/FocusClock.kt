package com.nammagamingtamil.droidlab.feature.focusos

import com.nammagamingtamil.droidlab.core.model.Profile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal const val MINUTE = 60_000L

data class FocusSession(
    val id: String, val label: String, val profile: Profile, val previous: Profile,
    val target: Long, val work: Long, val rest: Long, val started: Long,
    val boot: Int, val anchor: Long, val elapsed: Long = 0, val paused: Boolean = false,
    val dnd: Boolean = false,
) {
    private val safeTarget: Long get() = target.coerceAtLeast(1L)
    private val safeWork: Long get() = work.coerceAtLeast(1L)
    private val safeRest: Long get() = rest.coerceAtLeast(0L)

    val total: Long get() = safeTarget + ((safeTarget - 1) / safeWork) * safeRest

    fun elapsedAt(now: Long, bootNow: Int): Long =
        (elapsed.coerceAtLeast(0L) + if (paused || boot != bootNow) 0L else (now - anchor).coerceAtLeast(0L)).coerceIn(0L, total)

    fun focusedAt(elapsed: Long): Long {
        val clamped = elapsed.coerceAtLeast(0L)
        val cycle = (safeWork + safeRest).coerceAtLeast(1L)
        return ((clamped / cycle) * safeWork + (clamped % cycle).coerceAtMost(safeWork)).coerceAtMost(safeTarget)
    }

    fun onBreak(elapsed: Long): Boolean {
        val clamped = elapsed.coerceAtLeast(0L)
        val cycle = (safeWork + safeRest).coerceAtLeast(1L)
        return clamped < total && clamped % cycle >= safeWork
    }

    fun phaseRemaining(elapsed: Long): Long {
        val clamped = elapsed.coerceAtLeast(0L)
        val cycle = (safeWork + safeRest).coerceAtLeast(1L)
        val phaseEnd = (clamped / cycle) * cycle +
            if (onBreak(clamped)) cycle else safeWork
        return (minOf(total, phaseEnd) - clamped).coerceAtLeast(0L)
    }

    fun isActiveAt(now: Long, bootNow: Int): Boolean = boot == bootNow && elapsedAt(now, bootNow) < total

    fun effectiveProfile(current: Profile): Profile = if (current == previous) profile else current

    fun activeEffectiveProfile(current: Profile, now: Long, bootNow: Int): Profile =
        if (isActiveAt(now, bootNow)) effectiveProfile(current) else current
}

data class FocusRecord(val id: String, val label: String, val profile: Profile, val end: Long, val focused: Long, val complete: Boolean)

internal fun dayBoundary(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

internal fun nextMidnightDelayMillis(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
    val tomorrow = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().plusDays(1)
    return (dayBoundary(tomorrow, zone) - nowMillis).coerceAtLeast(1_000L)
}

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

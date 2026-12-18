package com.nammagamingtamil.droidlab.feature.focusos

import com.nammagamingtamil.droidlab.core.model.Profile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal const val MINUTE = 60_000L

enum class FocusMode { Pomodoro, DeepFocus, Flow }

enum class FocusPhase(val isBreak: Boolean) {
    Focus(false),
    ShortBreak(true),
    LongBreak(true),
    FlowWork(false),
    FlowBreak(true),
}

data class FocusLabel(
    val id: String,
    val name: String,
    val colorHex: Long,
)

data class FocusPreset(
    val id: String,
    val name: String,
    val mode: FocusMode,
    val profile: Profile,
    val durationMinutes: Int,
    val workMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val roundsBeforeLongBreak: Int,
    val flowBreakRatio: Int,
)

internal val defaultFocusLabelColors: List<Long> = listOf(
    0xFF818CF8L, // Indigo
    0xFF34D399L, // Emerald
    0xFF22D3EEL, // Cyan
    0xFFFBBF24L, // Amber
    0xFFFB7185L, // Rose
    0xFFC084FCL, // Violet
)

internal fun defaultFocusPresets(): List<FocusPreset> = listOf(
    FocusPreset("preset-pomo-25", "Pomodoro 25/5", FocusMode.Pomodoro, Profile.Normal, 100, 25, 5, 15, 4, 5),
    FocusPreset("preset-deep-50", "Deep Focus 50", FocusMode.DeepFocus, Profile.Coding, 50, 50, 0, 0, 1, 0),
    FocusPreset("preset-flow", "Flow (1:5)", FocusMode.Flow, Profile.Normal, 720, 720, 0, 0, 1, 5),
)

internal data class FocusSegment(
    val phase: FocusPhase,
    val round: Int,
    val start: Long,
    val end: Long,
    val isBreak: Boolean,
)

data class FocusSession(
    val id: String, val label: String, val profile: Profile, val previous: Profile,
    val target: Long, val work: Long, val rest: Long, val started: Long,
    val boot: Int, val anchor: Long, val elapsed: Long = 0, val paused: Boolean = false,
    val dnd: Boolean = false,
    val mode: FocusMode = if (rest > 0L) FocusMode.Pomodoro else FocusMode.DeepFocus,
    val longBreak: Long = 0L,
    val roundsBeforeLongBreak: Int = 4,
    val flowBreakRatio: Int = 0,
    val skippedWorkMs: Long = 0L,
    val frozenWorkMs: Long? = null,
    val labelColorHex: Long = 0L,
) {
    private val safeTarget: Long get() = target.coerceAtLeast(1L)
    private val safeWork: Long get() = work.coerceAtLeast(1L)
    private val safeRest: Long get() = rest.coerceAtLeast(0L)
    private val safeLongBreak: Long get() = longBreak.coerceAtLeast(0L)
    private val safeRoundsBeforeLong: Int get() = roundsBeforeLongBreak.coerceAtLeast(1)

    internal val segments: List<FocusSegment> by lazy {
        if (frozenWorkMs != null) {
            return@lazy listOf(FocusSegment(FocusPhase.FlowBreak, 1, 0L, safeTarget, isBreak = true))
        }
        if (mode == FocusMode.Flow) {
            return@lazy listOf(FocusSegment(FocusPhase.FlowWork, 1, 0L, safeTarget, isBreak = false))
        }
        if (mode == FocusMode.DeepFocus || (safeRest == 0L && safeLongBreak == 0L)) {
            return@lazy listOf(FocusSegment(FocusPhase.Focus, 1, 0L, safeTarget, isBreak = false))
        }
        buildList {
            var cursor = 0L
            var remaining = safeTarget
            var round = 1
            while (remaining > 0L) {
                val chunk = minOf(safeWork, remaining)
                add(FocusSegment(FocusPhase.Focus, round, cursor, cursor + chunk, isBreak = false))
                cursor += chunk
                remaining -= chunk
                if (remaining > 0L) {
                    val isLong = safeLongBreak > 0L && round % safeRoundsBeforeLong == 0
                    val breakDuration = if (isLong) safeLongBreak else safeRest
                    if (breakDuration > 0L) {
                        add(
                            FocusSegment(
                                phase = if (isLong) FocusPhase.LongBreak else FocusPhase.ShortBreak,
                                round = round,
                                start = cursor,
                                end = cursor + breakDuration,
                                isBreak = true,
                            ),
                        )
                        cursor += breakDuration
                    }
                }
                round++
            }
        }
    }

    val total: Long get() = segments.lastOrNull()?.end ?: safeTarget

    val totalRounds: Int get() = segments.count { !it.isBreak }.coerceAtLeast(1)

    fun elapsedAt(now: Long, bootNow: Int): Long =
        (elapsed.coerceAtLeast(0L) + if (paused || boot != bootNow) 0L else (now - anchor).coerceAtLeast(0L)).coerceIn(0L, total)

    fun focusedAt(elapsed: Long): Long {
        frozenWorkMs?.let { return it.coerceAtLeast(0L) }
        val clamped = elapsed.coerceAtLeast(0L)
        if (mode == FocusMode.Flow) return clamped.coerceAtMost(total)
        val rawWork = segments.asSequence()
            .filter { !it.isBreak }
            .sumOf { seg -> (minOf(clamped, seg.end) - seg.start).coerceAtLeast(0L) }
        return (rawWork - skippedWorkMs.coerceAtLeast(0L)).coerceIn(0L, safeTarget)
    }

    internal fun segmentAt(elapsed: Long): FocusSegment {
        val clamped = elapsed.coerceIn(0L, total)
        return segments.firstOrNull { clamped < it.end } ?: segments.last()
    }

    fun phaseAt(elapsed: Long): FocusPhase = segmentAt(elapsed).phase

    fun roundIndexAt(elapsed: Long): Int = segmentAt(elapsed).round

    fun onBreak(elapsed: Long): Boolean {
        val clamped = elapsed.coerceAtLeast(0L)
        return clamped < total && phaseAt(clamped).isBreak
    }

    fun phaseRemaining(elapsed: Long): Long {
        val clamped = elapsed.coerceIn(0L, total)
        val seg = segmentAt(clamped)
        return (seg.end - clamped).coerceAtLeast(0L)
    }

    fun phaseDuration(elapsed: Long): Long {
        val seg = segmentAt(elapsed)
        return (seg.end - seg.start).coerceAtLeast(1L)
    }

    fun phaseProgress(elapsed: Long): Float {
        val clamped = elapsed.coerceIn(0L, total)
        if (mode == FocusMode.Flow && frozenWorkMs == null) {
            return ((clamped % MINUTE) / MINUTE.toFloat()).coerceIn(0f, 1f)
        }
        val seg = segmentAt(clamped)
        val len = (seg.end - seg.start).coerceAtLeast(1L)
        return ((clamped - seg.start).toFloat() / len.toFloat()).coerceIn(0f, 1f)
    }

    fun flowBreakBudgetAt(elapsed: Long): Long {
        if (mode != FocusMode.Flow || frozenWorkMs != null || flowBreakRatio <= 0) return 0L
        return (elapsed.coerceAtLeast(0L) / flowBreakRatio).coerceAtLeast(0L)
    }

    fun startFlowBreakAt(now: Long, bootNow: Int): FocusSession? {
        if (mode != FocusMode.Flow || frozenWorkMs != null || flowBreakRatio <= 0) return null
        val worked = elapsedAt(now, bootNow)
        val budget = flowBreakBudgetAt(worked)
        if (budget < 1_000L) return null
        return copy(
            target = budget,
            work = budget,
            rest = 0L,
            longBreak = 0L,
            anchor = now,
            elapsed = 0L,
            paused = false,
            skippedWorkMs = 0L,
            frozenWorkMs = worked,
        )
    }

    fun skipPhaseAt(now: Long, bootNow: Int): FocusSession {
        if (mode == FocusMode.Flow && frozenWorkMs == null) {
            return startFlowBreakAt(now, bootNow) ?: this
        }
        val currentElapsed = elapsedAt(now, bootNow)
        val seg = segmentAt(currentElapsed)
        val addedSkip = if (!seg.isBreak) (seg.end - currentElapsed).coerceAtLeast(0L) else 0L
        return copy(
            elapsed = seg.end.coerceIn(0L, total),
            anchor = now,
            skippedWorkMs = (skippedWorkMs.coerceAtLeast(0L) + addedSkip),
        )
    }

    fun resetSession(now: Long): FocusSession = copy(
        anchor = now,
        elapsed = 0L,
        paused = true,
        skippedWorkMs = 0L,
        frozenWorkMs = if (frozenWorkMs != null) frozenWorkMs else null,
    )

    fun isActiveAt(now: Long, bootNow: Int): Boolean = boot == bootNow && elapsedAt(now, bootNow) < total

    fun effectiveProfile(current: Profile): Profile = if (current == previous) profile else current

    fun activeEffectiveProfile(current: Profile, now: Long, bootNow: Int): Profile =
        if (isActiveAt(now, bootNow)) effectiveProfile(current) else current
}

data class FocusRecord(
    val id: String,
    val label: String,
    val profile: Profile,
    val end: Long,
    val focused: Long,
    val complete: Boolean,
    val mode: FocusMode = FocusMode.DeepFocus,
    val labelColorHex: Long = 0L,
)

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

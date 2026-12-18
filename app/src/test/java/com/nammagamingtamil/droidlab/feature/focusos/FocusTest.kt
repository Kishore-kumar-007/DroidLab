package com.nammagamingtamil.droidlab.feature.focusos

import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.notiflow.capture.OpenOutcome
import com.nammagamingtamil.droidlab.feature.notiflow.capture.launchWithFallback
import com.nammagamingtamil.droidlab.feature.notiflow.domain.Rule
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FocusTest {
    private val work = 25 * MINUTE
    private val rest = 5 * MINUTE
    private val session = FocusSession("test", "Study", Profile.Exam, Profile.Normal,
        45 * MINUTE, work, rest, 0, 7, 1_000)

    @Test fun pausesAndResumesUsingElapsedAnchors() {
        val atPause = session.elapsedAt(1_000 + work, 7)
        val paused = session.copy(paused = true, elapsed = atPause)
        assertEquals(work, paused.elapsedAt(5_000_000, 7))
        val resumed = paused.copy(paused = false, anchor = 5_000_000)
        assertEquals(work + rest, resumed.elapsedAt(5_000_000 + rest, 7))
        assertTrue(resumed.onBreak(work))
        assertEquals(rest, resumed.phaseRemaining(work))
        assertEquals(work, resumed.focusedAt(work + rest))
    }

    @Test fun preservesElapsedAcrossRecreationAndStopsTrustingAnchorAcrossBoots() {
        val recovered = session.copy(elapsed = work, anchor = 12_000)
        assertEquals(work + rest, recovered.elapsedAt(12_000 + rest, 7))
        assertEquals(work, recovered.elapsedAt(900_000, 8))
        assertEquals(50 * MINUTE, recovered.total)
        assertEquals(45 * MINUTE, recovered.focusedAt(recovered.total))
    }

    @Test fun profileOverrideLeavesManualSelectionAndGlobalRulesAvailable() {
        assertEquals(Profile.Exam, session.effectiveProfile(Profile.Normal))
        assertEquals(Profile.Sleep, session.effectiveProfile(Profile.Sleep))
        assertTrue(Profile.entries.all { Rule().appliesTo(it) })
        val scoped = Rule(profiles = setOf(Profile.Exam, Profile.Coding))
        assertTrue(scoped.appliesTo(session.effectiveProfile(Profile.Normal)))
        assertFalse(scoped.appliesTo(Profile.Normal))
        assertFalse(scoped.appliesTo(session.effectiveProfile(Profile.Sleep)))
    }

    @Test fun foregroundUsageClipsBoundariesAndUnifiesOverlappingActivities() {
        val events = listOf(
            UsageEvent(5, "app", "first", 1),
            UsageEvent(12, "app", "second", 1),
            UsageEvent(17, "app", "first", 2),
            UsageEvent(26, "app", "second", 2),
            UsageEvent(29, "app", "first", 1),
            UsageEvent(30, "", "", 3),
        )
        assertEquals(listOf(UsageSpan("app", 10, 26), UsageSpan("app", 29, 30)),
            foregroundSpans(events, 10, 42))
    }

    @Test fun localDayUsesZoneRulesAcrossDaylightSaving() {
        val zone = ZoneId.of("America/New_York")
        val day = LocalDate.of(2026, 3, 8)
        assertEquals(23 * 60 * MINUTE, dayBoundary(day.plusDays(1), zone) - dayBoundary(day, zone))
    }

    @Test fun endingSessionTargetsOnlyOwnedDndRule() {
        val rules = mapOf("other" to "condition://droidlab/other", "owned" to "condition://droidlab/test")
        assertEquals(setOf("owned"), ownedDndRuleIds("condition://droidlab/test", rules))
        assertTrue(ownedDndRuleIds("condition://droidlab/removed", rules).isEmpty())
    }

    @Test fun historyFinalizationIsIdempotentAndKeepsEarlierRecords() {
        val finished = FocusRecord("test", "Study", Profile.Exam, 10_000, work, true)
        val earlier = finished.copy(id = "earlier", complete = false)
        assertEquals(listOf(finished, earlier), recordSession(listOf(finished, earlier), finished))
    }

    @Test fun launchDistinguishesNotificationAppAndFallbackOutcomes() {
        val calls = mutableListOf<String>()
        var expiredNotified = 0
        assertEquals(OpenOutcome.OpenedNotification,
            launchWithFallback({ calls += "original" }, { calls += "fallback" }) { expiredNotified++ })
        assertEquals(listOf("original"), calls)
        assertEquals(0, expiredNotified)

        assertEquals(OpenOutcome.OpenedAppFallback,
            launchWithFallback({ throw IllegalStateException() }, { calls += "fallback" }) { expiredNotified++ })
        assertEquals(listOf("original", "fallback"), calls)
        assertEquals(1, expiredNotified)

        assertEquals(OpenOutcome.OpenedApp,
            launchWithFallback(null, { calls += "app" }) { expiredNotified++ })
        assertEquals(1, expiredNotified)

        assertEquals(OpenOutcome.Unavailable,
            launchWithFallback({ throw IllegalStateException() }, { throw IllegalStateException() }) { expiredNotified++ })
        assertEquals(2, expiredNotified)
    }

    @Test fun focusAlarmAcceptsBootExplicitAlarmAndLegacySessionActionOnly() {
        assertTrue(isValidFocusAlarmAction("android.intent.action.BOOT_COMPLETED"))
        assertTrue(isValidFocusAlarmAction(ACTION_FOCUS_ALARM))
        assertFalse(isValidFocusAlarmAction(null, hasActiveSession = false))
        assertTrue(isValidFocusAlarmAction(null, hasActiveSession = true))
        assertFalse(isValidFocusAlarmAction("com.example.UNEXPECTED", hasActiveSession = true))
    }

    @Test fun focusDecodingSurvivesCorruptJsonWithoutErasingRawData() {
        val corruptSession = decodeFocusSession("{not-json")
        assertTrue(corruptSession.corrupt)
        assertNull(corruptSession.value)

        val unknownProfileSession = decodeFocusSession("""{"id":"1","label":"x","profile":"FUTURE","previous":"Normal","target":60,"work":60,"rest":0,"started":1,"boot":1,"anchor":1,"elapsed":0,"paused":false,"dnd":false}""")
        assertTrue(unknownProfileSession.corrupt)
        assertNull(unknownProfileSession.value)

        val mixedHistory = """[
            {"id":"a","label":"Good","profile":"Exam","end":1000,"focused":600,"complete":true},
            {"id":"b","label":"BadEnum","profile":"UNKNOWN","end":2000,"focused":300,"complete":false},
            "not-an-object"
        ]"""
        val history = decodeFocusHistory(mixedHistory)
        assertFalse(history.corrupt)
        assertEquals(1, history.value.size)
        assertEquals("a", history.value.single().id)

        val corruptHistory = decodeFocusHistory("corrupt-array")
        assertTrue(corruptHistory.corrupt)
        assertTrue(corruptHistory.value.isEmpty())
        assertNull(appendFocusHistory("corrupt-array", FocusRecord("n", "", Profile.Normal, 1, 1, true)))

        val limits = decodeFocusLimits("""{"com.good":30,"com.bad":"abc","com.zero":0}""")
        assertFalse(limits.corrupt)
        assertEquals(mapOf("com.good" to 30), limits.value)
        assertTrue(decodeFocusLimits("{bad").corrupt)

        assertEquals(FocusConfig(), decodeFocusConfig("{bad"))
    }

    @Test fun runningSessionUsesEffectiveProfileGoalRatherThanIdleDropdown() {
        val configs = mapOf(
            Profile.Normal to FocusConfig(focusGoal = 60),
            Profile.Exam to FocusConfig(focusGoal = 180),
            Profile.Coding to FocusConfig(focusGoal = 120),
        )
        assertEquals(180, focusGoalForView(session, Profile.Normal, Profile.Coding, configs))
        assertEquals(120, focusGoalForView(null, Profile.Normal, Profile.Coding, configs))
        assertEquals(120, focusGoalForView(session, Profile.Coding, Profile.Exam, configs))
    }

    @Test fun sessionNumericInvariantsRejectZeroOrNegativeDurations() {
        val zeroWork = decodeFocusSession("""{"id":"1","label":"x","profile":"Exam","previous":"Normal","target":60000,"work":0,"rest":0,"started":1,"boot":1,"anchor":1,"elapsed":0,"paused":false,"dnd":false}""")
        assertTrue(zeroWork.corrupt)
        assertNull(zeroWork.value)

        val negativeTarget = decodeFocusSession("""{"id":"1","label":"x","profile":"Exam","previous":"Normal","target":-1,"work":60000,"rest":0,"started":1,"boot":1,"anchor":1,"elapsed":0,"paused":false,"dnd":false}""")
        assertTrue(negativeTarget.corrupt)
        assertNull(negativeTarget.value)

        val negativeElapsed = decodeFocusSession("""{"id":"1","label":"x","profile":"Exam","previous":"Normal","target":60000,"work":60000,"rest":0,"started":1,"boot":1,"anchor":1,"elapsed":-5,"paused":false,"dnd":false}""")
        assertTrue(negativeElapsed.corrupt)
        assertNull(negativeElapsed.value)

        // Direct construction with zero/negative inputs must not divide by zero.
        val directBroken = session.copy(target = 0L, work = 0L, rest = -5L, elapsed = -10L)
        assertTrue(directBroken.total >= 1L)
        assertEquals(0L, directBroken.focusedAt(0L))
        assertTrue(directBroken.focusedAt(100L) in 0L..1L)
        assertEquals(0L, directBroken.phaseRemaining(100L))
    }

    @Test fun staleDndReconcilesAcrossSessionsAndExpiredSessionStopsOverridingProfile() = runBlocking {
        // Stale DND must be removed when no session is active, when active session has dnd=false, or on URI mismatch.
        assertTrue(shouldRemoveOwnedDnd("condition://app/focus/old", null, null))
        assertTrue(shouldRemoveOwnedDnd("condition://app/focus/old", session.copy(dnd = false), "condition://app/focus/test"))
        assertTrue(shouldRemoveOwnedDnd("condition://app/focus/old", session.copy(dnd = true), "condition://app/focus/test"))
        assertFalse(shouldRemoveOwnedDnd("condition://app/focus/test", session.copy(dnd = true), "condition://app/focus/test"))
        assertFalse(shouldRemoveOwnedDnd(null, session.copy(dnd = false), null))

        // Expired or boot-mismatched sessions cannot override profile before async reconcile finishes.
        val expiredSession = session.copy(elapsed = session.total)
        assertFalse(expiredSession.isActiveAt(1_000, 7))
        assertEquals(Profile.Normal, expiredSession.activeEffectiveProfile(Profile.Normal, 1_000, 7))
        assertFalse(session.isActiveAt(1_000, 8))
        assertEquals(Profile.Normal, session.activeEffectiveProfile(Profile.Normal, 1_000, 8))
        assertTrue(session.isActiveAt(2_000, 7))
        assertEquals(Profile.Exam, session.activeEffectiveProfile(Profile.Normal, 2_000, 7))

        // Midnight delay helper spans local timezone rollover cleanly.
        val zone = ZoneId.of("Asia/Kolkata")
        val beforeMidnight = LocalDate.of(2026, 12, 18).atTime(23, 59, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(30_000L, nextMidnightDelayMillis(beforeMidnight, zone))

        // FocusAlarm helper catches DataStore/runtime failures without crashing process.
        assertFalse(executeFocusAlarm(true, { false }, { throw java.io.IOException("DataStore read failed") }))
        var reconciled = false
        assertTrue(executeFocusAlarm(true, { false }, { reconciled = true }))
        assertTrue(reconciled)
    }

    @Test fun decodesLegacy083SessionAndHistoryWithoutCorruption() {
        val legacySessionJson = """{"id":"legacy-1","label":"Math","profile":"Exam","previous":"Normal","target":1500000,"work":1500000,"rest":300000,"started":1000,"boot":3,"anchor":2000,"elapsed":60000,"paused":false,"dnd":false}"""
        val decoded = decodeFocusSession(legacySessionJson)
        assertFalse(decoded.corrupt)
        val s = decoded.value!!
        assertEquals(FocusMode.Pomodoro, s.mode)
        assertEquals(0L, s.longBreak)
        assertEquals(4, s.roundsBeforeLongBreak)
        assertEquals(0L, s.labelColorHex)

        val legacyHistoryJson = """[{"id":"r1","label":"Reading","profile":"Coding","end":50000,"focused":1500000,"complete":true}]"""
        val history = decodeFocusHistory(legacyHistoryJson)
        assertFalse(history.corrupt)
        assertEquals(1, history.value.size)
        assertEquals(FocusMode.DeepFocus, history.value.single().mode)
        assertEquals(0L, history.value.single().labelColorHex)
    }

    @Test fun pomodoroLongBreakSkipAndResetPreserveHonestWorkTime() {
        val pomo = FocusSession(
            id = "p1", label = "Algorithms", profile = Profile.Coding, previous = Profile.Normal,
            target = 100 * MINUTE, work = 25 * MINUTE, rest = 5 * MINUTE,
            started = 0L, boot = 7, anchor = 1_000L,
            mode = FocusMode.Pomodoro, longBreak = 15 * MINUTE, roundsBeforeLongBreak = 2,
        )
        // Round 1 focus -> Round 1 short break -> Round 2 focus -> Long break -> Round 3..4
        assertEquals(FocusPhase.Focus, pomo.phaseAt(0L))
        assertEquals(FocusPhase.ShortBreak, pomo.phaseAt(25 * MINUTE))
        assertEquals(5 * MINUTE, pomo.phaseRemaining(25 * MINUTE))
        assertEquals(FocusPhase.Focus, pomo.phaseAt(30 * MINUTE))
        // After round 2 (elapsed = 55m), long break applies instead of short break.
        assertEquals(FocusPhase.LongBreak, pomo.phaseAt(55 * MINUTE))
        assertEquals(15 * MINUTE, pomo.phaseRemaining(55 * MINUTE))
        assertEquals(1, pomo.roundIndexAt(0L))
        assertEquals(2, pomo.roundIndexAt(30 * MINUTE))
        assertEquals(4, pomo.totalRounds)

        // Skipping mid-focus at 10m advances to ShortBreak without crediting unworked 15m.
        val skippedToBreak = pomo.skipPhaseAt(now = 1_000L + 10 * MINUTE, bootNow = 7)
        assertEquals(FocusPhase.ShortBreak, skippedToBreak.phaseAt(skippedToBreak.elapsed))
        assertEquals(10 * MINUTE, skippedToBreak.focusedAt(skippedToBreak.elapsed))

        // Skipping break advances cleanly to Round 2 Focus keeping 10m credited work.
        val skippedToRound2 = skippedToBreak.skipPhaseAt(now = 1_000L + 10 * MINUTE, bootNow = 7)
        assertEquals(FocusPhase.Focus, skippedToRound2.phaseAt(skippedToRound2.elapsed))
        assertEquals(10 * MINUTE, skippedToRound2.focusedAt(skippedToRound2.elapsed))

        // Resetting clears elapsed and skipped offset while pausing at start.
        val reset = skippedToRound2.resetSession(now = 20_000L)
        assertTrue(reset.paused)
        assertEquals(0L, reset.elapsed)
        assertEquals(0L, reset.focusedAt(reset.elapsed))
    }

    @Test fun flowModeCountsUpAccruesBreakBudgetAndRespectsBootBoundary() {
        val flow = FocusSession(
            id = "f1", label = "Deep Research", profile = Profile.Normal, previous = Profile.Normal,
            target = 720 * MINUTE, work = 720 * MINUTE, rest = 0L,
            started = 0L, boot = 4, anchor = 10_000L,
            mode = FocusMode.Flow, flowBreakRatio = 5,
        )
        assertEquals(FocusPhase.FlowWork, flow.phaseAt(0L))
        val elapsed30 = flow.elapsedAt(10_000L + 30 * MINUTE, 4)
        assertEquals(30 * MINUTE, elapsed30)
        assertEquals(30 * MINUTE, flow.focusedAt(elapsed30))
        // 30m work / ratio 5 = 6m break budget.
        assertEquals(6 * MINUTE, flow.flowBreakBudgetAt(elapsed30))
        // Boot mismatch freezes elapsed at last saved checkpoint.
        assertEquals(0L, flow.elapsedAt(10_000L + 30 * MINUTE, 5))

        // Enter FlowBreak cleanly: target break = 6m, concentrated work remains 30m.
        val flowBreak = flow.startFlowBreakAt(now = 10_000L + 30 * MINUTE, bootNow = 4)!!
        assertEquals(FocusPhase.FlowBreak, flowBreak.phaseAt(flowBreak.elapsed))
        assertEquals(6 * MINUTE, flowBreak.phaseRemaining(flowBreak.elapsed))
        assertEquals(30 * MINUTE, flowBreak.focusedAt(flowBreak.elapsed + 3 * MINUTE))
    }

    @Test fun customLabelsAndPresetsJsonHandleCorruptionGracefully() {
        val labels = listOf(FocusLabel("l1", "Kotlin", 0xFF34D399L), FocusLabel("l2", "Study", 0xFF818CF8L))
        val rawLabels = encodeFocusLabels(labels)
        val decodedLabels = decodeFocusLabels(rawLabels)
        assertFalse(decodedLabels.corrupt)
        assertEquals(labels, decodedLabels.value)
        assertTrue(decodeFocusLabels("{bad").corrupt)

        val presets = listOf(FocusPreset("pr1", "Sprint 40/10", FocusMode.Pomodoro, Profile.Coding, 80, 40, 10, 20, 2, 5))
        val rawPresets = encodeFocusPresets(presets)
        val decodedPresets = decodeFocusPresets(rawPresets)
        assertFalse(decodedPresets.corrupt)
        assertEquals(presets, decodedPresets.value)
        assertTrue(decodeFocusPresets("bad").corrupt)
    }
}

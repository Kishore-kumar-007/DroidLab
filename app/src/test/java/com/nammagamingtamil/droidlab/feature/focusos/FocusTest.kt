package com.nammagamingtamil.droidlab.feature.focusos

import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.notiflow.capture.launchWithFallback
import com.nammagamingtamil.droidlab.feature.notiflow.domain.Rule
import java.time.LocalDate
import java.time.ZoneId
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

    @Test fun launchTriesFallbackOnlyIfOriginalIsMissingOrThrows() {
        val calls = mutableListOf<String>()
        assertTrue(launchWithFallback({ calls += "original" }, { calls += "fallback" }))
        assertEquals(listOf("original"), calls)
        assertTrue(launchWithFallback({ throw IllegalStateException() }, { calls += "fallback" }))
        assertEquals(listOf("original", "fallback"), calls)
        assertFalse(launchWithFallback(null) { throw IllegalStateException() })
    }
}

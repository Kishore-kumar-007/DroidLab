package com.nammagamingtamil.droidlab.feature.notiflow

import com.nammagamingtamil.droidlab.feature.notiflow.capture.ConsumedIntentTracker
import com.nammagamingtamil.droidlab.feature.notiflow.capture.PendingExpiryScheduler
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import com.nammagamingtamil.droidlab.feature.notiflow.data.Metric
import com.nammagamingtamil.droidlab.feature.notiflow.data.Summary
import com.nammagamingtamil.droidlab.feature.notiflow.data.summarize
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NotiFlowTest {
    private val message = Notice("example.app", "Hello Alex", "Class starts soon", "Course", "msg")
    private val title = Condition(Field.Title, Operator.StartsWith, "HELLO")
    private val body = Condition(Field.Body, Operator.EndsWith, "tomorrow")
    private val dismiss = Rule(name = "Noise", action = Action.Dismiss, conditions = listOf(title))
    private val noon = LocalTime.NOON

    @Test fun combinesCaseInsensitiveConditions() {
        val rule = dismiss.copy(conditions = listOf(title, body))
        assertFalse(matches(rule, message, noon))
        assertTrue(matches(rule.copy(any = true), message, noon))
    }

    @Test fun allowOverridesOrderButDisabledAllowDoesNot() {
        val allow = dismiss.copy(name = "Keep", action = Action.Allow)
        assertEquals(allow, evaluate(message, listOf(dismiss, allow), noon).rule)
        assertEquals(dismiss, evaluate(message, listOf(dismiss, allow.copy(enabled = false)), noon).rule)
    }

    @Test fun rangeCrossesMidnightWithExclusiveEnd() {
        val rule = dismiss.copy(start = 22 * 60, end = 6 * 60)
        assertTrue(matches(rule, message, LocalTime.of(23, 0)))
        assertTrue(matches(rule, message, LocalTime.of(5, 59)))
        assertFalse(matches(rule, message, LocalTime.of(6, 0)))
    }

    @Test fun criticalAndSensitiveNotificationsAreProtectedAndRedacted() {
        assertTrue(evaluate(message.copy(critical = true), listOf(dismiss), noon).protected)
        val code = message.copy(body = "Your verification code is 824 135")
        assertTrue(evaluate(code, listOf(dismiss), noon).protected)
        assertFalse(redact(code.body).contains("824"))
    }

    @Test fun defaultClassificationUsesMetadataAndText() {
        assertEquals(Category.Work, classify(message))
        assertEquals(Category.Media, classify(message.copy(channel = "Downloads")))
        assertEquals(Category.Unknown, classify(Notice("example.app")))
    }

    @Test fun duplicatesUpdatesImportsAndSnoozeReturnsCannotTriggerAnotherAction() {
        assertFalse(isNewDelivery(true, false, false))
        assertFalse(isNewDelivery(false, true, false))
        assertFalse(isNewDelivery(false, false, true))
        assertTrue(isNewDelivery(false, false, false))
    }

    @Test fun lateCallbackDoesNotResurrectRemovedDelivery() {
        assertTrue(isStaleReplay(10, 10, false, false, false))
        assertFalse(isStaleReplay(10, 11, false, false, false))
        assertFalse(isStaleReplay(10, 10, false, false, true))
    }

    @Test fun retentionAndRateHandleUnlimitedAndEmptyHistory() {
        assertEquals(1_000L, retentionCutoff(7 * DAY + 1_000L, 7))
        assertNull(retentionCutoff(0, 0))
        assertEquals(0, filteredPercent(0, 0))
        assertEquals(25, filteredPercent(1, 4))
    }

    @Test fun insightsCountOnlyConfirmedAutomaticFiltering() {
        val confirmed = Metric(0, Category.Priority, true, 1, "Rule")
        assertEquals(Summary(4, 1, 1), summarize(listOf(
            confirmed,
            confirmed.copy(category = Category.Personal, filteredByRule = false),
            confirmed.copy(category = Category.Unknown, filteredByRule = false),
            confirmed.copy(category = Category.Unknown, filteredByRule = false),
        )))
        assertEquals(Summary(0, 0, 0), summarize(emptyList()))
    }

    @Test fun simulationReturnsDecisionsWithoutExecutingActions() {
        val result = preview(dismiss, listOf(message to noon, Notice("other.app") to noon))
        assertEquals(listOf(0), result)
    }

    @Test fun pendingIntentTrackerHidesConsumedIntentUntilUpdated() {
        val tracker = ConsumedIntentTracker<Any>()
        val first = Any()
        val updated = Any()
        assertFalse(tracker.isConsumed("k1", first))
        tracker.markConsumed("k1", first)
        assertTrue(tracker.isConsumed("k1", first))
        assertFalse(tracker.isConsumed("k1", updated))
        tracker.clearIfChanged("k1", updated)
        assertFalse(tracker.isConsumed("k1", first))
    }

    @Test fun pendingExpirySchedulerRunsFollowUpPassForOverlappingRequests() = runBlocking {
        var runs = 0
        val scheduler = PendingExpiryScheduler(delayMillis = 15L) { waitMs, block ->
            launch {
                delay(waitMs)
                block()
            }
        }
        scheduler.request { runs++ }
        scheduler.request { runs++ }
        delay(60L)
        assertEquals(2, runs)
        scheduler.cancel()
    }
}

package com.nammagamingtamil.droidlab.feature.notiflow.capture

enum class OpenOutcome { OpenedNotification, OpenedApp, OpenedAppFallback, Unavailable }

internal fun launchWithFallback(
    original: (() -> Unit)?,
    fallback: () -> Unit,
    onOriginalFailed: () -> Unit = {},
): OpenOutcome {
    if (original != null) {
        if (runCatching(original).isSuccess) return OpenOutcome.OpenedNotification
        onOriginalFailed()
        return if (runCatching(fallback).isSuccess) OpenOutcome.OpenedAppFallback else OpenOutcome.Unavailable
    }
    return if (runCatching(fallback).isSuccess) OpenOutcome.OpenedApp else OpenOutcome.Unavailable
}

internal class ConsumedIntentTracker<T : Any> {
    private val consumed = mutableMapOf<String, T>()

    fun markConsumed(key: String, intent: T) {
        consumed[key] = intent
    }

    fun isConsumed(key: String, intent: T?): Boolean =
        intent != null && consumed[key] === intent

    fun clearIfChanged(key: String, intent: T?) {
        val previous = consumed[key] ?: return
        if (previous !== intent) consumed.remove(key)
    }

    fun remove(key: String) {
        consumed.remove(key)
    }

    fun clear() {
        consumed.clear()
    }
}

internal class PendingExpiryScheduler(
    private val delayMillis: Long = 21_000L,
    private val scheduleDelay: (Long, suspend () -> Unit) -> kotlinx.coroutines.Job,
) {
    private var job: kotlinx.coroutines.Job? = null
    private var queued = false

    fun request(onExpire: suspend () -> Unit) {
        if (job?.isActive == true) {
            queued = true
            return
        }
        launch(onExpire)
    }

    private fun launch(onExpire: suspend () -> Unit) {
        queued = false
        job = scheduleDelay(delayMillis) {
            onExpire()
            if (queued) launch(onExpire)
        }
    }

    fun cancel() {
        queued = false
        job?.cancel()
        job = null
    }
}

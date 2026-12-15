package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class AudioSessionJobsTest {
    @Test fun screenReplacementDoesNotCancelServiceJobOrPermitSecondConnection() = runBlocking {
        val owner = AudioSessionJobs()
        val opened = CompletableDeferred<Unit>()
        assertTrue(owner.start(this) { opened.complete(Unit); awaitCancellation() })
        opened.await()
        val screen = launch { awaitCancellation() }
        screen.cancelAndJoin()
        assertFalse(owner.start(this) { error("duplicate Bluetooth connection") })
        owner.stop()
    }

    @Test fun disconnectCancelsReconnectAndReplacementAwaitsOldCleanup() = runBlocking {
        val owner = AudioSessionJobs()
        val reconnecting = CompletableDeferred<Unit>()
        var ended = false
        assertTrue(owner.start(this) {
            try {
                reconnecting.complete(Unit)
                awaitCancellation()
            } finally {
                ended = true
            }
        })
        reconnecting.await()
        owner.stop()
        assertTrue(owner.start(this) { assertTrue(ended) })
        yield()
    }

    @Test fun staleOwnerStopDoesNotCancelNewerSessionAndReleaseAllowsImmediateReconnect() = runBlocking {
        val jobs = AudioSessionJobs()
        val firstOwner = Any()
        val secondOwner = Any()
        val cleanupFinished = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val releaseReady = CompletableDeferred<Unit>()

        assertTrue(jobs.start(this, firstOwner) {
            jobs.release(firstOwner)
            releaseReady.complete(Unit)
            delay(30)
            cleanupFinished.complete(Unit)
        })
        releaseReady.await()
        assertTrue(jobs.start(this, secondOwner) {
            assertTrue(cleanupFinished.isCompleted)
            secondStarted.complete(Unit)
            awaitCancellation()
        })
        jobs.stop(firstOwner)
        secondStarted.await()
        jobs.stop(secondOwner)
    }
}

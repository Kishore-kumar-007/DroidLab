package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Accessed on the main thread. A replacement waits for the previous socket's cleanup. */
internal class AudioSessionJobs {
    private var job: Job? = null

    fun start(scope: CoroutineScope, work: suspend () -> Unit): Boolean {
        if (job?.isActive == true) return false
        val previous = job
        job = scope.launch {
            previous?.join()
            work()
        }
        return true
    }

    fun stop() {
        job?.cancel()
    }
}

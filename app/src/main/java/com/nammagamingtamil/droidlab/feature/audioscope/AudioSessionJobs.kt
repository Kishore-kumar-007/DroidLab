package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Accessed on the main thread. A replacement waits for the previous socket's cleanup. */
internal class AudioSessionJobs {
    private var activeJob: Job? = null
    private var cleanupJob: Job? = null
    private var currentOwner: Any? = null

    fun start(scope: CoroutineScope, owner: Any = Any(), work: suspend () -> Unit): Boolean {
        if (activeJob?.isActive == true) return false
        val previous = cleanupJob ?: activeJob
        currentOwner = owner
        val launched = scope.launch(start = CoroutineStart.LAZY) {
            previous?.join()
            work()
        }
        activeJob = launched
        cleanupJob = launched
        launched.start()
        return true
    }

    fun release(owner: Any) {
        if (currentOwner === owner) {
            activeJob = null
        }
    }

    fun stop(owner: Any? = null) {
        if (owner != null && currentOwner !== owner) return
        activeJob?.cancel()
        cleanupJob?.cancel()
    }
}
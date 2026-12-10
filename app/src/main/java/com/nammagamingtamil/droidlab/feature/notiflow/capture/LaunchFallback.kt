package com.nammagamingtamil.droidlab.feature.notiflow.capture

internal fun launchWithFallback(original: (() -> Unit)?, fallback: () -> Unit): Boolean {
    if (original != null && runCatching(original).isSuccess) return true
    return runCatching(fallback).isSuccess
}

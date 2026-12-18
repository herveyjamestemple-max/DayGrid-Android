package com.daygrid.app.ui.assistant

/**
 * Monotonic request gate: only the newest request may persist a reply or
 * update UI state. Cancelling invalidates everything in flight, so an older
 * request can never overwrite a newer one's state or save a duplicate reply.
 */
internal class RequestGate {
    private var current = 0L

    @Synchronized
    fun begin(): Long = ++current

    @Synchronized
    fun cancel() {
        current++
    }

    @Synchronized
    fun isCurrent(id: Long): Boolean = id == current
}

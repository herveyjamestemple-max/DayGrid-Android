package com.daygrid.app.ui.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** At-most-once guard used to prevent duplicate assistant replies. */
class RequestGateTest {

    @Test
    fun onlyTheNewestRequestIsCurrent() {
        val gate = RequestGate()
        val first = gate.begin()
        val second = gate.begin()
        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }

    @Test
    fun cancel_invalidatesInFlightRequests() {
        val gate = RequestGate()
        val id = gate.begin()
        assertTrue(gate.isCurrent(id))
        gate.cancel()
        assertFalse(gate.isCurrent(id))
    }

    @Test
    fun staleCompletion_isNeverCurrent() {
        val gate = RequestGate()
        val stale = gate.begin()
        gate.begin() // a newer request supersedes it
        // A late completion from the stale request must be dropped.
        assertFalse(gate.isCurrent(stale))
    }
}

package com.passlify.gate.domain

/**
 * A monotonic millisecond source for dedup and cooldown timing.
 *
 * Deliberately **not** wall-clock: `System.currentTimeMillis()` jumps when the device
 * syncs NTP or an operator changes the time, which would either wedge the cooldown for
 * hours or collapse the dedup window. Android backs this with `SystemClock.elapsedRealtime()`.
 *
 * (Wall-clock time still matters elsewhere — `scannedAt` on a queued scan is a real
 * instant, and the server is told our offset. That's a different concern; see
 * `GATE_APP_SPEC.md` §7.5.)
 */
fun interface MonotonicClock {
    fun elapsedMs(): Long
}

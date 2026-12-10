package com.passlify.gate.domain

import java.time.Instant

/**
 * Records that this device admitted someone.
 *
 * Two jobs, and the order matters: it makes the local manifest reflect the admission (so a
 * second scan of the same badge is refused even with no network), and it is where the
 * durable scan queue is written in P3.
 *
 * **Must complete before a provisional verdict is shown** (constitution, Principle III) — an
 * admission that exists only in a UI animation is an admission that never happened.
 *
 * P2/P3 back this with Room. Until then the demo implementation keeps it in memory.
 */
fun interface ScanRecorder {
    fun recordAdmission(ticketId: String, gate: String?, at: Instant)

    /**
     * The **server** confirmed this admission (an online `ALLOWED`). Nothing to queue — the
     * server already holds it — but the local manifest must learn it, or a later offline scan
     * of the same badge would admit it again. Default no-op for recorders with no manifest.
     */
    fun recordConfirmed(ticketId: String, gate: String?, at: Instant) {}
}

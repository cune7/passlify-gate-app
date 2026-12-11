package com.passlify.gate.domain

import java.time.Instant

/**
 * Records that this device admitted someone.
 *
 * Two jobs, and the order matters: it makes the local manifest reflect the admission (so a
 * second scan of the same badge is refused even with no network), and it **durably queues** the
 * scan for `POST /scan/batch` (DEP-027) — which is why it receives the raw QR token and the
 * `clientScanId` the batch is idempotent on.
 *
 * **Must complete before a provisional verdict is shown** (constitution, Principle III) — an
 * admission that exists only in a UI animation is an admission that never happened. If it throws,
 * the scan is `Failed`, never green.
 */
fun interface ScanRecorder {
    fun recordAdmission(admission: Admission)

    /**
     * The **server** confirmed this admission (an online `ALLOWED`). Nothing to queue — the
     * server already holds it — but the local manifest must learn it, or a later offline scan
     * of the same badge would admit it again. Default no-op for recorders with no manifest.
     */
    fun recordConfirmed(ticketId: String, gate: String?, at: Instant) {}
}

/** One offline admission, as the sync queue needs it. */
data class Admission(
    /** The `clientScanId` — a UUID, the batch's idempotency key. The scan log row shares it. */
    val scanId: String,
    val ticketId: String,
    /** Sent verbatim to `/scan/batch`; the server verifies the signature the device can't. */
    val qrToken: String,
    val gate: String?,
    val at: Instant,
)

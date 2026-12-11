package com.passlify.gate.domain

import java.time.Instant

/**
 * What the operator is shown. Three states, deliberately, from day one
 * (`GATE_APP_SPEC.md` §6) — retrofitting a third verdict through every screen,
 * sound and animation later is miserable.
 *
 * [AllowedProvisional] is **client-only**. It never appears in the API contract:
 * the server only ever answers ALLOWED or DENIED.
 */
sealed interface Verdict {

    val ticket: ScannedTicket?

    /** Server-confirmed. The ticket is locked USED. Final. */
    data class Allowed(override val ticket: ScannedTicket) : Verdict

    /**
     * Decided locally against the manifest. Admitted, pending sync.
     *
     * [verified] is `false` when the manifest carried no `tokenHash` for this ticket (an older
     * backend): the ticket is on the list, but whether this QR is its genuine current code could not
     * be checked offline (SEC-G-01). The UI says so.
     */
    data class AllowedProvisional(override val ticket: ScannedTicket, val verified: Boolean = true) : Verdict

    /** Refused — locally or by the server. */
    data class Denied(
        val reason: DenyReason,
        override val ticket: ScannedTicket? = null,
    ) : Verdict

    val isAdmitted: Boolean
        get() = this is Allowed || this is AllowedProvisional
}

/**
 * What we know about the scanned ticket, for display. Every field is nullable because
 * how much we know depends on how far the scan got: a QR that isn't a token at all
 * yields nothing, a locally-resolved one yields what the manifest holds, and a server
 * round-trip yields the most.
 */
data class ScannedTicket(
    val ticketId: String? = null,
    val serialSuffix: String? = null,
    val ticketTypeName: String? = null,
    val attendeeName: String? = null,
    /** On ALREADY_USED: when the holder actually got in. */
    val firstUsedAt: Instant? = null,
    /** On ALREADY_USED: which door they came through (backend DEP-030). */
    val firstGate: String? = null,
)

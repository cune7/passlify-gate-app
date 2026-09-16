package com.passlify.gate.domain

import java.time.Instant

/**
 * The event's downloaded ticket set — the offline allowlist that replaces both the
 * signature check and the database lookup (`GATE_APP_SPEC.md` §5).
 *
 * Implementations key on the **salted hash** of the ticket id, never the id itself, so a
 * lost device leaks nothing forgeable. Hashing is the implementation's business; callers
 * pass a plain ticket id and the implementation hashes it before looking up.
 *
 * P2 backs this with Room. Until then [Unavailable] stands in and every lookup misses.
 */
fun interface TicketManifest {

    /** `null` when this ticket isn't in the manifest, or no manifest is loaded. */
    fun lookup(ticketId: String): ManifestEntry?

    companion object {
        /** No manifest downloaded — the app is in DEGRADED mode and must go to the server. */
        val Unavailable = TicketManifest { null }
    }
}

/** One ticket, as the manifest knows it. */
data class ManifestEntry(
    val ticketTypeId: String,
    val ticketTypeName: String,
    val status: TicketStatus,
    /**
     * Carried for **every** ticket type, not only personalized ones — the manifest doubles
     * as the attendee roster (`GATE_APP_SPEC.md` §5.4). Null only when the ticket genuinely
     * has no name attached.
     */
    val attendeeName: String?,
    val serialSuffix: String?,
    /** Entry-validity window from the ticket type; null means "inherit the event's". */
    val validFrom: Instant? = null,
    val validUntil: Instant? = null,
    /** Set by the server when this ticket was already used before we downloaded. */
    val serverUsedAt: Instant? = null,
    /** Set by *this device* when it admitted the holder. */
    val localUsedAt: Instant? = null,
    val localUsedGate: String? = null,
) {
    /** The moment this ticket was admitted, from whichever source knows. */
    val usedAt: Instant? get() = serverUsedAt ?: localUsedAt

    val isUsed: Boolean get() = status == TicketStatus.USED || usedAt != null
}

/** Mirrors the backend's `TicketStatus`. */
enum class TicketStatus { VALID, USED, VOID }

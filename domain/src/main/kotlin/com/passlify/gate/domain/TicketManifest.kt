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
interface TicketManifest {

    /** `null` when this ticket isn't in the manifest, or no manifest is loaded. */
    fun lookup(ticketId: String): ManifestEntry?

    /**
     * Every entry, for the roster ([Roster]).
     *
     * The manifest doubles as the attendee list — "who's arrived, who hasn't" — so the roster
     * needs no second data source and no extra endpoint, and works identically online and off.
     */
    fun all(): List<ManifestEntry>

    /**
     * SEC-G-01: the hash a manifest entry's [ManifestEntry.tokenHash] must equal for [rawQr] to be the
     * ticket's current genuine token ([TokenHasher]). `null` when no salt is loaded.
     */
    fun tokenHash(rawQr: String): String? = null

    companion object {
        /** No manifest downloaded — the app is in DEGRADED mode and must go to the server. */
        val Unavailable = object : TicketManifest {
            override fun lookup(ticketId: String): ManifestEntry? = null
            override fun all(): List<ManifestEntry> = emptyList()
        }
    }
}

/** One ticket, as the manifest knows it. */
data class ManifestEntry(
    /**
     * Opaque stable key for this entry — the **salted hash** in the real manifest, so nothing
     * here is a raw ticket id. Used for list keys and nothing else; never rendered.
     */
    val id: String,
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
    /** The door that server-side admission happened at (the manifest's `firstUsedGate`, DEP-030). */
    val serverUsedGate: String? = null,
    /** Set by *this device* when it admitted the holder. */
    val localUsedAt: Instant? = null,
    val localUsedGate: String? = null,
    /**
     * SEC-G-01: `hex(SHA-256(salt + ":" + currentQrToken))` ([TokenHasher]). `null` when the backend
     * did not send one — offline admission then still works but is flagged *unverified*.
     */
    val tokenHash: String? = null,
) {
    /** The moment this ticket was admitted, from whichever source knows. */
    val usedAt: Instant? get() = serverUsedAt ?: localUsedAt

    /** The door that goes with [usedAt] — from the same source, so time and gate never disagree. */
    val usedGate: String? get() = if (serverUsedAt != null) serverUsedGate else localUsedGate

    val isUsed: Boolean get() = status == TicketStatus.USED || usedAt != null
}

/** Mirrors the backend's `TicketStatus`. */
enum class TicketStatus { VALID, USED, VOID }

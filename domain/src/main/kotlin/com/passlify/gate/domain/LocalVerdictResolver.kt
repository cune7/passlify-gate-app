package com.passlify.gate.domain

import java.time.Instant

/**
 * Decides a scan without the network, where it can.
 *
 * Two of these checks are worth running **even when online**, before any request:
 * a QR that isn't a Passlify token, and a token for a different event. Those are the
 * two mistakes operators actually make (scanning a poster; scanning last month's
 * festival ticket), and answering them in 5ms instead of 500ms keeps the queue moving.
 *
 * Everything else needs either the manifest or the server — see [LocalDecision.NeedsServer].
 */
class LocalVerdictResolver(
    private val decoder: QrTokenDecoder,
    private val manifest: TicketManifest,
) {

    /**
     * **Online** scans: only the two checks the token alone settles. Everything past them —
     * void, used, validity, membership — is the server's call, because online wins. The
     * manifest is consulted only if the server turns out to be unreachable.
     */
    fun preCheck(scanned: String?, activeEventId: String): LocalDecision {
        val token = decoder.decode(scanned)
            ?: return LocalDecision.Decided(Verdict.Denied(DenyReason.NOT_A_TICKET))

        if (!token.eventId.equals(activeEventId, ignoreCase = true)) {
            val identity = ScannedTicket(ticketId = token.ticketId, serialSuffix = token.serialSuffix)
            return LocalDecision.Decided(Verdict.Denied(DenyReason.WRONG_EVENT, identity))
        }
        return LocalDecision.NeedsServer(token)
    }

    fun resolve(
        scanned: String?,
        activeEventId: String,
        now: Instant,
        eventValidFrom: Instant? = null,
        eventValidUntil: Instant? = null,
    ): LocalDecision {
        // 1. Is it one of ours at all? No network, no manifest needed.
        val token = decoder.decode(scanned)
            ?: return LocalDecision.Decided(Verdict.Denied(DenyReason.NOT_A_TICKET))

        val identity = ScannedTicket(ticketId = token.ticketId, serialSuffix = token.serialSuffix)

        // 2. Right event? Also answerable from the token alone.
        if (!token.eventId.equals(activeEventId, ignoreCase = true)) {
            return LocalDecision.Decided(Verdict.Denied(DenyReason.WRONG_EVENT, identity))
        }

        // 3. Beyond here we need the manifest. Without one we are in DEGRADED mode:
        //    the server is the only authority, and refusing locally would be a lie.
        val entry = manifest.lookup(token.ticketId)
            ?: return LocalDecision.NeedsServer(token)

        val ticket = identity.copy(
            ticketTypeName = entry.ticketTypeName,
            attendeeName = entry.attendeeName,
            serialSuffix = entry.serialSuffix ?: token.serialSuffix,
        )

        // 4. SEC-G-01: is this QR the ticket's current genuine token? A ticket id is not a secret (it
        //    is readable in every QR, PDF link and wallet pass), so membership alone proves nothing.
        //    Without a tokenHash (older backend) we fall through and flag the admission unverified.
        val verified = entry.tokenHash?.let { expected ->
            val actual = manifest.tokenHash(token.raw)
            if (actual == null || !TokenHasher.matches(expected, actual)) {
                // Name and tier stay off a forgery's red screen: only the serial, for the dispute.
                return LocalDecision.Decided(Verdict.Denied(DenyReason.NOT_CURRENT_QR, identity.copy(serialSuffix = entry.serialSuffix ?: token.serialSuffix)))
            }
            true
        } ?: false

        return LocalDecision.Decided(
            when {
                entry.status == TicketStatus.VOID ->
                    Verdict.Denied(DenyReason.VOID, ticket)

                entry.isUsed ->
                    Verdict.Denied(
                        DenyReason.ALREADY_USED,
                        ticket.copy(firstUsedAt = entry.usedAt, firstGate = entry.usedGate),
                    )

                isOutsideValidity(entry, now, eventValidFrom, eventValidUntil) ->
                    Verdict.Denied(DenyReason.OUTSIDE_VALIDITY, ticket)

                else -> Verdict.AllowedProvisional(ticket, verified = verified)
            },
        )
    }

    /**
     * A ticket admits only inside its type's entry-validity window, which falls back to the
     * event's when unset — mirrors the backend's `ScanService.isOutsideValidity` so an
     * offline verdict and an online one agree.
     */
    private fun isOutsideValidity(
        entry: ManifestEntry,
        now: Instant,
        eventValidFrom: Instant?,
        eventValidUntil: Instant?,
    ): Boolean {
        val from = entry.validFrom ?: eventValidFrom
        val until = entry.validUntil ?: eventValidUntil
        return (from != null && now.isBefore(from)) || (until != null && now.isAfter(until))
    }
}

/** The outcome of trying to decide a scan locally. */
sealed interface LocalDecision {

    /** We know the answer without asking anyone. */
    data class Decided(val verdict: Verdict) : LocalDecision

    /**
     * Well-formed, right event — but we have no manifest entry, so only the server can
     * say. The caller decides what to do when the server is also unreachable; it must
     * **not** invent an admit or a refusal.
     */
    data class NeedsServer(val token: QrToken) : LocalDecision
}

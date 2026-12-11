package com.passlify.gate.domain

import java.time.Instant

/**
 * The event an operator is working, as the redeemed gate code (or, in debug, `by-code`) described it.
 *
 * Only the fields a door actually needs. This is not the organizer's event model — there is
 * no revenue here, no ticket-type configuration, no capacity planning. If something on this
 * class isn't shown on the gate-setup or status bar, it shouldn't be here.
 */
data class GateEvent(
    /** The UUID every other endpoint takes. */
    val id: String,
    /** The event's public ULID, when the server sent it. Display only. */
    val publicId: String? = null,
    val name: String,
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
    val venueName: String? = null,
    val city: String? = null,
    val ticketsIssued: Int? = null,
    /** `PUBLISHED`, `DRAFT`, … as the server reported it. */
    val status: String? = null,
    val capacity: Int? = null,
    /** The event's registered gates (`EventGate`), offered as one-tap choices on gate setup. */
    val gates: List<String> = emptyList(),
)

/** Why resolving an event code failed (the debug-only JWT path, `GET /events/by-code`). */
sealed interface EventLookupError {
    /**
     * No such event — **or** one the operator has no permission to scan. The backend returns
     * 404 for both on purpose: a 403 would confirm the event exists and turn the endpoint
     * into an oracle for probing codes. The operator-facing message must not distinguish them
     * either, or the client re-introduces the leak the API carefully avoided.
     */
    data object NotFound : EventLookupError

    /** The pasted access token was rejected or expired. */
    data object Unauthorized : EventLookupError

    /** No connection. Resolving a code is the one thing that genuinely requires one. */
    data object Offline : EventLookupError

    data class Unexpected(val cause: Throwable) : EventLookupError
}

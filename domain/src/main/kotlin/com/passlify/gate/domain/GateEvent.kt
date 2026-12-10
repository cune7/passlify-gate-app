package com.passlify.gate.domain

import java.time.Instant

/**
 * The event an operator is working, as resolved from the code they typed (DEP-032).
 *
 * Only the fields a door actually needs. This is not the organizer's event model — there is
 * no revenue here, no ticket-type configuration, no capacity planning. If something on this
 * class isn't shown on the gate-setup or status bar, it shouldn't be here.
 */
data class GateEvent(
    /** The UUID every other endpoint takes. */
    val id: String,
    /** The ULID the operator typed. */
    val code: EventCode,
    val name: String,
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
    val venueName: String? = null,
    val city: String? = null,
    val ticketsIssued: Int? = null,
    /** The event's registered gates (`EventGate`), offered as one-tap choices on gate setup. */
    val gates: List<String> = emptyList(),
)

/** Why resolving an event code failed. */
sealed interface EventLookupError {
    /**
     * No such event — **or** one the operator has no permission to scan. The backend returns
     * 404 for both on purpose: a 403 would confirm the event exists and turn the endpoint
     * into an oracle for probing codes. The operator-facing message must not distinguish them
     * either, or the client re-introduces the leak the API carefully avoided.
     */
    data object NotFound : EventLookupError

    /** Signed out, or the token expired. */
    data object Unauthorized : EventLookupError

    /** No connection. Resolving a code is the one thing that genuinely requires one. */
    data object Offline : EventLookupError

    data class Unexpected(val cause: Throwable) : EventLookupError
}

package com.passlify.gate.session

import com.passlify.gate.domain.EventCode
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.domain.GateEvent

/**
 * Resolves a typed event code to an event (DEP-032 — `GET /api/v1/events/by-code/{code}`).
 *
 * An interface because the endpoint does not exist yet. P0c swaps [DemoEventResolver] for a
 * Retrofit-backed one and nothing above this line changes.
 */
interface EventResolver {
    suspend fun resolve(code: EventCode): Result<GateEvent>
}

/** Wraps an [EventLookupError] so a failed lookup travels as a typed value, not a raw throwable. */
class EventLookupException(val error: EventLookupError) : Exception(error.toString())

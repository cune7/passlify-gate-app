package com.passlify.gate.demo

import com.passlify.gate.domain.EventCode
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.session.EventLookupException
import com.passlify.gate.session.EventResolver
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/**
 * ⚠️ **GATE-T1 ONLY — replaced in P0c by a Retrofit-backed resolver (DEP-032).**
 *
 * Recognises exactly one code so the flow can be walked end to end with no backend. The
 * artificial delay is not decoration: it makes the loading state real, which is the only way
 * to find out that the button double-fires or the spinner never clears.
 */
@Singleton
class DemoEventResolver @Inject constructor() : EventResolver {

    override suspend fun resolve(code: EventCode): Result<GateEvent> {
        delay(450)

        if (code.value != DEMO_CODE) {
            // Deliberately NotFound, not Forbidden — mirroring the real endpoint, which
            // answers 404 for "no such event" and "you can't scan it" alike so the API can't
            // be used to probe which codes exist.
            return Result.failure(EventLookupException(EventLookupError.NotFound))
        }

        return Result.success(
            GateEvent(
                id = DemoTicketManifest.DEMO_EVENT_ID,
                code = code,
                name = "Belgrade Demo Fest",
                startsAt = Instant.parse("2026-09-18T17:00:00Z"),
                endsAt = Instant.parse("2026-09-18T23:59:00Z"),
                venueName = "Kalemegdan",
                city = "Beograd",
                ticketsIssued = 5,
            ),
        )
    }

    companion object {
        /** A real 26-character Crockford ULID, shown on the code screen in debug builds. */
        const val DEMO_CODE = "7HQZ3K9M2XR4TB8VNW6PDJ0YAC"
    }
}

package com.passlify.gate.demo

import com.passlify.gate.domain.EventCode
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.session.EventLookupException
import com.passlify.gate.session.EventResolver
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/**
 * ⚠️ **DEMO ONLY — replaced in P0c by a Retrofit-backed resolver (DEP-032).**
 *
 * Recognises exactly one code — the showcase event's real `publicId` — so the flow can be
 * walked end to end with no backend. The artificial delay makes the loading state real, which
 * is the only way to find out that the button double-fires or the spinner never clears.
 */
@Singleton
class DemoEventResolver @Inject constructor(
    private val world: DemoWorld,
) : EventResolver {

    override suspend fun resolve(code: EventCode): Result<GateEvent> {
        delay(450)

        if (code.value != DEMO_CODE) {
            // Deliberately NotFound, not Forbidden — mirroring the real endpoint, which answers
            // 404 for "no such event" and "you can't scan it" alike so it can't be used as an
            // oracle for which codes exist.
            return Result.failure(EventLookupException(EventLookupError.NotFound))
        }
        return Result.success(event(code))
    }

    fun event(code: EventCode = EventCode.parseOrNull(DEMO_CODE)!!): GateEvent {
        val d = world.data
        return GateEvent(
            id = DemoDataset.EVENT_ID,
            code = code,
            name = DemoDataset.EVENT_NAME,
            startsAt = d.startsAt,
            endsAt = d.endsAt,
            venueName = DemoDataset.VENUE,
            city = DemoDataset.CITY,
            ticketsIssued = d.entries.size,
            gates = DemoDataset.GATES,
        )
    }

    companion object {
        /** "Neon noć — Mira Vale live" — the showcase event's `publicId` in the local database. */
        const val DEMO_CODE = "01M8Y4XFQ9B1QT9HCZ0YJJF9MY"
    }
}

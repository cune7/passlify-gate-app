package com.passlify.gate.domain

import java.time.Duration
import java.time.Instant

/**
 * The 7-day backstop purge (`GATE_APP_SPEC.md` §8): an event abandoned without "Close event" must not
 * keep its guest list on the phone forever.
 *
 * "Abandoned" = [BACKSTOP] has passed since the **latest** of: the gate window's end (the device
 * token's `expiresAt`), the event's end, and the last write to the event database. An event still in
 * use — or one whose gate window is still open — is never purged, however old the code.
 */
object EventRetention {

    val BACKSTOP: Duration = Duration.ofDays(7)

    fun isAbandoned(expiresAt: Instant?, eventEndsAt: Instant?, lastActivity: Instant?, now: Instant): Boolean {
        val reference = listOfNotNull(expiresAt, eventEndsAt, lastActivity).maxOrNull() ?: return false
        return now.isAfter(reference.plus(BACKSTOP))
    }
}

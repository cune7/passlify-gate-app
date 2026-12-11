package com.passlify.gate.live

import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * How far this phone's clock is from the server's, measured from the `Date` header of every
 * response (§7.5). Sent with each batch so the server can order offline scans by real time instead
 * of trusting — or rejecting — a phone whose clock is wrong.
 */
@Singleton
class ServerClock @Inject constructor() {
    /** Device clock minus server clock. 0 until the first response. */
    @Volatile
    var offsetMs: Long = 0
        private set

    fun observe(serverDate: Instant?) {
        if (serverDate == null) return
        // The header has one-second resolution; anything under that is noise, not skew.
        val diff = System.currentTimeMillis() - serverDate.toEpochMilli()
        offsetMs = if (kotlin.math.abs(diff) < RESOLUTION_MS) 0 else diff
    }

    private companion object {
        const val RESOLUTION_MS = 1_000L
    }
}

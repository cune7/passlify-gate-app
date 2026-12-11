package com.passlify.gate.scan

import com.passlify.gate.domain.QrToken
import com.passlify.gate.domain.Verdict

/**
 * `POST /api/v1/scan` — the authority whenever it can be reached. **Online wins.**
 *
 * The answer is either a verdict (HTTP 200, ALLOWED **or** DENIED — a denial is a verdict, not an
 * error) or [ServerAnswer.Unreachable] (any non-200, timeout or no route), which sends the scan to
 * the offline fallback. The one exception is [ServerAnswer.AccessLost]: the server refused this
 * *device* (a 401 — code revoked, gate closed), and the session blocks scanning altogether.
 */
interface ScanServer {
    suspend fun scan(token: QrToken, eventId: String, gate: String?): ServerAnswer
}

sealed interface ServerAnswer {
    data class Answered(val verdict: Verdict) : ServerAnswer
    data object Unreachable : ServerAnswer

    /** Not a verdict about the ticket: this device may no longer scan. Show nothing for the scan. */
    data object AccessLost : ServerAnswer
}

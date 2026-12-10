package com.passlify.gate.scan

import com.passlify.gate.domain.QrToken
import com.passlify.gate.domain.Verdict

/**
 * `POST /api/v1/scan` — the authority whenever it can be reached. **Online wins.**
 *
 * The answer is either a verdict (HTTP 200, ALLOWED **or** DENIED — a denial is a verdict, not an
 * error) or [ServerAnswer.Unreachable] (any non-200, timeout or no route), which sends the scan to
 * the offline fallback. There is deliberately no third case.
 */
interface ScanServer {
    suspend fun scan(token: QrToken, eventId: String, gate: String?): ServerAnswer
}

sealed interface ServerAnswer {
    data class Answered(val verdict: Verdict) : ServerAnswer
    data object Unreachable : ServerAnswer
}

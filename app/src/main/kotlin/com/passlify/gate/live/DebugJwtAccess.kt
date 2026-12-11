package com.passlify.gate.live

import com.passlify.gate.BuildConfig
import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.EventMapper
import com.passlify.gate.domain.EventCode
import com.passlify.gate.domain.EventLookupError
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateGrant
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ⚠️ **DEBUG BUILDS ONLY — a fallback for testing with an organizer account instead of a gate code.**
 *
 * Opens an event with a pasted Keycloak access token for an organizer (the scan endpoints accept a
 * JWT today) and the event's public code (`GET /events/by-code/{code}`), so manifest download,
 * online scan and batch sync can be exercised end to end against a local backend. The token is
 * held like a device token (encrypted, wiped on close) and sent as `Authorization: Bearer`.
 *
 * Refuses to do anything in a release build, and the UI that calls it only exists in debug.
 */
@Singleton
class DebugJwtAccess @Inject constructor(private val clients: GateApiFactory) {

    suspend fun open(jwt: String, rawEventCode: String): Result<GateGrant> {
        check(BuildConfig.DEBUG) { "JWT access is debug-only" }
        val token = jwt.trim().removePrefix("Bearer ").trim()
        val code = EventCode.parseOrNull(rawEventCode) ?: return Result.failure(LookupFailed(EventLookupError.NotFound))
        val credential = GateCredential.DebugJwt(token)
        return when (val r = clients.withCredential(credential).eventByCode(code.value)) {
            is ApiResult.Ok -> EventMapper.toEvent(r.value)
                ?.let { Result.success(GateGrant(event = it, gateLabel = null, expiresAt = null, credential = credential)) }
                ?: Result.failure(LookupFailed(EventLookupError.NotFound))
            is ApiResult.HttpError -> Result.failure(
                LookupFailed(if (r.status == 401 || r.status == 403) EventLookupError.Unauthorized else EventLookupError.NotFound),
            )
            is ApiResult.NetworkError -> Result.failure(LookupFailed(EventLookupError.Offline))
            is ApiResult.DecodeError -> Result.failure(LookupFailed(EventLookupError.Unexpected(IOException("unreadable", r.cause))))
        }
    }

    class LookupFailed(val error: EventLookupError) : Exception(error.toString())
}

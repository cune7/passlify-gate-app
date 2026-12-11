package com.passlify.gate.live

import android.util.Log
import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.EventMapper
import com.passlify.gate.api.GateErrors
import com.passlify.gate.api.dto.GateRedeemRequestDto
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.RedeemException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * `POST /gate/redeem` and `POST /gate/close` (gate-codes contract, 2026-12-11).
 *
 * ⚠️ Built against the agreed contract; **the backend has not implemented these yet.** Until it
 * does, a redeem against the local backend comes back as an unexpected error (the path doesn't
 * exist), and debug builds use the JWT path in Server settings instead.
 */
@Singleton
class LiveGateAccess @Inject constructor(
    private val clients: GateApiFactory,
    private val identity: DeviceIdentity,
) : GateAccess {

    override suspend fun redeem(code: GateCode): Result<GateGrant> {
        val api = clients.anonymous()
        val r = api.redeem(
            GateRedeemRequestDto(
                code = code.value,
                deviceId = identity.deviceId,
                deviceName = identity.deviceName,
                appVersion = identity.appVersion,
            ),
        )
        val error: RedeemError = when (r) {
            is ApiResult.Ok -> return EventMapper.toGrant(r.value)?.let { Result.success(it) }
                ?: Result.failure(RedeemException(RedeemError.Unexpected(200, "MALFORMED_GRANT")))
            is ApiResult.HttpError -> GateErrors.redeemError(r.status, r.problem)
            is ApiResult.NetworkError -> RedeemError.Offline
            is ApiResult.DecodeError -> RedeemError.Unexpected(200, "UNREADABLE")
        }
        return Result.failure(RedeemException(error))
    }

    override suspend fun close(credential: GateCredential?) {
        if (credential !is GateCredential.DeviceToken) return
        val r = clients.withCredential(credential).close()
        if (r !is ApiResult.Ok) Log.w(TAG, "gate/close did not reach the server: $r — local data is wiped regardless")
    }

    private companion object {
        const val TAG = "LiveGateAccess"
    }
}

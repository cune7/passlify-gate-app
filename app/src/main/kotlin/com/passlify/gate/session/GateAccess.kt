package com.passlify.gate.session

import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.domain.RedeemError

/**
 * Getting a device onto a gate, and off it again (the gate-codes contract, 2026-12-11).
 *
 * There is no sign-in: staff type or scan a gate code, the first redeem binds the code to this
 * phone, and the device token it returns is the only credential the app ever holds.
 */
interface GateAccess {
    /** `POST /gate/redeem`. A failure is always one of the contract's [RedeemError]s. */
    suspend fun redeem(code: GateCode): Result<GateGrant>

    /**
     * `POST /gate/close` — best effort. The token is revoked server-side and the code stays used.
     * Local data is wiped whether or not this reaches the server.
     */
    suspend fun close(credential: GateCredential?)
}

/** Carries a [RedeemError] through `Result` as a typed value, not a raw throwable. */
class RedeemException(val error: RedeemError) : Exception(error.toString())

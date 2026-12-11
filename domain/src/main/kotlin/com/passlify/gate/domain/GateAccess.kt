package com.passlify.gate.domain

import java.time.Instant

/**
 * Everything a successful `POST /gate/redeem` hands the device: the event it may scan, the door
 * label the organizer attached to the code, and when the device token stops working (the end of
 * the event's gate window).
 */
data class GateGrant(
    val event: GateEvent,
    val gateLabel: String?,
    val expiresAt: Instant?,
    val credential: GateCredential,
    /** The redeemed code's id — admin's per-code audit key. */
    val codeId: String? = null,
)

/** How the device authenticates. The gate token is the product; the JWT exists only in debug. */
sealed interface GateCredential {
    /** `X-Passlify-Gate-Token: pgd_…`, scoped to one event. */
    data class DeviceToken(val token: String) : GateCredential {
        override fun toString() = "DeviceToken(pgd_…)"
    }

    /** ⚠️ Debug builds only: a pasted Keycloak access token, used until `/gate/redeem` exists. */
    data class DebugJwt(val token: String) : GateCredential {
        override fun toString() = "DebugJwt(…)"
    }

    /** The in-memory demo night; no network at all. */
    data object Demo : GateCredential
}

/**
 * Why a code could not be redeemed. One case per contract error code, plus the transport cases.
 * Each one gets its own operator copy — "already used" and "revoked" call for different phone
 * calls to the organizer.
 */
sealed interface RedeemError {
    /** `CODE_INVALID` (404) — no such code. Mistyped, most likely. */
    data object CodeInvalid : RedeemError

    /** `CODE_ALREADY_USED` (409) — another device (or this one, before a close) redeemed it. */
    data object CodeAlreadyUsed : RedeemError

    /** `CODE_REVOKED` (410). */
    data object CodeRevoked : RedeemError

    /** `GATE_NOT_OPEN_YET` (409) — before `startsAt − openBeforeMinutes`. */
    data class GateNotOpenYet(val opensAt: Instant?) : RedeemError

    /** `GATE_CLOSED` (410) — after `endsAt + closeAfterMinutes`. */
    data object GateClosed : RedeemError

    /** `EVENT_NOT_ACTIVE` (409) — draft, cancelled or completed. */
    data object EventNotActive : RedeemError

    /** 429 — the per-IP limit. */
    data object RateLimited : RedeemError

    /** No route to the server. Redeeming is the one step that genuinely needs a connection. */
    data object Offline : RedeemError

    /** Anything else: a 5xx, an unparseable body, a code we don't know. */
    data class Unexpected(val status: Int?, val code: String?) : RedeemError
}

/**
 * Why a working device stopped being allowed to scan. Once this happens the scanner is blocked —
 * but queued offline scans stay visible, because they are the only record that those people got in.
 */
enum class AccessLoss {
    /** 401 `GATE_TOKEN_REVOKED` — the organizer revoked this code. */
    REVOKED,

    /** 401 `GATE_CLOSED`, or the token's `expiresAt` passed — the gate window is over. */
    GATE_CLOSED,

    /** 401 `GATE_TOKEN_INVALID`, or any other 401 — the server no longer recognises this device. */
    INVALID,
}

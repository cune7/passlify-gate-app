package com.passlify.gate.api.dto

import kotlinx.serialization.Serializable

/**
 * Wire types for the scan endpoints, mirroring `passlify-spec/openapi.json`.
 *
 * **Hand-written, and kept honest by `OpenApiContractTest`** rather than by a code
 * generator. The web repos run `pnpm gen:api` with a CI drift check (DEP-002); there is no
 * equivalent for Kotlin here, so the test reads the contract itself and fails when these
 * classes and the schema disagree in either direction. Adding a field the backend doesn't
 * have fails; the backend adding one we ignore fails too.
 *
 * Response fields are nullable because springdoc marks almost nothing `required` on
 * responses — modelling them as non-null would be asserting a guarantee the contract
 * doesn't make.
 */

/** `POST /api/v1/scan`. */
@Serializable
data class ScanRequestDto(
    val qrToken: String,
    val eventId: String,
    val gate: String? = null,
    /** The event gate's id, when the gate is a registered `EventGate` rather than free text. */
    val gateId: String? = null,
    /**
     * UX-02: the printed serial, for a damaged QR (exactly one of [qrToken] / [serialNumber]). The
     * gate app never sends it — it always has the scanned token — so it stays null and, with
     * `explicitNulls = false`, off the wire.
     */
    val serialNumber: String? = null,
)

/**
 * Always arrives with **HTTP 200** — a denial is a verdict, not an error. A non-200 is a
 * transport failure and must never be rendered as a refusal.
 */
@Serializable
data class ScanResponseDto(
    val result: ScanResultDto? = null,
    val reason: ScanDenyReasonDto? = null,
    val ticket: TicketInfoDto? = null,
)

@Serializable
data class TicketInfoDto(
    val id: String? = null,
    val serialNumber: String? = null,
    val ticketTypeName: String? = null,
    val attendeeName: String? = null,
    val status: TicketStatusDto? = null,
    val usedAt: String? = null,
    /** Populated only on `ALREADY_USED`: when the holder actually got in. */
    val firstUsedAt: String? = null,
    /** Populated only on `ALREADY_USED`: which door the holder came through (DEP-030). */
    val firstUsedGate: String? = null,
    /** Populated only on `ALREADY_USED`: who scanned them in. */
    val firstUsedByName: String? = null,
)

/** `GET /api/v1/events/{id}/scan-summary`. */
@Serializable
data class ScanSummaryResponseDto(
    val issued: Long? = null,
    val valid: Long? = null,
    val used: Long? = null,
    val voided: Long? = null,
    val byGate: List<ScanGateStatsDto>? = null,
    val byOperator: List<ScanOperatorStatsDto>? = null,
)

@Serializable
data class ScanGateStatsDto(
    val gateId: String? = null,
    val gate: String? = null,
    val allowed: Long? = null,
    val denied: Long? = null,
    val lastScanAt: String? = null,
)

@Serializable
data class ScanOperatorStatsDto(
    val operatorId: String? = null,
    val operatorName: String? = null,
    val allowed: Long? = null,
    val denied: Long? = null,
    val lastScanAt: String? = null,
)

@Serializable
enum class ScanResultDto { ALLOWED, DENIED }

/**
 * Mirrors the backend's `ScanDenyReason` **exactly**. The client-only `NOT_A_TICKET` lives
 * in the domain enum, not here — it never crosses the wire.
 */
@Serializable
enum class ScanDenyReasonDto {
    ALREADY_USED,
    VOID,
    WRONG_EVENT,
    BAD_SIGNATURE,
    NOT_FOUND,
    OUTSIDE_VALIDITY,
}

@Serializable
enum class TicketStatusDto { VALID, USED, VOID }

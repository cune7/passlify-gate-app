package com.passlify.gate.api.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/*
 * Wire types for the gate-app endpoints that are live on the backend (CORE-GATE-01, V62), plus the
 * gate-code endpoints that are agreed but not built yet. Same rules as ScanDtos.kt: hand-written,
 * kept honest by OpenApiContractTest, response fields nullable.
 */

// --- DEP-026: GET /events/{id}/scan-manifest[?since=N] -------------------------------------------

@Serializable
data class ScanManifestResponseDto(
    val eventId: String? = null,
    /** Monotonic per event; sent back as `?since=` for a delta. */
    val version: Long? = null,
    val generatedAt: String? = null,
    /** `false` for a delta. */
    val full: Boolean? = null,
    /** 32 bytes, unpadded base64url; stable for the event's lifetime. */
    val salt: String? = null,
    val ticketTypes: List<ManifestTicketTypeDto>? = null,
    val entries: List<ManifestEntryDto>? = null,
    /** Delta only: entry hashes to drop. */
    val removed: List<String>? = null,
)

@Serializable
data class ManifestTicketTypeDto(
    val id: String? = null,
    val name: String? = null,
    val personalized: Boolean? = null,
    val validFrom: String? = null,
    val validUntil: String? = null,
)

/** Short keys keep a 50k-entry manifest small. */
@Serializable
data class ManifestEntryDto(
    /** `base64url_nopad(SHA-256(uuid16BE ‖ salt32))`. */
    val h: String? = null,
    /** Ticket type id. */
    val tt: String? = null,
    val s: TicketStatusDto? = null,
    /** Serial suffix, for dispute resolution. */
    val sn: String? = null,
    /** Attendee name (buyer name as fallback) — for every ticket type; the roster. */
    val n: String? = null,
    /** `usedAt` when already USED server-side. */
    val u: String? = null,
    /**
     * SEC-G-01: `lowercase_hex(SHA-256(salt + ":" + currentQrToken))` — proves offline that a scanned
     * QR is this ticket's genuine current token. Optional: an older backend omits it, and offline
     * admission then still works but is flagged unverified.
     */
    val tokenHash: String? = null,
)

// --- DEP-027: POST /scan/batch -------------------------------------------------------------------

@Serializable
data class ScanBatchRequestDto(
    val eventId: String,
    val scans: List<ScanBatchEntryDto>,
    val deviceId: String? = null,
    /** Device clock minus the server's `Date` header. */
    val clockOffsetMs: Long? = null,
)

/** Contract schema name: `Entry`. */
@Serializable
data class ScanBatchEntryDto(
    /** THE idempotency key. */
    val clientScanId: String,
    val qrToken: String,
    val scannedAt: String,
    /** What the operator was shown. `DENIED` is audited but never redeems. */
    val localVerdict: ScanResultDto,
    val gate: String? = null,
)

@Serializable
data class ScanBatchResponseDto(
    /** In request order. */
    val results: List<ScanBatchResultDto>? = null,
    val accepted: Int? = null,
    val conflicts: Int? = null,
    val duplicates: Int? = null,
    val failed: Int? = null,
)

/** Contract schema name: `Result`. */
@Serializable
data class ScanBatchResultDto(
    val clientScanId: String? = null,
    /** Authoritative outcome; `null` when [error] is set. */
    val result: ScanResultDto? = null,
    val reason: ScanDenyReasonDto? = null,
    /** True when [result] disagrees with the `localVerdict` we sent. */
    val conflict: Boolean? = null,
    /** A replay of a `clientScanId` the server already had — the original verdict, not re-applied. */
    val duplicate: Boolean? = null,
    val ticket: TicketInfoDto? = null,
    val serverFirstScanAt: String? = null,
    val serverFirstGate: String? = null,
    /** Non-null = **not stored**; keep it queued and retry. */
    val error: String? = null,
)

// --- DEP-028: GET /events/{id}/scans -------------------------------------------------------------

@Serializable
data class PageTicketScanResponseDto(
    val content: List<TicketScanResponseDto>? = null,
    val number: Int? = null,
    val size: Int? = null,
    val totalElements: Long? = null,
    val totalPages: Int? = null,
    val first: Boolean? = null,
    val last: Boolean? = null,
    val numberOfElements: Int? = null,
    val empty: Boolean? = null,
    /** Spring's paging metadata; carried only so the drift check sees every field. Unused. */
    val sort: JsonElement? = null,
    val pageable: JsonElement? = null,
)

@Serializable
data class TicketScanResponseDto(
    val id: String? = null,
    /** Server receipt time. */
    val scannedAt: String? = null,
    /** Device time, when the row came from an offline sync. */
    val clientScannedAt: String? = null,
    val result: ScanResultDto? = null,
    val reason: ScanDenyReasonDto? = null,
    val gateId: String? = null,
    val gate: String? = null,
    val scannedBy: String? = null,
    val scannedByName: String? = null,
    /** `ONLINE` | `OFFLINE_SYNC`. */
    val source: String? = null,
    val conflict: Boolean? = null,
    val deviceId: String? = null,
    /** Which gate code (= device) made the scan, when a device token did. */
    val gateCodeId: String? = null,
    val gateCodeLabel: String? = null,
    val deviceName: String? = null,
    val ticketId: String? = null,
    val serialNumber: String? = null,
    val ticketTypeName: String? = null,
    val attendeeName: String? = null,
)

// --- DEP-032: GET /events/by-code/{code} (debug JWT path only) -----------------------------------

@Serializable
data class ScannableEventSummaryDto(
    val id: String? = null,
    val publicId: String? = null,
    val name: String? = null,
    val slug: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val timezone: String? = null,
    val venueName: String? = null,
    val city: String? = null,
    val status: String? = null,
    val myRole: String? = null,
    val ticketsIssued: Long? = null,
    val manifestVersion: Long? = null,
)

// --- Gate access codes: POST /gate/redeem, POST /gate/close (CORE-GATE-02) -----------------------
// Contract schemas: RedeemGateCodeRequest / RedeemGateCodeResponse / GateEvent / GateScanner.

@Serializable
data class GateRedeemRequestDto(
    val code: String,
    /** A UUID the app generates once per install. */
    val deviceId: String,
    val deviceName: String,
    val appVersion: String,
    val platform: String = "android",
)

@Serializable
data class GateRedeemResponseDto(
    /** `pgd_…` — sent back as `X-Passlify-Gate-Token`. */
    val deviceToken: String? = null,
    /** The end of the event's gate window. */
    val expiresAt: String? = null,
    /** From the code's label; may be null. */
    val gateLabel: String? = null,
    val event: GateRedeemEventDto? = null,
    val scanner: GateScannerDto? = null,
)

@Serializable
data class GateRedeemEventDto(
    val id: String? = null,
    val publicId: String? = null,
    val name: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val venueName: String? = null,
    val status: String? = null,
    val capacity: Int? = null,
)

@Serializable
data class GateScannerDto(
    val codeId: String? = null,
)

// --- RFC 7807 problem details --------------------------------------------------------------------

/**
 * `application/problem+json`. Branch on [code], never on [detail]. The extension members we read
 * ([opensAt], [currentVersion]) are endpoint-specific.
 */
@Serializable
data class ProblemDto(
    val code: String? = null,
    val status: Int? = null,
    val title: String? = null,
    val detail: String? = null,
    val type: String? = null,
    val instance: String? = null,
    /** `GATE_NOT_OPEN_YET`: when the gate window opens. */
    val opensAt: String? = null,
    /** `GATE_CLOSED`: when the gate window ended. */
    val closesAt: String? = null,
    /** scan-manifest 409: the server's current version. */
    val currentVersion: Long? = null,
)

package com.passlify.gate.api

import com.passlify.gate.api.dto.GateRedeemResponseDto
import com.passlify.gate.api.dto.ManifestEntryDto
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanBatchResponseDto
import com.passlify.gate.api.dto.ScanBatchResultDto
import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanManifestResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.ScannableEventSummaryDto
import com.passlify.gate.api.dto.TicketScanResponseDto
import com.passlify.gate.api.dto.TicketStatusDto
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.ManifestHasher
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.domain.TicketStatus
import java.time.Instant

/** A manifest as the device stores it: entries keyed by salted hash, never by ticket id. */
data class ManifestSnapshot(
    val eventId: String,
    val version: Long,
    /** `false` → apply [entries] and [removed] on top of what we hold. */
    val full: Boolean,
    /** Unpadded base64url, stable for the event's lifetime. */
    val salt: String,
    /** [ManifestEntry.id] is the entry hash. */
    val entries: List<ManifestEntry>,
    val removed: List<String>,
    /**
     * The event's ticket types as of this download — always the full current list, also on a delta.
     * Their entry window and name are re-applied to every entry already held (CR-70): a delta carries
     * only the entries that changed, so without this a type edited mid-event kept its old window offline.
     */
    val ticketTypes: List<ManifestTicketType> = emptyList(),
)

/** A ticket type's fields that every one of its entries copies. */
data class ManifestTicketType(val id: String, val name: String, val validFrom: Instant?, val validUntil: Instant?)

object ManifestMapper {

    /** `null` when the body is missing what any manifest must have — treat as a failed download. */
    fun toSnapshot(dto: ScanManifestResponseDto): ManifestSnapshot? {
        val eventId = dto.eventId ?: return null
        val version = dto.version ?: return null
        // Every entry hash depends on the salt: one we can't decode is no manifest at all (CR-68) —
        // refuse it here, before anything is written, rather than crash on it later.
        val salt = dto.salt?.takeIf { it.isNotBlank() && ManifestHasher.isWireSalt(it) } ?: return null
        val types = dto.ticketTypes.orEmpty().filter { it.id != null }.associateBy { it.id!! }
        val entries = dto.entries.orEmpty().mapNotNull { e -> e.toDomain(types) }
        return ManifestSnapshot(
            eventId = eventId,
            version = version,
            // Absent means full: a delta that we mistook for a full set would silently drop
            // every ticket it didn't mention, which is far worse than one extra full download.
            full = dto.full ?: true,
            salt = salt,
            entries = entries,
            removed = dto.removed.orEmpty(),
            ticketTypes = types.values.map { t ->
                ManifestTicketType(id = t.id!!, name = t.name ?: "—", validFrom = t.validFrom.toInstantOrNull(), validUntil = t.validUntil.toInstantOrNull())
            },
        )
    }

    private fun ManifestEntryDto.toDomain(types: Map<String, com.passlify.gate.api.dto.ManifestTicketTypeDto>): ManifestEntry? {
        val hash = h?.takeIf { it.isNotBlank() } ?: return null
        val typeId = tt.orEmpty()
        val type = types[typeId]
        return ManifestEntry(
            id = hash,
            ticketTypeId = typeId,
            ticketTypeName = type?.name ?: "—",
            // Unknown status: the only safe reading is "not admissible offline". VOID refuses.
            status = when (s) {
                TicketStatusDto.VALID -> TicketStatus.VALID
                TicketStatusDto.USED -> TicketStatus.USED
                TicketStatusDto.VOID, null -> TicketStatus.VOID
            },
            attendeeName = n?.takeIf { it.isNotBlank() },
            serialSuffix = sn?.takeIf { it.isNotBlank() },
            validFrom = type?.validFrom.toInstantOrNull(),
            validUntil = type?.validUntil.toInstantOrNull(),
            serverUsedAt = u.toInstantOrNull(),
            tokenHash = tokenHash?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
        )
    }
}

/** What one queued scan became on `POST /scan/batch`. */
sealed interface BatchOutcome {
    val scanId: String

    /** Stored, and the server agreed: admitted. Includes a `duplicate` replay of an accepted scan. */
    data class Accepted(override val scanId: String) : BatchOutcome

    /**
     * Stored, and the server disagreed: we admitted someone it refused — most often because another
     * door let the same ticket in first while both were offline (§7.3). **Online wins**,
     * retroactively; the operator must see it.
     */
    data class Conflict(
        override val scanId: String,
        val reason: DenyReason?,
        val winnerAt: Instant?,
        val winnerGate: String?,
    ) : BatchOutcome

    /** Not stored (`error`, or no result at all). Stays queued; the next sync retries it. */
    data class Retry(override val scanId: String, val error: String?) : BatchOutcome
}

object BatchMapper {

    /**
     * One outcome per id we **sent**, in that order. An id the server didn't answer for is a
     * [BatchOutcome.Retry] — idempotency on `clientScanId` makes re-sending it safe, and dropping it
     * would lose the only record that someone got in.
     */
    fun outcomes(sent: List<String>, response: ScanBatchResponseDto): List<BatchOutcome> {
        val byId = response.results.orEmpty().filter { it.clientScanId != null }.associateBy { it.clientScanId!! }
        return sent.map { id -> byId[id]?.let(::outcome) ?: BatchOutcome.Retry(id, "no result") }
    }

    /** We only ever queue admits (`localVerdict = ALLOWED`), so any DENIED is a disagreement. */
    fun outcome(r: ScanBatchResultDto): BatchOutcome {
        val id = r.clientScanId.orEmpty()
        if (r.error != null) return BatchOutcome.Retry(id, r.error)
        return when (r.result) {
            ScanResultDto.ALLOWED -> BatchOutcome.Accepted(id)
            ScanResultDto.DENIED -> BatchOutcome.Conflict(
                scanId = id,
                reason = r.reason?.toDomain(),
                winnerAt = (r.serverFirstScanAt ?: r.ticket?.firstUsedAt).toInstantOrNull(),
                winnerGate = (r.serverFirstGate ?: r.ticket?.firstUsedGate)?.takeIf { it.isNotBlank() },
            )
            null -> BatchOutcome.Retry(id, "no verdict")
        }
    }
}

/** One row of the server's scan log for this event, as the activity screen shows it. */
data class ServerScanRow(
    val id: String,
    /** Device time when it came from an offline sync, else server receipt. */
    val at: Instant?,
    val allowed: Boolean,
    val reason: DenyReason?,
    val gate: String?,
    val offlineSync: Boolean,
    val conflict: Boolean,
    val attendeeName: String?,
    val tierName: String?,
    val serialSuffix: String?,
    val scannedByName: String?,
)

object HistoryMapper {
    fun toRow(dto: TicketScanResponseDto): ServerScanRow? {
        val id = dto.id ?: return null
        return ServerScanRow(
            id = id,
            at = (dto.clientScannedAt ?: dto.scannedAt).toInstantOrNull(),
            allowed = dto.result == ScanResultDto.ALLOWED,
            reason = dto.reason?.toDomain(),
            gate = dto.gate?.takeIf { it.isNotBlank() },
            offlineSync = dto.source == "OFFLINE_SYNC",
            conflict = dto.conflict == true,
            attendeeName = dto.attendeeName,
            tierName = dto.ticketTypeName,
            serialSuffix = dto.serialNumber?.let(::serialSuffixOf),
            scannedByName = dto.scannedByName,
        )
    }
}

object EventMapper {

    /** `/gate/redeem` → what the device keeps. `null` when the body lacks a token or an event id. */
    fun toGrant(dto: GateRedeemResponseDto): GateGrant? {
        val token = dto.deviceToken?.takeIf { it.isNotBlank() } ?: return null
        val e = dto.event ?: return null
        val id = e.id ?: return null
        return GateGrant(
            event = GateEvent(
                id = id,
                publicId = e.publicId,
                name = e.name ?: "—",
                startsAt = e.startsAt.toInstantOrNull(),
                endsAt = e.endsAt.toInstantOrNull(),
                venueName = e.venueName,
                status = e.status,
                capacity = e.capacity,
            ),
            gateLabel = dto.gateLabel?.trim()?.takeIf { it.isNotEmpty() },
            expiresAt = dto.expiresAt.toInstantOrNull(),
            credential = GateCredential.DeviceToken(token),
            codeId = dto.scanner?.codeId,
        )
    }

    /** Debug JWT path: `by-code` → the event. */
    fun toEvent(dto: ScannableEventSummaryDto): GateEvent? {
        val id = dto.id ?: return null
        return GateEvent(
            id = id,
            publicId = dto.publicId,
            name = dto.name ?: "—",
            startsAt = dto.startsAt.toInstantOrNull(),
            endsAt = dto.endsAt.toInstantOrNull(),
            venueName = dto.venueName,
            city = dto.city,
            ticketsIssued = dto.ticketsIssued?.toInt(),
            status = dto.status,
        )
    }
}

/**
 * HTTP failures → what the operator is told. Branches on the problem `code` (the contract), and
 * only falls back to the status when the code is missing or unknown.
 */
object GateErrors {

    fun redeemError(status: Int, problem: ProblemDto?): RedeemError = when (problem?.code) {
        "CODE_INVALID" -> RedeemError.CodeInvalid
        "CODE_ALREADY_USED" -> RedeemError.CodeAlreadyUsed
        "CODE_REVOKED" -> RedeemError.CodeRevoked
        "GATE_NOT_OPEN_YET" -> RedeemError.GateNotOpenYet(problem.opensAt.toInstantOrNull())
        "GATE_CLOSED" -> RedeemError.GateClosed
        "EVENT_NOT_ACTIVE" -> RedeemError.EventNotActive
        "RATE_LIMITED" -> RedeemError.RateLimited
        else -> when (status) {
            // A bare 404 can only mean "no such code" on this endpoint.
            404 -> RedeemError.CodeInvalid
            429 -> RedeemError.RateLimited
            // 409 and 410 each carry two meanings; without a code we must not guess which.
            else -> RedeemError.Unexpected(status, problem?.code)
        }
    }

    /**
     * A device-authenticated call was refused for good. Only a **401** ends the session — a 403 or
     * 404 or 5xx is a transport failure for that one call, and the scan falls back offline.
     */
    fun accessLoss(status: Int, problem: ProblemDto?): AccessLoss? {
        if (status != 401) return null
        return when (problem?.code) {
            "GATE_TOKEN_REVOKED" -> AccessLoss.REVOKED
            "GATE_CLOSED" -> AccessLoss.GATE_CLOSED
            else -> AccessLoss.INVALID
        }
    }
}

internal fun ScanDenyReasonDto.toDomain(): DenyReason = when (this) {
    ScanDenyReasonDto.ALREADY_USED -> DenyReason.ALREADY_USED
    ScanDenyReasonDto.VOID -> DenyReason.VOID
    ScanDenyReasonDto.WRONG_EVENT -> DenyReason.WRONG_EVENT
    ScanDenyReasonDto.BAD_SIGNATURE -> DenyReason.BAD_SIGNATURE
    ScanDenyReasonDto.NOT_FOUND -> DenyReason.NOT_FOUND
    ScanDenyReasonDto.OUTSIDE_VALIDITY -> DenyReason.OUTSIDE_VALIDITY
}

/** A timestamp we can't parse must not take down the door. */
internal fun String?.toInstantOrNull(): Instant? = this?.let { runCatching { Instant.parse(it) }.getOrNull() }


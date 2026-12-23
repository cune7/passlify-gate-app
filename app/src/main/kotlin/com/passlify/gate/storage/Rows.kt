package com.passlify.gate.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.scan.Conflict
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncStatus
import java.time.Instant

/*
 * The event database's tables (GATE_APP_SPEC.md §8). One event at a time, so no table carries an
 * event id except the two single-row ones — a second event's rows can't exist to be confused with.
 * Instants are ISO-8601 text: exact round-trip, and readable in a debugger.
 */

/** The open event and the credential that lets this device scan it. Exactly one row, or none. */
@Entity(tableName = "session")
data class SessionRow(
    @PrimaryKey val id: Int = SINGLE,
    val eventId: String,
    val publicId: String? = null,
    val name: String,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val venueName: String? = null,
    val city: String? = null,
    val status: String? = null,
    val capacity: Int? = null,
    val ticketsIssued: Int? = null,
    val gate: String? = null,
    val gateLabel: String? = null,
    val scanning: Boolean = false,
    /** [com.passlify.gate.domain.AccessLoss] name when the session is blocked. */
    val lost: String? = null,
    /** `device` | `jwt` | `demo`. */
    val credentialType: String? = null,
    val token: String? = null,
    val expiresAt: String? = null,
) {
    companion object {
        const val SINGLE = 0
    }
}

/** Which manifest the entries belong to. One row, or none. */
@Entity(tableName = "manifest_meta")
data class ManifestMetaRow(
    @PrimaryKey val id: Int = SessionRow.SINGLE,
    val eventId: String,
    val version: Long?,
    /** base64url salt — every entry hash depends on it. */
    val salt: String,
    val fetchedAt: String,
)

/**
 * One ticket, keyed by `base64url(SHA-256(uuid16 ‖ salt32))` — the primary key **is** the hot path:
 * every scan is one PK lookup. Never a raw ticket id. Doubles as the roster, hence the tier and name
 * indexes.
 */
@Entity(
    tableName = "manifest_entry",
    indices = [Index("ticketTypeId"), Index("attendeeName")],
)
data class ManifestEntryRow(
    @PrimaryKey val entryHash: String,
    val ticketTypeId: String,
    val ticketTypeName: String,
    val status: String,
    val attendeeName: String? = null,
    val serialSuffix: String? = null,
    val validFrom: String? = null,
    val validUntil: String? = null,
    val serverUsedAt: String? = null,
    val serverUsedGate: String? = null,
    /** SEC-G-01: hex SHA-256 of `salt:currentQrToken`; null from an older backend. Added in schema v2. */
    val tokenHash: String? = null,
) {
    fun toDomain() = ManifestEntry(
        id = entryHash, ticketTypeId = ticketTypeId, ticketTypeName = ticketTypeName,
        status = runCatching { TicketStatus.valueOf(status) }.getOrDefault(TicketStatus.VOID),
        attendeeName = attendeeName, serialSuffix = serialSuffix,
        validFrom = validFrom.instant(), validUntil = validUntil.instant(),
        serverUsedAt = serverUsedAt.instant(), serverUsedGate = serverUsedGate, tokenHash = tokenHash,
    )

    companion object {
        fun from(e: ManifestEntry) = ManifestEntryRow(
            entryHash = e.id, ticketTypeId = e.ticketTypeId, ticketTypeName = e.ticketTypeName, status = e.status.name,
            attendeeName = e.attendeeName, serialSuffix = e.serialSuffix,
            validFrom = e.validFrom?.toString(), validUntil = e.validUntil?.toString(),
            serverUsedAt = e.serverUsedAt?.toString(), serverUsedGate = e.serverUsedGate, tokenHash = e.tokenHash,
        )
    }
}

/** A ticket type as [ManifestDao.retype] writes it into its entries (not a table). Instants as ISO-8601 text. */
data class TicketTypeRow(val id: String, val name: String, val validFrom: String?, val validUntil: String?)

/**
 * This device's own admissions, kept apart from [ManifestEntryRow] because a delta refresh replaces
 * entries wholesale and must not erase "this phone let them in a minute ago".
 */
@Entity(tableName = "local_use")
data class LocalUseRow(
    @PrimaryKey val entryHash: String,
    val at: String,
    val gate: String? = null,
    /** The server confirmed it (an online ALLOWED) — not just this device's provisional admit. */
    val confirmed: Boolean,
)

/**
 * This device's scan log **and** its offline queue: a row with `sync = PENDING` and a [qrToken] is
 * a queued admission. The token is cleared once the server has settled the row.
 */
@Entity(
    tableName = "scan_queue",
    indices = [Index(value = ["sync", "scannedAtMs"])],
)
data class ScanRow(
    @PrimaryKey val clientScanId: String,
    val scannedAt: String,
    /** For ordering and the uploader's index; [scannedAt] is the exact value. */
    val scannedAtMs: Long,
    val gate: String? = null,
    val kind: String,
    val reason: String? = null,
    val attendeeName: String? = null,
    val tierName: String? = null,
    val serialSuffix: String? = null,
    val firstUsedAt: String? = null,
    val firstGate: String? = null,
    val sync: String,
    val conflictAt: String? = null,
    val conflictGate: String? = null,
    /** Raw QR token — only while the row is queued. */
    val qrToken: String? = null,
    /** Salted manifest hash, never the ticket id. */
    @ColumnInfo(name = "entryHash") val entryHash: String? = null,
) {
    fun toRecord() = ScanRecord(
        id = clientScanId, at = Instant.parse(scannedAt), gate = gate, kind = ScanRecord.Kind.valueOf(kind),
        reason = reason?.let(DenyReason::valueOf), attendeeName = attendeeName, tierName = tierName,
        serialSuffix = serialSuffix, firstUsedAt = firstUsedAt.instant(), firstGate = firstGate,
        sync = SyncStatus.valueOf(sync),
        conflict = conflictAt.instant()?.let { Conflict(it, conflictGate) },
    )

    companion object {
        fun from(r: ScanRecord, qrToken: String?, entryHash: String?) = ScanRow(
            clientScanId = r.id, scannedAt = r.at.toString(), scannedAtMs = r.at.toEpochMilli(), gate = r.gate,
            kind = r.kind.name, reason = r.reason?.name, attendeeName = r.attendeeName, tierName = r.tierName,
            serialSuffix = r.serialSuffix, firstUsedAt = r.firstUsedAt?.toString(), firstGate = r.firstGate,
            sync = r.sync.name, conflictAt = r.conflict?.winnerAt?.toString(), conflictGate = r.conflict?.winnerGate,
            qrToken = qrToken, entryHash = entryHash,
        )
    }
}

internal fun String?.instant(): Instant? = this?.let { runCatching { Instant.parse(it) }.getOrNull() }

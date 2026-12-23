package com.passlify.gate.scan

import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ScannedTicket
import com.passlify.gate.domain.Verdict
import java.time.Instant
import kotlinx.coroutines.flow.StateFlow

/**
 * Every scan this device made for the open event — the "recent scans" log (§9.9: the native app
 * persists and shows 50) and, for offline admits, the sync queue (§7.1).
 *
 * P3 backs this with the Room `scan_queue` + log tables, wiped with the event. Like the roster,
 * it has **no export path**.
 */
interface ScanJournal {
    val records: StateFlow<List<ScanRecord>>
    fun log(record: ScanRecord)
}

/** One scan as the operator saw it. */
data class ScanRecord(
    /** The `clientScanId` (UUID) — the idempotency key for batch sync. */
    val id: String,
    val at: Instant,
    val gate: String?,
    val kind: Kind,
    val reason: DenyReason? = null,
    val attendeeName: String? = null,
    val tierName: String? = null,
    val serialSuffix: String? = null,
    val firstUsedAt: Instant? = null,
    val firstGate: String? = null,
    val sync: SyncStatus = SyncStatus.NOT_QUEUED,
    /** Set when sync found someone else got in on this ticket first (§7.3). */
    val conflict: Conflict? = null,
) {
    enum class Kind {
        /** Server-confirmed admit. */
        ADMITTED,

        /** Manifest admit while offline — queued. */
        ADMITTED_OFFLINE,

        /** A verdict of DENIED, locally or from the server. */
        REFUSED,

        /** Well-formed ticket, no manifest entry, no server: nothing could confirm it. */
        CANT_VERIFY,

        /** The scan broke before it could be recorded. Not a verdict — "scan again". */
        FAILED,
    }

    val isProblem: Boolean get() = kind == Kind.CANT_VERIFY || kind == Kind.FAILED

    companion object {
        fun of(id: String, verdict: Verdict, at: Instant, gate: String?): ScanRecord {
            val t: ScannedTicket? = verdict.ticket
            return ScanRecord(
                id = id,
                at = at,
                gate = gate,
                kind = when (verdict) {
                    is Verdict.Allowed -> Kind.ADMITTED
                    is Verdict.AllowedProvisional -> Kind.ADMITTED_OFFLINE
                    is Verdict.Denied -> Kind.REFUSED
                },
                reason = (verdict as? Verdict.Denied)?.reason,
                attendeeName = t?.attendeeName,
                tierName = t?.ticketTypeName,
                serialSuffix = t?.serialSuffix,
                firstUsedAt = t?.firstUsedAt,
                firstGate = t?.firstGate,
                // Queue before you show green: an offline admit is born PENDING.
                sync = if (verdict is Verdict.AllowedProvisional) SyncStatus.PENDING else SyncStatus.NOT_QUEUED,
            )
        }
    }
}

enum class SyncStatus {
    /** Online verdicts and refusals: nothing to send. */
    NOT_QUEUED,

    /** Offline admit, waiting for `POST /scan/batch` (DEP-027). */
    PENDING,

    /** The server accepted it. */
    SYNCED,

    /** The server replayed it and someone else was first — recorded as ALREADY_USED. */
    CONFLICT,
}

/** The scan that won: first by `scannedAt`, on whichever device made it. */
data class Conflict(val winnerAt: Instant, val winnerGate: String?)

/** Upload state of the offline queue (§7.2). */
data class SyncState(
    val pending: Int = 0,
    val conflicts: Int = 0,
    val syncing: Boolean = false,
    val lastSyncedAt: Instant? = null,
    /**
     * The stored queue has been read. Until it has, [pending] may undercount what is on the phone, so
     * nothing may close (and wipe) the event (RV3-F5).
     */
    val loaded: Boolean = true,
    /** Consecutive failed reads of the stored queue (RVF-F30). */
    val loadFailures: Int = 0,
    /** While the queue can't be read: the unsynced count last remembered outside the database, if any. */
    val unsyncedHint: Int? = null,
) {
    /** The queue stayed unreadable: a confirmed "close anyway" is offered rather than a phone stuck for good. */
    val canCloseUnread: Boolean get() = !loaded && loadFailures >= MAX_LOAD_FAILURES

    companion object {
        const val MAX_LOAD_FAILURES = 3
    }
}

/**
 * Uploads the queue. Runs on its own — on reconnect and periodically — and **never blocks a
 * scan**; [syncNow] is the operator's "try again".
 */
interface SyncEngine {
    val state: StateFlow<SyncState>
    fun syncNow()

    /** Read the stored queue now if it hasn't been; `true` once it has (RV3-F5). */
    fun reload(byOperator: Boolean = false): Boolean = true

    /**
     * One background pass for [com.passlify.gate.scan.ScanSyncWorker] (WorkManager): upload what is
     * queued and **suspend until that pass ends**, then say whether the worker should come back.
     * The default suits engines with nothing durable to upload (the debug demo night).
     */
    suspend fun syncInBackground(): BackgroundSync = BackgroundSync.DONE
}

/** What a background sync pass leaves for WorkManager to do. */
enum class BackgroundSync {
    /** Nothing left to upload, or nothing this device may upload (no open event, access lost). */
    DONE,

    /** Still queued (offline again, server error, a `Retry` row): run again later, with backoff. */
    RETRY,
}

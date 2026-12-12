package com.passlify.gate.live

import android.util.Log
import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.BatchMapper
import com.passlify.gate.api.BatchOutcome
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.dto.ScanBatchEntryDto
import com.passlify.gate.api.dto.ScanBatchRequestDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.domain.Admission
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.scan.BackgroundSync
import com.passlify.gate.scan.Conflict
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.scan.SyncScheduler
import com.passlify.gate.scan.SyncStatus
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.storage.GateStorage
import com.passlify.gate.storage.ScanRow
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * This device's scan log and its offline queue — one table (`scan_queue` in the SQLCipher event
 * database, [GateStorage]), mirrored in memory for the UI, wiped on close.
 *
 * **Queue before you show green:** [recordAdmission] runs inside the scan pipeline, before the
 * provisional verdict exists, and commits the queue row **and** the manifest's local-use row in one
 * fsynced transaction before it returns. If that fails it throws, and the pipeline turns the scan
 * into "didn't complete" — never a green screen. Memory is updated only after the commit.
 *
 * Sync (`POST /scan/batch`, DEP-027) runs by itself on reconnect, every half minute while anything
 * is queued, and on "sync now" — and, whenever something is queued, a WorkManager request
 * ([SyncScheduler], [syncInBackground]) uploads it once the device is online even if the app is in
 * the background or was killed. Idempotent on `clientScanId`, so a flaky connection can resend a
 * whole batch safely. An entry the server didn't store (`error`) stays queued. **Never blocks a scan.**
 */
@Singleton
class LiveScanStore @Inject constructor(
    private val api: GateApiClient,
    private val manifest: LiveTicketManifest,
    private val session: SessionStore,
    private val connectivity: Connectivity,
    private val identity: DeviceIdentity,
    private val clock: ServerClock,
    private val storage: GateStorage,
    private val scope: AppScope,
    private val scheduler: SyncScheduler,
) : ScanRecorder, ScanJournal, SyncEngine {

    private val lock = Any()

    /** Newest first. */
    private val _records = MutableStateFlow<List<ScanRecord>>(emptyList())
    override val records: StateFlow<List<ScanRecord>> = _records.asStateFlow()

    /** What sync needs and the log doesn't show: the token to resend, the hash for the overlay. */
    private val queue = HashMap<String, Queued>()

    private val _state = MutableStateFlow(SyncState())
    override val state: StateFlow<SyncState> = _state.asStateFlow()

    @Volatile private var syncJob: Job? = null

    init {
        load()
        // Anything queued — at start (a process the OS restarted) or by a new offline admit — gets a
        // background upload request, so it leaves the phone even if nobody reopens the app.
        scope.launch {
            _state.map { it.pending > 0 }.distinctUntilChanged().collect { queued -> if (queued) scheduler.schedule() }
        }
        scope.launch {
            connectivity.online.collect { online ->
                if (online && _state.value.pending > 0) {
                    delay(RECONNECT_SETTLE_MS)
                    syncNow()
                }
            }
        }
        scope.launch {
            while (true) {
                delay(PERIODIC_MS)
                if (_state.value.pending > 0) syncNow()
            }
        }
    }

    // --- ScanRecorder ------------------------------------------------------------------------------

    /** Durable before it returns. Throws on failure — see the class doc. */
    override fun recordAdmission(admission: Admission) {
        val hash = manifest.hashOf(admission.ticketId)
        synchronized(lock) {
            val record = merged(
                ScanRecord(
                    id = admission.scanId, at = admission.at, gate = admission.gate,
                    kind = ScanRecord.Kind.ADMITTED_OFFLINE, sync = SyncStatus.PENDING,
                ),
            )
            val db = storage.db()
            db.runInTransaction {
                db.scans().put(ScanRow.from(record, admission.qrToken, hash))
                hash?.let { manifest.markLocal(it, admission.at, admission.gate, confirmed = false) }
            }
            queue[admission.scanId] = Queued(admission.qrToken, hash)
            show(record)
        }
        recount()
    }

    override fun recordConfirmed(ticketId: String, gate: String?, at: Instant) {
        val hash = manifest.hashOf(ticketId) ?: return
        runCatching { manifest.markLocal(hash, at, gate, confirmed = true) }
            .onFailure { Log.e(TAG, "could not persist a confirmed admission", it) }
    }

    // --- ScanJournal -------------------------------------------------------------------------------

    override fun log(record: ScanRecord) {
        synchronized(lock) {
            val merged = merged(record)
            val q = queue[record.id]
            runCatching { storage.db().scans().put(ScanRow.from(merged, q?.qrToken, q?.hash)) }
                .onFailure { Log.e(TAG, "could not persist scan log", it) }
            show(merged)
            prune()
        }
        recount()
        if (record.sync == SyncStatus.PENDING && connectivity.online.value) syncNow()
    }

    /** Same id → the queue row written by [recordAdmission] gains the display fields; its sync state wins. */
    private fun merged(record: ScanRecord): ScanRecord {
        val existing = _records.value.firstOrNull { it.id == record.id } ?: return record
        return record.copy(sync = existing.sync, conflict = existing.conflict ?: record.conflict)
    }

    private fun show(record: ScanRecord) {
        _records.update { list -> capped(listOf(record) + list.filter { it.id != record.id }, KEEP) }
    }

    private fun prune() {
        runCatching { storage.existing()?.scans()?.prune(KEEP) }.onFailure { Log.w(TAG, "prune failed", it) }
    }

    // --- SyncEngine --------------------------------------------------------------------------------

    override fun syncNow() {
        synchronized(lock) { startSync() }
    }

    /**
     * WorkManager's pass: nothing to do without an open event (closed = wiped; access lost = the
     * server refuses this device, and the rows stay as the record of who got in); otherwise sync and
     * wait for that pass, then retry later if anything is still queued.
     */
    override suspend fun syncInBackground(): BackgroundSync {
        if (session.state.value !is GateSession.Open) return BackgroundSync.DONE
        if (_state.value.pending == 0) return BackgroundSync.DONE
        if (!connectivity.online.value) return BackgroundSync.RETRY
        val job = synchronized(lock) { startSync() }
        job?.join()
        return if (_state.value.pending == 0) BackgroundSync.DONE else BackgroundSync.RETRY
    }

    /** The running pass, a new one, or `null` when offline / no open event. Caller holds [lock]. */
    private fun startSync(): Job? {
        syncJob?.takeIf { it.isActive }?.let { return it }
        if (!connectivity.online.value) return null
        val open = session.state.value as? GateSession.Open ?: return null
        return scope.launch {
            _state.update { it.copy(syncing = true) }
            try {
                while (true) {
                    val batch = synchronized(lock) {
                        _records.value.filter { it.sync == SyncStatus.PENDING && queue[it.id] != null }
                            .sortedBy { it.at }.take(MAX_BATCH)
                    }
                    if (batch.isEmpty()) break
                    val request = ScanBatchRequestDto(
                        eventId = open.event.id,
                        deviceId = identity.deviceId,
                        clockOffsetMs = clock.offsetMs,
                        scans = batch.map { r ->
                            ScanBatchEntryDto(
                                clientScanId = r.id,
                                qrToken = queue.getValue(r.id).qrToken,
                                scannedAt = r.at.toString(),
                                localVerdict = ScanResultDto.ALLOWED,
                                gate = r.gate?.take(MAX_GATE),
                            )
                        },
                    )
                    when (val result = api.batch(request)) {
                        is ApiResult.Ok -> {
                            clock.observe(result.serverDate)
                            val outcomes = BatchMapper.outcomes(batch.map { it.id }, result.value)
                            apply(outcomes)
                            // Something stayed queued on the server's say-so: don't spin on it.
                            if (outcomes.any { it is BatchOutcome.Retry }) break
                        }
                        // 401 already flipped the session to access-lost; anything else, try later.
                        else -> {
                            Log.w(TAG, "batch sync failed: $result")
                            break
                        }
                    }
                }
            } finally {
                _state.update { it.copy(syncing = false) }
                recount()
            }
        }.also { syncJob = it }
    }

    private fun apply(outcomes: List<BatchOutcome>) {
        val byId = outcomes.associateBy { it.scanId }
        synchronized(lock) {
            _records.update { list ->
                list.map { r ->
                    when (val o = byId[r.id]) {
                        is BatchOutcome.Accepted -> r.copy(sync = SyncStatus.SYNCED)
                        // Online wins, retroactively: someone else got in on this ticket first.
                        is BatchOutcome.Conflict -> r.copy(
                            sync = SyncStatus.CONFLICT,
                            reason = o.reason ?: DenyReason.ALREADY_USED,
                            conflict = Conflict(o.winnerAt ?: r.at, o.winnerGate),
                        )
                        is BatchOutcome.Retry, null -> r
                    }
                }
            }
            // A settled row no longer needs its token — keep raw QR data on the device no longer
            // than the queue needs it.
            outcomes.filter { it !is BatchOutcome.Retry }.forEach { queue.remove(it.scanId) }
            val settled = _records.value.filter { byId[it.id] != null && byId[it.id] !is BatchOutcome.Retry }
            runCatching {
                // Token cleared with the settle: raw QR data stays on the device no longer than the queue needs it.
                storage.db().scans().putAll(settled.map { ScanRow.from(it, qrToken = null, entryHash = null) })
            }.onFailure { Log.e(TAG, "could not persist sync results", it) }
            _state.update { it.copy(lastSyncedAt = Instant.now()) }
        }
    }

    private fun recount() {
        val list = _records.value
        _state.update {
            it.copy(
                pending = list.count { r -> r.sync == SyncStatus.PENDING },
                conflicts = list.count { r -> r.sync == SyncStatus.CONFLICT },
            )
        }
    }

    /** Close-event wipe of what this holds in memory; the rows go with the database ([GateStorage.destroy]). */
    fun wipe() {
        syncJob?.cancel()
        scheduler.cancel()
        synchronized(lock) {
            queue.clear()
            _records.value = emptyList()
        }
        _state.value = SyncState()
    }

    // --- persistence -------------------------------------------------------------------------------

    private fun load() {
        val rows = runCatching { storage.existing()?.scans()?.all() }
            .onFailure { Log.e(TAG, "could not read scan log", it) }.getOrNull() ?: return
        val records = rows.mapNotNull { r ->
            runCatching { r.toRecord() }.getOrNull()?.also { if (r.qrToken != null) queue[r.clientScanId] = Queued(r.qrToken, r.entryHash) }
        }
        _records.value = capped(records, KEEP)
        recount()
    }

    private data class Queued(val qrToken: String, val hash: String?)

    private companion object {
        const val TAG = "LiveScanStore"
        const val KEEP = 200
        const val MAX_BATCH = 500
        const val MAX_GATE = 80
        const val RECONNECT_SETTLE_MS = 1_500L
        const val PERIODIC_MS = 30_000L
    }
}

/** Newest first; every queued row, plus the newest [keep] of the rest. */
internal fun capped(all: List<ScanRecord>, keep: Int = 200): List<ScanRecord> {
    val sorted = all.sortedByDescending { it.at }
    val pending = sorted.filter { it.sync == SyncStatus.PENDING }
    val other = sorted.filter { it.sync != SyncStatus.PENDING }.take(keep)
    return (pending + other).sortedByDescending { it.at }
}

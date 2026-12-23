package com.passlify.gate.live

import kotlinx.coroutines.withContext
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
import java.util.concurrent.Callable
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
class LiveScanStore internal constructor(
    private val api: GateApiClient,
    private val manifest: LiveTicketManifest,
    private val session: SessionStore,
    private val connectivity: Connectivity,
    private val identity: DeviceIdentity,
    private val clock: ServerClock,
    private val storage: GateStorage,
    private val scope: AppScope,
    private val scheduler: SyncScheduler,
    /**
     * The IO dispatcher: the unsynced-count hint is written and a deferred queue read runs there. A constructor
     * parameter so it is set before `init` (RVF-F35).
     */
    private val hintDispatcher: CoroutineDispatcher,
) : ScanRecorder, ScanJournal, SyncEngine {

    @Inject constructor(
        api: GateApiClient,
        manifest: LiveTicketManifest,
        session: SessionStore,
        connectivity: Connectivity,
        identity: DeviceIdentity,
        clock: ServerClock,
        storage: GateStorage,
        scope: AppScope,
        scheduler: SyncScheduler,
    ) : this(api, manifest, session, connectivity, identity, clock, storage, scope, scheduler, Dispatchers.IO)

    private val lock = Any()

    /** Newest first. */
    private val _records = MutableStateFlow<List<ScanRecord>>(emptyList())
    override val records: StateFlow<List<ScanRecord>> = _records.asStateFlow()

    /** What sync needs and the log doesn't show: the token to resend, the hash for the overlay. */
    private val queue = HashMap<String, Queued>()

    private val _state = MutableStateFlow(SyncState(loaded = false))
    override val state: StateFlow<SyncState> = _state.asStateFlow()

    @Volatile private var syncJob: Job? = null

    /**
     * Whether the stored log and queue are in memory. Not while storage is unavailable at start, nor after
     * a failed read — then retried on the next session change, sync or tick (RV2-F03).
     */
    @Volatile private var loaded = false

    init {
        ensureLoaded()
        // Storage that was unavailable at start became available (a retry): load the queue now, so it
        // counts as pending, syncs, and guards the close.
        scope.launch {
            // The read runs on the IO dispatcher, never the main thread (LAST-F21).
            session.state.collect { if (it is GateSession.Open || it is GateSession.AccessLost) withContext(hintDispatcher) { ensureLoaded() } }
        }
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
                withContext(hintDispatcher) { ensureLoaded() } // off the main thread (OFF-CR-18)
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
            val local = db.runInTransaction(
                Callable {
                    db.scans().put(ScanRow.from(record, admission.qrToken, hash))
                    hash?.let { manifest.persistLocal(it, admission.at, admission.gate, confirmed = false) }
                },
            )
            // Committed: only now may the overlay say "used" (CR-69).
            if (hash != null && local != null) manifest.commitLocal(hash, local)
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

    /** Only the operator's own "Try again" counts toward the close-anyway threshold (VER nit). */
    override fun reload(byOperator: Boolean): Boolean = ensureLoaded(countFailure = byOperator)

    override fun syncNow() {
        synchronized(lock) { startSync() }
    }

    /**
     * WorkManager's pass: nothing to do without an open event (closed = wiped; access lost = the
     * server refuses this device, and the rows stay as the record of who got in); otherwise sync and
     * wait for that pass, then retry later if anything is still queued.
     */
    override suspend fun syncInBackground(): BackgroundSync {
        // Woken by WorkManager while the event database couldn't be opened: try once; if it still can't
        // be, come back later — never report done with admissions still on the phone (VER-CR-21).
        if (session.state.value is GateSession.StorageUnavailable) session.retryStorage(byOperator = false)
        if (session.state.value is GateSession.StorageUnavailable) return BackgroundSync.RETRY
        if (session.state.value !is GateSession.Open) return BackgroundSync.DONE
        if (!ensureLoaded()) return BackgroundSync.RETRY
        if (_state.value.pending == 0) return BackgroundSync.DONE
        if (!connectivity.online.value) return BackgroundSync.RETRY
        val job = synchronized(lock) { startSync() }
        job?.join()
        return if (_state.value.pending == 0) BackgroundSync.DONE else BackgroundSync.RETRY
    }

    /** The running pass, a new one, or `null` when offline / no open event. Caller holds [lock]. */
    private fun startSync(): Job? {
        syncJob?.takeIf { it.isActive }?.let { return it }
        if (!loaded) {
            // Never read the stored queue here: this runs on the main thread (log() → syncNow) under the
            // lock the scan path takes. Read it on IO, then sync (OFF-CR-18).
            scope.launch(hintDispatcher) { if (ensureLoaded()) syncNow() }
            return null
        }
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
        val pending = list.count { r -> r.sync == SyncStatus.PENDING }
        _state.update { it.copy(pending = pending, conflicts = list.count { r -> r.sync == SyncStatus.CONFLICT }) }
        // Kept outside the database for the "start clean" warning (only a complete count) — written on
        // an IO thread, never on the scan path; the write takes the latest count (RV3-F7).
        if (loaded) scope.launch(hintDispatcher) {
            runCatching { storage.recordUnsynced { _state.value.pending } }
        }
    }

    /** Close-event wipe of what this holds in memory; the rows go with the database ([GateStorage.destroy]). */
    fun wipe() {
        syncJob?.cancel()
        scheduler.cancel()
        synchronized(lock) {
            queue.clear()
            _records.value = emptyList()
            // Memory now equals the deleted database: loaded, so the next event's first failed read shows
            // as "couldn't be read" instead of a silently refused close (VER-CR-25).
            loaded = true
        }
        _state.value = SyncState()
    }

    // --- persistence -------------------------------------------------------------------------------

    /** Loads the stored log and queue once; `false` while storage is unavailable or the read fails. */
    private fun ensureLoaded(countFailure: Boolean = false): Boolean {
        if (loaded) return true
        if (session.state.value is GateSession.StorageUnavailable) return false
        // The full read happens outside [lock], which the scan path takes (OFF-CR-18).
        val rows = try {
            storage.existing()?.scans()?.all().orEmpty()
        } catch (e: Exception) {
            Log.e(TAG, "could not read scan log — will retry", e)
            // Counted, with the count remembered outside the database: after a few failures the close
            // dialog / access-lost screen offer a confirmed "close anyway" (RVF-F30).
            val hint = runCatching { storage.unsyncedHint() }.getOrNull()
            _state.update { it.copy(loadFailures = it.loadFailures + if (countFailure) 1 else 0, unsyncedHint = hint) }
            return false
        }
        synchronized(lock) {
            if (loaded) return true
            val stored = rows.mapNotNull { r ->
                runCatching { r.toRecord() }.getOrNull()?.also { if (r.qrToken != null) queue[r.clientScanId] = Queued(r.qrToken, r.entryHash) }
            }
            // Records made in memory meanwhile were written first, so the stored row is the durable truth
            // (sync state, conflict). But a display write may have failed while memory kept the name and
            // tier: then keep memory's display fields (RVF-F38). Records only in memory are kept as they are.
            val inMemory = _records.value.associateBy { it.id }
            val merged = stored.map { row -> inMemory[row.id]?.let { mem -> withDisplay(row, mem) } ?: row }
            val ids = stored.map { it.id }.toSet()
            _records.value = capped(merged + _records.value.filter { it.id !in ids }, KEEP)
            loaded = true
            _state.update { it.copy(loaded = true, loadFailures = 0, unsyncedHint = null) }
        }
        recount()
        return true
    }

    /** [stored]'s durable fields, with [memory]'s display fields where the stored row has none. */
    private fun withDisplay(stored: ScanRecord, memory: ScanRecord): ScanRecord =
        if (stored.attendeeName == null && stored.tierName == null && (memory.attendeeName != null || memory.tierName != null)) {
            memory.copy(sync = stored.sync, conflict = stored.conflict ?: memory.conflict)
        } else {
            stored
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

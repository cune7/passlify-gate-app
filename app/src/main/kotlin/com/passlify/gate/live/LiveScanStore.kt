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
import com.passlify.gate.scan.Conflict
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.scan.SyncStatus
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.storage.SecureStore
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * This device's scan log and its offline queue — one list, persisted encrypted, wiped on close.
 *
 * **Queue before you show green:** [recordAdmission] runs inside the scan pipeline, before the
 * provisional verdict exists, and writes the queue row to disk synchronously. If that write fails
 * it throws, and the pipeline turns the scan into "didn't complete" — never a green screen.
 *
 * Sync (`POST /scan/batch`, DEP-027) runs by itself on reconnect, every half minute while anything
 * is queued, and on "sync now". Idempotent on `clientScanId`, so a flaky connection can resend a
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
    private val store: SecureStore,
    private val scope: AppScope,
) : ScanRecorder, ScanJournal, SyncEngine {

    private val lock = Any()

    /** Newest first. */
    private val _records = MutableStateFlow<List<ScanRecord>>(emptyList())
    override val records: StateFlow<List<ScanRecord>> = _records.asStateFlow()

    /** What sync needs and the log doesn't show: the token to resend, the hash for the overlay. */
    private val queue = HashMap<String, Queued>()
    private val confirmed = HashMap<String, Confirmed>()

    private val _state = MutableStateFlow(SyncState())
    override val state: StateFlow<SyncState> = _state.asStateFlow()

    private var syncJob: Job? = null

    init {
        load()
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
            queue[admission.scanId] = Queued(admission.qrToken, hash)
            upsert(
                ScanRecord(
                    id = admission.scanId, at = admission.at, gate = admission.gate,
                    kind = ScanRecord.Kind.ADMITTED_OFFLINE, sync = SyncStatus.PENDING,
                ),
            )
            persistOrThrow()
        }
        hash?.let { manifest.markLocal(it, admission.at, admission.gate, confirmed = false) }
        recount()
    }

    override fun recordConfirmed(ticketId: String, gate: String?, at: Instant) {
        val hash = manifest.hashOf(ticketId) ?: return
        manifest.markLocal(hash, at, gate, confirmed = true)
        synchronized(lock) {
            confirmed[hash] = Confirmed(at.toString(), gate)
            persistQuietly()
        }
    }

    // --- ScanJournal -------------------------------------------------------------------------------

    override fun log(record: ScanRecord) {
        synchronized(lock) {
            upsert(record)
            persistQuietly()
        }
        recount()
        if (record.sync == SyncStatus.PENDING && connectivity.online.value) syncNow()
    }

    /** Same id → the queue row written by [recordAdmission] gains the display fields; its sync state wins. */
    private fun upsert(record: ScanRecord) {
        _records.update { list ->
            val existing = list.firstOrNull { it.id == record.id }
            val merged = if (existing == null) record else record.copy(sync = existing.sync, conflict = existing.conflict ?: record.conflict)
            val rest = list.filter { it.id != record.id }
            val all = (listOf(merged) + rest).sortedByDescending { it.at }
            // Keep every queued row; cap the rest.
            val pending = all.filter { it.sync == SyncStatus.PENDING }
            val other = all.filter { it.sync != SyncStatus.PENDING }.take(KEEP)
            (pending + other).sortedByDescending { it.at }
        }
    }

    // --- SyncEngine --------------------------------------------------------------------------------

    override fun syncNow() {
        if (syncJob?.isActive == true || !connectivity.online.value) return
        val open = session.state.value as? GateSession.Open ?: return
        syncJob = scope.launch {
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
        }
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
            persistQuietly()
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

    /** Close-event wipe. */
    fun wipe() {
        syncJob?.cancel()
        synchronized(lock) {
            queue.clear()
            confirmed.clear()
            _records.value = emptyList()
            store.delete(FILE)
        }
        _state.value = SyncState()
    }

    // --- persistence -------------------------------------------------------------------------------

    private fun persistOrThrow() {
        store.writeText(FILE, JSON.encodeToString(Persisted.serializer(), snapshot()))
    }

    private fun persistQuietly() {
        runCatching { persistOrThrow() }.onFailure { Log.e(TAG, "could not persist scan log", it) }
    }

    private fun snapshot() = Persisted(
        records = _records.value.map { r ->
            PRecord(
                id = r.id, at = r.at.toString(), gate = r.gate, kind = r.kind.name, reason = r.reason?.name,
                name = r.attendeeName, tier = r.tierName, serial = r.serialSuffix,
                firstAt = r.firstUsedAt?.toString(), firstGate = r.firstGate, sync = r.sync.name,
                conflictAt = r.conflict?.winnerAt?.toString(), conflictGate = r.conflict?.winnerGate,
                qr = queue[r.id]?.qrToken, h = queue[r.id]?.hash,
            )
        },
        confirmed = confirmed.toMap(),
    )

    private fun load() {
        val p = store.readText(FILE)?.let { runCatching { JSON.decodeFromString(Persisted.serializer(), it) }.getOrNull() } ?: return
        val now = Instant.now()
        _records.value = p.records.mapNotNull { r ->
            runCatching {
                if (r.qr != null) queue[r.id] = Queued(r.qr, r.h)
                ScanRecord(
                    id = r.id, at = Instant.parse(r.at), gate = r.gate, kind = ScanRecord.Kind.valueOf(r.kind),
                    reason = r.reason?.let(DenyReason::valueOf), attendeeName = r.name, tierName = r.tier, serialSuffix = r.serial,
                    firstUsedAt = r.firstAt?.let(Instant::parse), firstGate = r.firstGate, sync = SyncStatus.valueOf(r.sync),
                    conflict = r.conflictAt?.let { Conflict(Instant.parse(it), r.conflictGate) },
                )
            }.getOrNull()
        }
        confirmed.putAll(p.confirmed)
        // Rebuild the manifest's local overlay, so a restart doesn't forget who this phone let in.
        p.records.filter { it.h != null && it.kind == ScanRecord.Kind.ADMITTED_OFFLINE.name }.forEach {
            manifest.markLocal(it.h!!, runCatching { Instant.parse(it.at) }.getOrDefault(now), it.gate, confirmed = false)
        }
        p.confirmed.forEach { (h, c) -> manifest.markLocal(h, runCatching { Instant.parse(c.at) }.getOrDefault(now), c.gate, confirmed = true) }
        recount()
    }

    private data class Queued(val qrToken: String, val hash: String?)

    @Serializable
    private data class Confirmed(val at: String, val gate: String? = null)

    @Serializable
    private data class Persisted(val records: List<PRecord>, val confirmed: Map<String, Confirmed> = emptyMap())

    @Serializable
    private data class PRecord(
        val id: String,
        val at: String,
        val gate: String? = null,
        val kind: String,
        val reason: String? = null,
        val name: String? = null,
        val tier: String? = null,
        val serial: String? = null,
        val firstAt: String? = null,
        val firstGate: String? = null,
        val sync: String,
        val conflictAt: String? = null,
        val conflictGate: String? = null,
        /** Raw QR token — only while the row is queued. */
        val qr: String? = null,
        /** Salted manifest hash, never the ticket id. */
        val h: String? = null,
    )

    private companion object {
        const val TAG = "LiveScanStore"
        const val FILE = "scans.bin"
        const val KEEP = 200
        const val MAX_BATCH = 500
        const val MAX_GATE = 80
        const val RECONNECT_SETTLE_MS = 1_500L
        const val PERIODIC_MS = 30_000L
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

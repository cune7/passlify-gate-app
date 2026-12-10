package com.passlify.gate.demo

import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.scan.SyncStatus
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

/**
 * ⚠️ **DEMO ONLY — replaced in P3 by the Room `scan_queue` and `POST /scan/batch` (DEP-027).**
 *
 * The demo night's scan log and offline queue. Sync behaves like the real thing will: it runs by
 * itself on reconnect, never blocks a scan, and replays the queue first-`scannedAt`-wins — so one
 * of the seven queued admits comes back as a **conflict** (Glavni ulaz B got there first).
 */
@Singleton
class DemoScanJournal @Inject constructor(
    private val world: DemoWorld,
    private val connectivity: DemoConnectivity,
) : ScanJournal, SyncEngine {

    private val _records = MutableStateFlow(world.data.journal.toList())
    override val records: StateFlow<List<ScanRecord>> = _records.asStateFlow()

    private val _state = MutableStateFlow(SyncState())
    override val state: StateFlow<SyncState> = _state.asStateFlow()

    private var syncJob: Job? = null

    init {
        world.onReset {
            syncJob?.cancel()
            _records.value = world.data.journal.toList()
            _state.value = SyncState(lastSyncedAt = world.data.lastSyncedAt)
            recount()
        }
        _state.value = SyncState(lastSyncedAt = world.data.lastSyncedAt)
        recount()
        world.scope.launch {
            connectivity.online.collect { online ->
                // Reconnect → sync by itself. A short settle, like a real network coming back.
                if (online && _state.value.pending > 0) {
                    delay(RECONNECT_SETTLE_MS)
                    syncNow()
                }
            }
        }
    }

    override fun log(record: ScanRecord) {
        _records.update { (listOf(record) + it).take(KEEP) }
        recount()
        if (record.sync == SyncStatus.PENDING && connectivity.online.value) syncNow()
    }

    override fun syncNow() {
        if (syncJob?.isActive == true || !connectivity.online.value) return
        syncJob = world.scope.launch {
            _state.update { it.copy(syncing = true) }
            delay(SYNC_MS)
            if (!connectivity.online.value) {
                _state.update { it.copy(syncing = false) }
                return@launch
            }
            val conflicts = world.data.conflictsOnSync
            _records.update { list ->
                list.map { r ->
                    if (r.sync != SyncStatus.PENDING) r
                    else conflicts[r.id]?.let { r.copy(sync = SyncStatus.CONFLICT, conflict = it) }
                        ?: r.copy(sync = SyncStatus.SYNCED)
                }
            }
            _state.update { it.copy(syncing = false, lastSyncedAt = Instant.now()) }
            recount()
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

    private companion object {
        const val KEEP = 200
        const val SYNC_MS = 1_400L
        const val RECONNECT_SETTLE_MS = 1_200L
    }
}

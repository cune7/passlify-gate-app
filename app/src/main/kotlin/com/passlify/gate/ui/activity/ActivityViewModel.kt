package com.passlify.gate.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passlify.gate.api.ServerScanRow
import com.passlify.gate.scan.ScanHistory
import com.passlify.gate.scan.SyncStatus
import kotlinx.coroutines.launch
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.session.Connectivity
import com.passlify.gate.ui.ActivityTab
import com.passlify.gate.ui.GateNavigator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** This phone's scans and its sync queue. Read-only apart from "sync now"; nothing here exports. */
@HiltViewModel
class ActivityViewModel @Inject constructor(
    journal: ScanJournal,
    private val sync: SyncEngine,
    connectivity: Connectivity,
    navigator: GateNavigator,
    private val history: ScanHistory,
) : ViewModel() {
    val records: StateFlow<List<ScanRecord>> = journal.records
    val syncState: StateFlow<SyncState> = sync.state
    val online: StateFlow<Boolean> = connectivity.online
    val tab: MutableStateFlow<ActivityTab> = navigator.activityTab
    val filter = MutableStateFlow(LogFilter.ALL)

    fun syncNow() = sync.syncNow()

    val server = MutableStateFlow<ServerLog>(ServerLog.Loading)

    fun loadServer(eventId: String, gate: String?) {
        server.value = ServerLog.Loading
        viewModelScope.launch {
            server.value = history.load(eventId, gate).fold(
                onSuccess = { rows -> ServerLog.Loaded(rows.map(::toRecord).sortedByDescending { it.at }) },
                onFailure = { ServerLog.Failed },
            )
        }
    }

    /** Server rows render exactly like local ones; a conflict row is flagged the same way. */
    private fun toRecord(r: ServerScanRow) = ScanRecord(
        id = "server-${r.id}",
        at = r.at ?: java.time.Instant.EPOCH,
        gate = r.gate,
        kind = if (r.allowed) ScanRecord.Kind.ADMITTED else ScanRecord.Kind.REFUSED,
        reason = r.reason,
        attendeeName = r.attendeeName,
        tierName = r.tierName,
        serialSuffix = r.serialSuffix,
        sync = when {
            r.conflict -> SyncStatus.CONFLICT
            r.offlineSync -> SyncStatus.SYNCED
            else -> SyncStatus.NOT_QUEUED
        },
    )
}

sealed interface ServerLog {
    data object Loading : ServerLog
    data object Failed : ServerLog
    data class Loaded(val rows: List<ScanRecord>) : ServerLog
}

enum class LogFilter { ALL, ADMITTED, REFUSED, PROBLEMS }

fun LogFilter.matches(r: ScanRecord): Boolean = when (this) {
    LogFilter.ALL -> true
    LogFilter.ADMITTED -> r.kind == ScanRecord.Kind.ADMITTED || r.kind == ScanRecord.Kind.ADMITTED_OFFLINE
    LogFilter.REFUSED -> r.kind == ScanRecord.Kind.REFUSED
    LogFilter.PROBLEMS -> r.isProblem
}

package com.passlify.gate.ui.activity

import androidx.lifecycle.ViewModel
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
) : ViewModel() {
    val records: StateFlow<List<ScanRecord>> = journal.records
    val syncState: StateFlow<SyncState> = sync.state
    val online: StateFlow<Boolean> = connectivity.online
    val tab: MutableStateFlow<ActivityTab> = navigator.activityTab
    val filter = MutableStateFlow(LogFilter.ALL)

    fun syncNow() = sync.syncNow()
}

enum class LogFilter { ALL, ADMITTED, REFUSED, PROBLEMS }

fun LogFilter.matches(r: ScanRecord): Boolean = when (this) {
    LogFilter.ALL -> true
    LogFilter.ADMITTED -> r.kind == ScanRecord.Kind.ADMITTED || r.kind == ScanRecord.Kind.ADMITTED_OFFLINE
    LogFilter.REFUSED -> r.kind == ScanRecord.Kind.REFUSED
    LogFilter.PROBLEMS -> r.isProblem
}

package com.passlify.gate.demo

import com.passlify.gate.api.ServerScanRow
import com.passlify.gate.scan.ScanHistory
import com.passlify.gate.scan.ScanRecord
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/** ⚠️ DEMO ONLY. "The server's log" is this phone's settled scans — which is what a gate token sees. */
@Singleton
class DemoScanHistory @Inject constructor(private val journal: DemoScanJournal) : ScanHistory {
    override suspend fun load(eventId: String, gate: String?): Result<List<ServerScanRow>> {
        delay(300)
        return Result.success(
            journal.records.value.filter { it.kind == ScanRecord.Kind.ADMITTED || it.kind == ScanRecord.Kind.REFUSED }.map {
                ServerScanRow(
                    id = it.id, at = it.at, allowed = it.kind == ScanRecord.Kind.ADMITTED, reason = it.reason, gate = it.gate,
                    offlineSync = false, conflict = false, attendeeName = it.attendeeName, tierName = it.tierName,
                    serialSuffix = it.serialSuffix, scannedByName = null,
                )
            },
        )
    }
}

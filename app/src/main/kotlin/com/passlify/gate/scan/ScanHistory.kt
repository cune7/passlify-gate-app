package com.passlify.gate.scan

import com.passlify.gate.api.ServerScanRow

/**
 * The server's scan log for this event (`GET /events/{id}/scans`, DEP-028). With a gate token the
 * backend returns this device's scans only. Read-only, on demand, never cached — and, like
 * everything here, never exported.
 */
interface ScanHistory {
    suspend fun load(eventId: String, gate: String?): Result<List<ServerScanRow>>
}

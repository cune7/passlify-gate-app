package com.passlify.gate.live

import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.HistoryMapper
import com.passlify.gate.api.ServerScanRow
import com.passlify.gate.scan.ScanHistory
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiveScanHistory @Inject constructor(private val api: GateApiClient) : ScanHistory {
    override suspend fun load(eventId: String, gate: String?): Result<List<ServerScanRow>> =
        when (val r = api.scans(eventId, size = PAGE)) {
            is ApiResult.Ok -> Result.success(r.value.content.orEmpty().mapNotNull(HistoryMapper::toRow))
            is ApiResult.HttpError -> Result.failure(IOException("HTTP ${r.status} ${r.problem?.code.orEmpty()}"))
            is ApiResult.NetworkError -> Result.failure(r.cause)
            is ApiResult.DecodeError -> Result.failure(IOException("unreadable", r.cause))
        }

    private companion object {
        const val PAGE = 100
    }
}

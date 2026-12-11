package com.passlify.gate.live

import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.ScanMapper
import com.passlify.gate.api.dto.ScanRequestDto
import com.passlify.gate.domain.QrToken
import com.passlify.gate.scan.ScanServer
import com.passlify.gate.scan.ServerAnswer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * `POST /api/v1/scan` — the authority whenever it can be reached. **Online wins.**
 *
 * HTTP 200 is a verdict, ALLOWED or DENIED, and nothing else is. Every other outcome — timeout, 5xx,
 * 403/404, a body we can't read — is [ServerAnswer.Unreachable] and the scan falls back to the
 * manifest. The single exception is a 401: the device itself was refused, and the session blocks.
 */
@Singleton
class LiveScanServer @Inject constructor(
    private val api: GateApiClient,
    private val clock: ServerClock,
) : ScanServer {

    override suspend fun scan(token: QrToken, eventId: String, gate: String?): ServerAnswer =
        when (val r = api.scan(ScanRequestDto(qrToken = token.raw, eventId = eventId, gate = gate?.take(MAX_GATE)))) {
            is ApiResult.Ok -> {
                clock.observe(r.serverDate)
                ServerAnswer.Answered(ScanMapper.toVerdict(r.value))
            }
            is ApiResult.HttpError -> if (r.status == 401) ServerAnswer.AccessLost else ServerAnswer.Unreachable
            is ApiResult.NetworkError, is ApiResult.DecodeError -> ServerAnswer.Unreachable
        }

    private companion object {
        const val MAX_GATE = 80
    }
}

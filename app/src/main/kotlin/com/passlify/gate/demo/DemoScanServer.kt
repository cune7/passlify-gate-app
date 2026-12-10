package com.passlify.gate.demo

import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.QrToken
import com.passlify.gate.domain.ScannedTicket
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.domain.Verdict
import com.passlify.gate.scan.ScanServer
import com.passlify.gate.scan.ServerAnswer
import java.time.Instant
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/**
 * ⚠️ **DEMO ONLY — replaced by the Retrofit `POST /api/v1/scan` client.**
 *
 * Plays the backend's `ScanService` against the demo night: unreachable while the demo is
 * offline, and otherwise the same rules in the same order (signature → membership → void →
 * used → validity). It "verifies" the signature by comparing against a fixed demo string —
 * the device never holds the real QR secret, and neither does this.
 */
@Singleton
class DemoScanServer @Inject constructor(
    private val connectivity: DemoConnectivity,
    private val manifest: DemoTicketManifest,
) : ScanServer {

    override suspend fun scan(token: QrToken, eventId: String, gate: String?): ServerAnswer {
        delay(LATENCY_MS)
        if (!connectivity.online.value) return ServerAnswer.Unreachable

        val signature = token.raw.substringAfter('.', "")
            .let { runCatching { String(Base64.getUrlDecoder().decode(it)) }.getOrNull() }
        if (signature != DemoDataset.GOOD_SIGNATURE) {
            return ServerAnswer.Answered(Verdict.Denied(DenyReason.BAD_SIGNATURE))
        }

        val entry = manifest.lookup(token.ticketId)
            ?: return ServerAnswer.Answered(
                Verdict.Denied(DenyReason.NOT_FOUND, ScannedTicket(serialSuffix = token.serialSuffix)),
            )
        val ticket = ScannedTicket(
            ticketId = token.ticketId,
            serialSuffix = entry.serialSuffix,
            ticketTypeName = entry.ticketTypeName,
            attendeeName = entry.attendeeName,
        )
        val verdict = when {
            entry.status == TicketStatus.VOID -> Verdict.Denied(DenyReason.VOID, ticket)
            entry.isUsed -> Verdict.Denied(
                DenyReason.ALREADY_USED,
                ticket.copy(firstUsedAt = entry.usedAt, firstGate = entry.usedGate),
            )
            entry.validFrom?.isAfter(Instant.now()) == true -> Verdict.Denied(DenyReason.OUTSIDE_VALIDITY, ticket)
            else -> Verdict.Allowed(ticket)
        }
        return ServerAnswer.Answered(verdict)
    }

    private companion object {
        const val LATENCY_MS = 260L
    }
}

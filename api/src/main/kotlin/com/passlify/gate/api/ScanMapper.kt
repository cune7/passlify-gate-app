package com.passlify.gate.api

import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.TicketInfoDto
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ScannedTicket
import com.passlify.gate.domain.Verdict
import java.time.Instant

/**
 * Turns a server response into the verdict the operator is shown.
 *
 * The one rule this file exists to enforce: a server `ALLOWED` becomes
 * [Verdict.Allowed] — **never** `AllowedProvisional`. Provisional means "decided locally,
 * pending sync", and mislabelling a confirmed admission as provisional would put it back in
 * the sync queue and re-send it.
 */
object ScanMapper {

    fun toVerdict(response: ScanResponseDto): Verdict {
        val ticket = response.ticket?.toDomain()

        return when (response.result) {
            ScanResultDto.ALLOWED -> Verdict.Allowed(ticket ?: ScannedTicket())

            ScanResultDto.DENIED -> Verdict.Denied(
                reason = response.reason?.toDomain() ?: DenyReason.NOT_FOUND,
                ticket = ticket,
            )

            // A 200 with no verdict is a contract violation, not an admission. Refusing is
            // the only safe reading — the alternative lets someone in on a malformed body.
            null -> Verdict.Denied(DenyReason.NOT_FOUND, ticket)
        }
    }

    private fun TicketInfoDto.toDomain() = ScannedTicket(
        ticketId = id,
        serialSuffix = serialNumber?.let(::serialSuffixOf),
        ticketTypeName = ticketTypeName,
        attendeeName = attendeeName,
        // On ALREADY_USED the backend puts the original admission in `firstUsedAt`; `usedAt`
        // is the ticket's own timestamp and is the sensible fallback.
        firstUsedAt = (firstUsedAt ?: usedAt)?.toInstantOrNull(),
        // DEP-030: the door they came through, which is what settles a dispute.
        firstGate = firstUsedGate?.takeIf { it.isNotBlank() },
    )

    private fun ScanDenyReasonDto.toDomain(): DenyReason = when (this) {
        ScanDenyReasonDto.ALREADY_USED -> DenyReason.ALREADY_USED
        ScanDenyReasonDto.VOID -> DenyReason.VOID
        ScanDenyReasonDto.WRONG_EVENT -> DenyReason.WRONG_EVENT
        ScanDenyReasonDto.BAD_SIGNATURE -> DenyReason.BAD_SIGNATURE
        ScanDenyReasonDto.NOT_FOUND -> DenyReason.NOT_FOUND
        ScanDenyReasonDto.OUTSIDE_VALIDITY -> DenyReason.OUTSIDE_VALIDITY
    }

    /** A timestamp we can't parse must not take down the door. */
    private fun String.toInstantOrNull(): Instant? = runCatching { Instant.parse(this) }.getOrNull()

}

/**
 * The part of a serial an operator reads back: the last dash-separated segment (`PASS-A1B2C3-002` →
 * `002`), which is exactly the manifest's `sn` — so a ticket shows the same suffix whether it was
 * decided online, offline or seen in the server log. Falls back to the last four characters.
 */
fun serialSuffixOf(serial: String): String? {
    val s = serial.trim().takeIf { it.isNotEmpty() } ?: return null
    return s.substringAfterLast('-').takeIf { it.isNotEmpty() && it.length < s.length } ?: s.takeLast(4)
}

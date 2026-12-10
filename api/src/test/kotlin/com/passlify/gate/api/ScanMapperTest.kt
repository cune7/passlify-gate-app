package com.passlify.gate.api

import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.TicketInfoDto
import com.passlify.gate.api.dto.TicketStatusDto
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.Verdict
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Instant
import org.junit.jupiter.api.Test

class ScanMapperTest {

    private fun ticket(
        serial: String? = "PASS-A1B2C3-0042",
        usedAt: String? = null,
        firstUsedAt: String? = null,
        firstUsedGate: String? = null,
    ) = TicketInfoDto(
        id = "t-1",
        serialNumber = serial,
        ticketTypeName = "VIP",
        attendeeName = "Marko Petrović",
        status = TicketStatusDto.USED,
        usedAt = usedAt,
        firstUsedAt = firstUsedAt,
        firstUsedGate = firstUsedGate,
    )

    @Test
    fun `a server ALLOWED is confirmed, never provisional`() {
        // The single most important line in this file. Provisional means "pending sync";
        // mislabelling a confirmed admission would put it back in the queue and re-send it.
        val verdict = ScanMapper.toVerdict(
            ScanResponseDto(result = ScanResultDto.ALLOWED, ticket = ticket()),
        )

        verdict.shouldBeInstanceOf<Verdict.Allowed>()
        verdict.ticket.attendeeName shouldBe "Marko Petrović"
        verdict.ticket.ticketTypeName shouldBe "VIP"
    }

    @Test
    fun `ALLOWED with no ticket body still admits rather than crashing`() {
        ScanMapper.toVerdict(ScanResponseDto(result = ScanResultDto.ALLOWED))
            .shouldBeInstanceOf<Verdict.Allowed>()
    }

    @Test
    fun `every wire deny reason maps to its domain counterpart`() {
        ScanDenyReasonDto.entries.forEach { wire ->
            val verdict = ScanMapper.toVerdict(
                ScanResponseDto(result = ScanResultDto.DENIED, reason = wire),
            ).shouldBeInstanceOf<Verdict.Denied>()

            verdict.reason.name shouldBe wire.name
        }
    }

    @Test
    fun `a 200 with no result is refused, not admitted`() {
        // A malformed body must never open a door. Refusing is the only safe reading.
        ScanMapper.toVerdict(ScanResponseDto())
            .shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.NOT_FOUND
    }

    @Test
    fun `DENIED with no reason is still a refusal`() {
        ScanMapper.toVerdict(ScanResponseDto(result = ScanResultDto.DENIED))
            .shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.NOT_FOUND
    }

    @Test
    fun `firstUsedAt wins over usedAt — it is when the holder actually got in`() {
        val verdict = ScanMapper.toVerdict(
            ScanResponseDto(
                result = ScanResultDto.DENIED,
                reason = ScanDenyReasonDto.ALREADY_USED,
                ticket = ticket(
                    usedAt = "2026-09-18T19:30:00Z",
                    firstUsedAt = "2026-09-18T18:18:02Z",
                ),
            ),
        ).shouldBeInstanceOf<Verdict.Denied>()

        verdict.ticket?.firstUsedAt shouldBe Instant.parse("2026-09-18T18:18:02Z")
    }

    @Test
    fun `usedAt is the fallback when firstUsedAt is absent`() {
        val verdict = ScanMapper.toVerdict(
            ScanResponseDto(
                result = ScanResultDto.DENIED,
                reason = ScanDenyReasonDto.ALREADY_USED,
                ticket = ticket(usedAt = "2026-09-18T19:30:00Z"),
            ),
        ).shouldBeInstanceOf<Verdict.Denied>()

        verdict.ticket?.firstUsedAt shouldBe Instant.parse("2026-09-18T19:30:00Z")
    }

    @Test
    fun `an unparseable timestamp does not take down the door`() {
        val verdict = ScanMapper.toVerdict(
            ScanResponseDto(
                result = ScanResultDto.DENIED,
                reason = ScanDenyReasonDto.ALREADY_USED,
                ticket = ticket(firstUsedAt = "yesterday-ish"),
            ),
        ).shouldBeInstanceOf<Verdict.Denied>()

        verdict.ticket?.firstUsedAt.shouldBeNull()
        // …and the rest of the ticket still renders.
        verdict.ticket?.attendeeName shouldBe "Marko Petrović"
    }

    @Test
    fun `only the serial suffix is carried — nobody reads a full serial at a door`() {
        val verdict = ScanMapper.toVerdict(
            ScanResponseDto(result = ScanResultDto.ALLOWED, ticket = ticket()),
        ).shouldBeInstanceOf<Verdict.Allowed>()

        verdict.ticket.serialSuffix shouldBe "0042"
    }

    @Test
    fun `firstUsedGate becomes the first gate on ALREADY_USED (DEP-030)`() {
        val verdict = ScanMapper.toVerdict(
            ScanResponseDto(
                result = ScanResultDto.DENIED,
                reason = ScanDenyReasonDto.ALREADY_USED,
                ticket = ticket(firstUsedAt = "2026-09-18T18:18:02Z", firstUsedGate = "Glavni ulaz B"),
            ),
        ).shouldBeInstanceOf<Verdict.Denied>()

        verdict.ticket?.firstGate shouldBe "Glavni ulaz B"
    }

    @Test
    fun `a blank firstUsedGate is treated as unknown, not as a gate called nothing`() {
        val verdict = ScanMapper.toVerdict(
            ScanResponseDto(
                result = ScanResultDto.DENIED,
                reason = ScanDenyReasonDto.ALREADY_USED,
                ticket = ticket(firstUsedAt = "2026-09-18T18:18:02Z", firstUsedGate = " "),
            ),
        ).shouldBeInstanceOf<Verdict.Denied>()

        verdict.ticket?.firstGate.shouldBeNull()
    }
}

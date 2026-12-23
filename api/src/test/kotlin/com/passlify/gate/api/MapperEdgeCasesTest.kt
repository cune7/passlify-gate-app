package com.passlify.gate.api

import com.passlify.gate.api.dto.GateRedeemEventDto
import com.passlify.gate.api.dto.GateRedeemResponseDto
import com.passlify.gate.api.dto.GateScannerDto
import com.passlify.gate.api.dto.ManifestEntryDto
import com.passlify.gate.api.dto.ManifestTicketTypeDto
import com.passlify.gate.api.dto.ScanBatchResponseDto
import com.passlify.gate.api.dto.ScanBatchResultDto
import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanManifestResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.ScannableEventSummaryDto
import com.passlify.gate.api.dto.TicketInfoDto
import com.passlify.gate.api.dto.TicketScanResponseDto
import com.passlify.gate.api.dto.TicketStatusDto
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.TicketStatus
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.time.Instant
import org.junit.jupiter.api.Test

/** The mappers' less-travelled branches: absent, blank and unparseable fields must degrade safely. */
class MapperEdgeCasesTest {

    private val at = "2026-12-11T19:00:00Z"

    // --- manifest -------------------------------------------------------------------------------

    @Test
    fun `a manifest without event, version or salt is no manifest`() {
        ManifestMapper.toSnapshot(ScanManifestResponseDto(version = 1, salt = "s")).shouldBeNull()
        ManifestMapper.toSnapshot(ScanManifestResponseDto(eventId = "e", salt = "s")).shouldBeNull()
        ManifestMapper.toSnapshot(ScanManifestResponseDto(eventId = "e", version = 1, salt = " ")).shouldBeNull()
    }

    @Test
    fun `entries degrade safely - no hash dropped, unknown type and status, blanks and bad dates`() {
        val snap = ManifestMapper.toSnapshot(
            ScanManifestResponseDto(
                eventId = "e", version = 2, salt = "c2FsdA", full = false,
                ticketTypes = listOf(ManifestTicketTypeDto(id = null, name = "orphan"), ManifestTicketTypeDto(id = "tt", name = "Parter", validFrom = at, validUntil = "soon")),
                entries = listOf(
                    ManifestEntryDto(h = null, tt = "tt"),
                    ManifestEntryDto(h = " ", tt = "tt"),
                    ManifestEntryDto(h = "h1", tt = "tt", s = TicketStatusDto.USED, n = " ", sn = "", u = at, tokenHash = "  "),
                    ManifestEntryDto(h = "h2", tt = null, s = null),
                ),
            ),
        ).shouldNotBeNull()

        snap.full shouldBe false
        snap.removed.shouldBeEmpty()
        snap.entries.map { it.id } shouldBe listOf("h1", "h2")
        snap.entries[0].apply {
            status shouldBe TicketStatus.USED
            attendeeName.shouldBeNull()
            serialSuffix.shouldBeNull()
            tokenHash.shouldBeNull()
            serverUsedAt shouldBe Instant.parse(at)
            validFrom shouldBe Instant.parse(at)
            validUntil.shouldBeNull() // "soon" isn't a time — and doesn't take the manifest down
        }
        snap.entries[1].apply {
            status shouldBe TicketStatus.VOID // unknown status refuses
            ticketTypeName shouldBe "—"
            ticketTypeId shouldBe ""
        }
    }

    // --- batch ------------------------------------------------------------------------------------

    @Test
    fun `a batch answer for an id we didn't send, or with no id, is ignored and ours are retried`() {
        val out = BatchMapper.outcomes(
            listOf("a", "b"),
            ScanBatchResponseDto(results = listOf(ScanBatchResultDto(clientScanId = null, result = ScanResultDto.ALLOWED), ScanBatchResultDto(clientScanId = "zzz", result = ScanResultDto.ALLOWED))),
        )
        out shouldBe listOf(BatchOutcome.Retry("a", "no result"), BatchOutcome.Retry("b", "no result"))
        BatchMapper.outcomes(listOf("a"), ScanBatchResponseDto(results = null)) shouldBe listOf(BatchOutcome.Retry("a", "no result"))
    }

    @Test
    fun `a conflict falls back to the ticket's first use, and a blank gate is no gate`() {
        BatchMapper.outcome(
            ScanBatchResultDto(
                clientScanId = "a", result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.VOID,
                ticket = TicketInfoDto(firstUsedAt = at, firstUsedGate = " "),
            ),
        ) shouldBe BatchOutcome.Conflict("a", DenyReason.VOID, Instant.parse(at), null)
        BatchMapper.outcome(ScanBatchResultDto(clientScanId = "a", result = null)) shouldBe BatchOutcome.Retry("a", "no verdict")
        BatchMapper.outcome(ScanBatchResultDto(clientScanId = "a", result = ScanResultDto.ALLOWED, error = "E")) shouldBe BatchOutcome.Retry("a", "E")
        BatchMapper.outcome(ScanBatchResultDto(result = ScanResultDto.ALLOWED)) shouldBe BatchOutcome.Accepted("")
    }

    @Test
    fun `every server deny reason maps to its own`() {
        ScanDenyReasonDto.entries.map { it.toDomain().name } shouldBe ScanDenyReasonDto.entries.map { it.name }
    }

    // --- history ----------------------------------------------------------------------------------

    @Test
    fun `history rows - offline sync, conflict, device time first, and the operator's suffix`() {
        HistoryMapper.toRow(TicketScanResponseDto()).shouldBeNull()
        HistoryMapper.toRow(
            TicketScanResponseDto(
                id = "r", scannedAt = "2026-12-11T19:05:00Z", clientScannedAt = at, result = ScanResultDto.DENIED,
                reason = ScanDenyReasonDto.ALREADY_USED, gate = " ", source = "OFFLINE_SYNC", conflict = true,
                serialNumber = "PASS-A1B2C3-002", scannedByName = "Marko",
            ),
        )!!.apply {
            this.at shouldBe Instant.parse(this@MapperEdgeCasesTest.at)
            allowed shouldBe false
            reason shouldBe DenyReason.ALREADY_USED
            gate.shouldBeNull()
            offlineSync shouldBe true
            conflict shouldBe true
            serialSuffix shouldBe "002"
            scannedByName shouldBe "Marko"
        }
        HistoryMapper.toRow(TicketScanResponseDto(id = "r", scannedAt = at, result = ScanResultDto.ALLOWED, source = "ONLINE"))!!.apply {
            this.at shouldBe Instant.parse(this@MapperEdgeCasesTest.at)
            allowed shouldBe true
            offlineSync shouldBe false
            conflict shouldBe false
            serialSuffix.shouldBeNull()
        }
    }

    @Test
    fun `serial suffixes`() {
        serialSuffixOf("PASS-A1B2C3-002") shouldBe "002"
        serialSuffixOf("  ") shouldBe null
        serialSuffixOf("ABCDEFGH") shouldBe "EFGH"
        serialSuffixOf("PASS-") shouldBe "ASS-"
    }

    // --- events -------------------------------------------------------------------------------------

    @Test
    fun `the debug by-code event maps, and needs an id`() {
        EventMapper.toEvent(ScannableEventSummaryDto()).shouldBeNull()
        EventMapper.toEvent(
            ScannableEventSummaryDto(id = "e", publicId = "p", startsAt = at, endsAt = "never", venueName = "v", city = "Novi Sad", ticketsIssued = 12, status = "PUBLISHED"),
        )!!.apply {
            name shouldBe "—"
            startsAt shouldBe Instant.parse(at)
            endsAt.shouldBeNull()
            city shouldBe "Novi Sad"
            ticketsIssued shouldBe 12
        }
    }

    @Test
    fun `a redeem grant keeps the code id and drops a blank label`() {
        EventMapper.toGrant(
            GateRedeemResponseDto(deviceToken = "pgd", gateLabel = "  ", event = GateRedeemEventDto(id = "e"), scanner = GateScannerDto(codeId = "c1")),
        )!!.apply {
            gateLabel.shouldBeNull()
            codeId shouldBe "c1"
            event.name shouldBe "—"
            expiresAt.shouldBeNull()
        }
        EventMapper.toGrant(GateRedeemResponseDto(deviceToken = "pgd", event = GateRedeemEventDto(id = null))).shouldBeNull()
        EventMapper.toGrant(GateRedeemResponseDto(deviceToken = null, event = GateRedeemEventDto(id = "e"))).shouldBeNull()
    }

    @Test
    fun `the client's date parser takes RFC 1123 and nothing else`() {
        GateApiClient.parseHttpDate("Fri, 11 Dec 2026 19:00:00 GMT") shouldBe Instant.parse(at)
        GateApiClient.parseHttpDate("yesterday").shouldBeNull()
        GateApiClient.parseProblem(null).shouldBeNull()
        GateApiClient.parseProblem("  ").shouldBeNull()
        GateApiClient.parseProblem("<html>502</html>").shouldBeNull()
        GateApiClient.parseProblem("""{"code":"GATE_CLOSED"}""")!!.code shouldBe "GATE_CLOSED"
    }
}

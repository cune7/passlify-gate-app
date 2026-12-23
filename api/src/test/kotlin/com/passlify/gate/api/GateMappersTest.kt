package com.passlify.gate.api

import com.passlify.gate.api.dto.GateRedeemEventDto
import com.passlify.gate.api.dto.GateRedeemResponseDto
import com.passlify.gate.api.dto.GateScannerDto
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanBatchResponseDto
import com.passlify.gate.api.dto.ScanBatchResultDto
import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanManifestResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.TicketInfoDto
import com.passlify.gate.api.dto.TicketScanResponseDto
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.domain.TicketStatus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Instant
import org.junit.jupiter.api.Test

class GateMappersTest {

    // --- manifest ------------------------------------------------------------------------------

    /** The live backend's response for the throwaway gate test event, trimmed. */
    private val liveManifest = """
        {"eventId":"0de809f3-83df-438b-acf8-506848c77223","version":6,"generatedAt":"2026-12-11T12:50:52.191773Z",
         "full":true,"salt":"zuvO8Ujxgg5fjCawbvUzjlWVDcP5IXR0FQG_pfN11zw",
         "ticketTypes":[{"id":"1d4c66ae-27b2-4485-8e8f-bf324a49428e","name":"GA","personalized":false,
           "validFrom":"2026-12-11T11:18:22.677059Z","validUntil":"2026-12-11T16:18:22.677059Z"}],
         "entries":[
           {"h":"c8i_HeYknlmFRKP2itL1mcf6nBW18bh7oZVdagPvv3w","tt":"1d4c66ae-27b2-4485-8e8f-bf324a49428e","s":"USED","sn":"001","n":"Gate Test One","u":"2026-12-11T12:08:35.500Z"},
           {"h":"uSwvcDv1xg2dcddmVC9gII17o5dujVpOgQalMFjpTSo","tt":"1d4c66ae-27b2-4485-8e8f-bf324a49428e","s":"VALID","sn":"002","n":"Gate Test Two","u":null}],
         "removed":[]}
    """.trimIndent()

    @Test
    fun `a full manifest maps to hash-keyed entries carrying the type's name and validity`() {
        val dto = GateApiClient.JSON.decodeFromString(ScanManifestResponseDto.serializer(), liveManifest)
        val snap = ManifestMapper.toSnapshot(dto)!!

        snap.version shouldBe 6
        snap.full shouldBe true
        snap.entries.size shouldBe 2
        val used = snap.entries[0]
        used.id shouldBe "c8i_HeYknlmFRKP2itL1mcf6nBW18bh7oZVdagPvv3w"
        used.status shouldBe TicketStatus.USED
        used.ticketTypeName shouldBe "GA"
        used.serverUsedAt shouldBe Instant.parse("2026-12-11T12:08:35.500Z")
        used.validUntil shouldBe Instant.parse("2026-12-11T16:18:22.677059Z")
        snap.entries[1].isUsed shouldBe false
    }

    @Test
    fun `a manifest without a salt or version is not a manifest`() {
        ManifestMapper.toSnapshot(ScanManifestResponseDto(eventId = "e", version = 1)) shouldBe null
        ManifestMapper.toSnapshot(ScanManifestResponseDto(eventId = "e", salt = "abc")) shouldBe null
    }

    @Test
    fun `missing 'full' is read as full, never as a delta`() {
        ManifestMapper.toSnapshot(ScanManifestResponseDto(eventId = "e", version = 1, salt = "abc"))!!.full shouldBe true
    }

    @Test
    fun `an entry with no status is not admissible offline`() {
        val dto = ScanManifestResponseDto(
            eventId = "e", version = 1, salt = "abc",
            entries = listOf(com.passlify.gate.api.dto.ManifestEntryDto(h = "x", tt = "t")),
        )
        ManifestMapper.toSnapshot(dto)!!.entries.single().status shouldBe TicketStatus.VOID
    }

    @Test
    fun `tokenHash is carried through, normalised to lowercase, and optional`() {
        val dto = GateApiClient.JSON.decodeFromString(
            ScanManifestResponseDto.serializer(),
            """{"eventId":"e","version":1,"salt":"abc","entries":[{"h":"x","tt":"t","s":"VALID","tokenHash":"ABCDEF"},{"h":"y","tt":"t","s":"VALID"}]}""",
        )
        val entries = ManifestMapper.toSnapshot(dto)!!.entries
        entries[0].tokenHash shouldBe "abcdef"
        entries[1].tokenHash shouldBe null
    }

    // --- batch ---------------------------------------------------------------------------------

    @Test
    fun `batch results map per clientScanId, and an unanswered id stays queued`() {
        val response = ScanBatchResponseDto(
            results = listOf(
                ScanBatchResultDto(clientScanId = "a", result = ScanResultDto.ALLOWED, conflict = false),
                ScanBatchResultDto(
                    clientScanId = "b", result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.ALREADY_USED, conflict = true,
                    serverFirstScanAt = "2026-12-11T12:00:00Z", serverFirstGate = "Ulaz B",
                ),
                ScanBatchResultDto(clientScanId = "c", error = "INTERNAL"),
                ScanBatchResultDto(clientScanId = "d", result = ScanResultDto.ALLOWED, duplicate = true),
            ),
        )

        val out = BatchMapper.outcomes(listOf("a", "b", "c", "d", "e"), response)

        out[0] shouldBe BatchOutcome.Accepted("a")
        out[1] shouldBe BatchOutcome.Conflict("b", DenyReason.ALREADY_USED, Instant.parse("2026-12-11T12:00:00Z"), "Ulaz B")
        out[2] shouldBe BatchOutcome.Retry("c", "INTERNAL")
        out[3] shouldBe BatchOutcome.Accepted("d") // a duplicate replays the original verdict
        out[4].shouldBeInstanceOf<BatchOutcome.Retry>()
    }

    @Test
    fun `a refused admit is a conflict even if the server forgot the flag, and falls back to the ticket's first use`() {
        val r = ScanBatchResultDto(
            clientScanId = "x", result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.VOID,
            ticket = TicketInfoDto(firstUsedAt = "2026-12-11T10:00:00Z", firstUsedGate = "VIP"),
        )
        BatchMapper.outcome(r) shouldBe BatchOutcome.Conflict("x", DenyReason.VOID, Instant.parse("2026-12-11T10:00:00Z"), "VIP")
    }

    // --- history -------------------------------------------------------------------------------

    @Test
    fun `history rows prefer device time for offline syncs`() {
        val row = HistoryMapper.toRow(
            TicketScanResponseDto(
                id = "s1", scannedAt = "2026-12-11T12:05:00Z", clientScannedAt = "2026-12-11T12:00:00Z",
                result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.ALREADY_USED, source = "OFFLINE_SYNC",
                conflict = true, serialNumber = "GATE-319CD5-002", gate = "Ulaz A",
            ),
        )!!
        row.at shouldBe Instant.parse("2026-12-11T12:00:00Z")
        row.offlineSync shouldBe true
        row.conflict shouldBe true
        row.reason shouldBe DenyReason.ALREADY_USED
        row.serialSuffix shouldBe "002" // same as the manifest's `sn`
        HistoryMapper.toRow(TicketScanResponseDto()) shouldBe null
    }

    // --- redeem --------------------------------------------------------------------------------

    @Test
    fun `a redeem response becomes a grant holding a device token`() {
        val grant = EventMapper.toGrant(
            GateRedeemResponseDto(
                deviceToken = "pgd_abc", expiresAt = "2026-12-12T04:00:00Z", gateLabel = "  Ulaz A – Marko ",
                event = GateRedeemEventDto(id = "e1", name = "Neon noć", startsAt = "2026-12-11T20:00:00Z", venueName = "Hala", capacity = 1500),
                scanner = GateScannerDto(codeId = "c1"),
            ),
        )!!
        grant.credential shouldBe GateCredential.DeviceToken("pgd_abc")
        grant.gateLabel shouldBe "Ulaz A – Marko"
        grant.expiresAt shouldBe Instant.parse("2026-12-12T04:00:00Z")
        grant.event.capacity shouldBe 1500
        grant.codeId shouldBe "c1"
    }

    @Test
    fun `a redeem response without a token or event id is unusable`() {
        EventMapper.toGrant(GateRedeemResponseDto(event = GateRedeemEventDto(id = "e"))) shouldBe null
        EventMapper.toGrant(GateRedeemResponseDto(deviceToken = "pgd_x", event = GateRedeemEventDto())) shouldBe null
    }

    // --- errors --------------------------------------------------------------------------------

    @Test
    fun `every redeem error code in the contract has its own case`() {
        fun e(status: Int, code: String, opensAt: String? = null) = GateErrors.redeemError(status, ProblemDto(code = code, opensAt = opensAt))
        e(404, "CODE_INVALID") shouldBe RedeemError.CodeInvalid
        e(409, "CODE_ALREADY_USED") shouldBe RedeemError.CodeAlreadyUsed
        e(410, "CODE_REVOKED") shouldBe RedeemError.CodeRevoked
        e(409, "GATE_NOT_OPEN_YET", "2026-12-11T17:00:00Z") shouldBe RedeemError.GateNotOpenYet(Instant.parse("2026-12-11T17:00:00Z"))
        e(410, "GATE_CLOSED") shouldBe RedeemError.GateClosed
        e(409, "EVENT_NOT_ACTIVE") shouldBe RedeemError.EventNotActive
        e(429, "RATE_LIMITED") shouldBe RedeemError.RateLimited
    }

    @Test
    fun `without a code, only unambiguous statuses are interpreted`() {
        GateErrors.redeemError(404, null) shouldBe RedeemError.CodeInvalid
        GateErrors.redeemError(429, null) shouldBe RedeemError.RateLimited
        GateErrors.redeemError(410, null) shouldBe RedeemError.Unexpected(410, null)
        GateErrors.redeemError(409, ProblemDto(code = "SOMETHING_NEW")) shouldBe RedeemError.Unexpected(409, "SOMETHING_NEW")
        GateErrors.redeemError(500, null) shouldBe RedeemError.Unexpected(500, null)
    }

    @Test
    fun `only a 401 ends the device session, and its code says why`() {
        GateErrors.accessLoss(401, ProblemDto(code = "GATE_TOKEN_REVOKED")) shouldBe AccessLoss.REVOKED
        GateErrors.accessLoss(401, ProblemDto(code = "GATE_CLOSED")) shouldBe AccessLoss.GATE_CLOSED
        GateErrors.accessLoss(401, ProblemDto(code = "GATE_TOKEN_INVALID")) shouldBe AccessLoss.INVALID
        GateErrors.accessLoss(401, null) shouldBe AccessLoss.INVALID
        GateErrors.accessLoss(403, ProblemDto(code = "GATE_CLOSED")) shouldBe null
        GateErrors.accessLoss(404, null) shouldBe null
        GateErrors.accessLoss(503, null) shouldBe null
    }

    @Test
    fun `CR-68 a salt that is not unpadded base64url is not a manifest`() {
        ManifestMapper.toSnapshot(ScanManifestResponseDto(eventId = "e", version = 1, salt = "not+base64url/salt")) shouldBe null
        ManifestMapper.toSnapshot(ScanManifestResponseDto(eventId = "e", version = 1, salt = "=")) shouldBe null
    }
}

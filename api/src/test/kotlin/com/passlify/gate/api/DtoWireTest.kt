package com.passlify.gate.api

import com.passlify.gate.api.dto.GateRedeemEventDto
import com.passlify.gate.api.dto.GateRedeemRequestDto
import com.passlify.gate.api.dto.GateRedeemResponseDto
import com.passlify.gate.api.dto.GateScannerDto
import com.passlify.gate.api.dto.ManifestEntryDto
import com.passlify.gate.api.dto.ManifestTicketTypeDto
import com.passlify.gate.api.dto.PageTicketScanResponseDto
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanBatchEntryDto
import com.passlify.gate.api.dto.ScanBatchRequestDto
import com.passlify.gate.api.dto.ScanBatchResponseDto
import com.passlify.gate.api.dto.ScanBatchResultDto
import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanGateStatsDto
import com.passlify.gate.api.dto.ScanManifestResponseDto
import com.passlify.gate.api.dto.ScanOperatorStatsDto
import com.passlify.gate.api.dto.ScanRequestDto
import com.passlify.gate.api.dto.ScanResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.ScanSummaryResponseDto
import com.passlify.gate.api.dto.ScannableEventSummaryDto
import com.passlify.gate.api.dto.TicketInfoDto
import com.passlify.gate.api.dto.TicketScanResponseDto
import com.passlify.gate.api.dto.TicketStatusDto
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.Verdict
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.serializer
import org.junit.jupiter.api.Test

/**
 * Every DTO survives the wire both ways — fully populated and with every optional field absent — under
 * the client's lenient [GateApiClient.JSON] and under a strict reader. A renamed `@SerialName` or a
 * field that stops round-tripping fails here, not at a door.
 */
class DtoWireTest {

    private val strict = Json { encodeDefaults = false; explicitNulls = true }

    private inline fun <reified T> roundTrips(value: T) {
        val s = serializer<T>()
        for (json in listOf(GateApiClient.JSON, strict)) {
            json.decodeFromString(s, json.encodeToString(s, value)) shouldBe value
        }
    }

    private val ticket = TicketInfoDto(
        id = "t", serialNumber = "PASS-1-002", ticketTypeName = "Parter", attendeeName = "Ana", status = TicketStatusDto.USED,
        usedAt = "2026-12-11T19:00:00Z", firstUsedAt = "2026-12-11T19:00:00Z", firstUsedGate = "VIP", firstUsedByName = "Marko",
    )
    private val scanRow = TicketScanResponseDto(
        id = "r", scannedAt = "a", clientScannedAt = "b", result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.VOID,
        gateId = "g", gate = "VIP", scannedBy = "u", scannedByName = "Marko", source = "OFFLINE_SYNC", conflict = true,
        deviceId = "d", gateCodeId = "c", gateCodeLabel = "l", deviceName = "n", ticketId = "t", serialNumber = "s",
        ticketTypeName = "tt", attendeeName = "Ana",
    )

    @Test
    fun `every DTO round-trips fully populated`() {
        roundTrips(ScanRequestDto(qrToken = "q", eventId = "e", gate = "g", gateId = "gi", serialNumber = "s"))
        roundTrips(ScanResponseDto(result = ScanResultDto.ALLOWED, reason = ScanDenyReasonDto.ALREADY_USED, ticket = ticket))
        roundTrips(ticket)
        roundTrips(
            ScanSummaryResponseDto(
                issued = 1, valid = 2, used = 3, voided = 4,
                byGate = listOf(ScanGateStatsDto(gateId = "g", gate = "VIP", allowed = 1, denied = 2, lastScanAt = "x")),
                byOperator = listOf(ScanOperatorStatsDto(operatorId = "o", operatorName = "Marko", allowed = 1, denied = 2, lastScanAt = "x")),
            ),
        )
        roundTrips(
            ScanManifestResponseDto(
                eventId = "e", version = 3, generatedAt = "x", full = false, salt = "s",
                ticketTypes = listOf(ManifestTicketTypeDto(id = "tt", name = "Parter", personalized = true, validFrom = "a", validUntil = "b")),
                entries = listOf(ManifestEntryDto(h = "h", tt = "tt", s = TicketStatusDto.VALID, sn = "002", n = "Ana", u = "x", tokenHash = "ab")),
                removed = listOf("h2"),
            ),
        )
        roundTrips(
            ScanBatchRequestDto(
                eventId = "e", deviceId = "d", clockOffsetMs = -5,
                scans = listOf(ScanBatchEntryDto(clientScanId = "c", qrToken = "q", scannedAt = "a", localVerdict = ScanResultDto.ALLOWED, gate = "g")),
            ),
        )
        roundTrips(
            ScanBatchResponseDto(
                accepted = 1, conflicts = 1, duplicates = 0, failed = 0,
                results = listOf(
                    ScanBatchResultDto(
                        clientScanId = "c", result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.ALREADY_USED, conflict = true,
                        duplicate = false, ticket = ticket, serverFirstScanAt = "a", serverFirstGate = "VIP", error = "e",
                    ),
                ),
            ),
        )
        roundTrips(
            PageTicketScanResponseDto(
                content = listOf(scanRow), number = 0, size = 50, totalElements = 1, totalPages = 1, first = true, last = true,
                numberOfElements = 1, empty = false, sort = JsonPrimitive("x"), pageable = JsonPrimitive("y"),
            ),
        )
        roundTrips(scanRow)
        roundTrips(
            ScannableEventSummaryDto(
                id = "e", publicId = "p", name = "n", slug = "s", startsAt = "a", endsAt = "b", timezone = "Europe/Belgrade",
                venueName = "v", city = "c", status = "PUBLISHED", myRole = "OWNER", ticketsIssued = 3, manifestVersion = 4,
            ),
        )
        roundTrips(GateRedeemRequestDto(code = "C", deviceId = "d", deviceName = "n", appVersion = "0.4.0", platform = "android"))
        roundTrips(
            GateRedeemResponseDto(
                deviceToken = "pgd", expiresAt = "x", gateLabel = "l",
                event = GateRedeemEventDto(id = "e", publicId = "p", name = "n", startsAt = "a", endsAt = "b", venueName = "v", status = "s", capacity = 3),
                scanner = GateScannerDto(codeId = "c"),
            ),
        )
        roundTrips(ProblemDto(code = "c", status = 409, title = "t", detail = "d", type = "ty", instance = "i", opensAt = "o", closesAt = "cl", currentVersion = 2))
    }

    @Test
    fun `every DTO round-trips with every optional field absent`() {
        roundTrips(ScanRequestDto(qrToken = "q", eventId = "e"))
        roundTrips(ScanResponseDto())
        roundTrips(TicketInfoDto())
        roundTrips(ScanSummaryResponseDto())
        roundTrips(ScanGateStatsDto())
        roundTrips(ScanOperatorStatsDto())
        roundTrips(ScanManifestResponseDto())
        roundTrips(ManifestTicketTypeDto())
        roundTrips(ManifestEntryDto())
        roundTrips(ScanBatchRequestDto(eventId = "e", scans = emptyList()))
        roundTrips(ScanBatchEntryDto(clientScanId = "c", qrToken = "q", scannedAt = "a", localVerdict = ScanResultDto.ALLOWED))
        roundTrips(ScanBatchResponseDto())
        roundTrips(ScanBatchResultDto())
        roundTrips(PageTicketScanResponseDto())
        roundTrips(TicketScanResponseDto())
        roundTrips(ScannableEventSummaryDto())
        roundTrips(GateRedeemRequestDto(code = "C", deviceId = "d", deviceName = "n", appVersion = "v"))
        roundTrips(GateRedeemResponseDto())
        roundTrips(GateRedeemEventDto())
        roundTrips(GateScannerDto())
        roundTrips(ProblemDto())
    }

    @Test
    fun `nulls never go on the wire, so the backend sees an absent field`() {
        GateApiClient.JSON.encodeToString(serializer<ScanRequestDto>(), ScanRequestDto(qrToken = "q", eventId = "e")) shouldBe
            """{"qrToken":"q","eventId":"e"}"""
        GateApiClient.JSON.encodeToString(serializer(), GateRedeemRequestDto(code = "C", deviceId = "d", deviceName = "n", appVersion = "v"))
            .shouldNotContainNull()
    }

    @Test
    fun `a verdict or reason this build doesn't know is read as no verdict - and refused, never admitted`() {
        val dto = GateApiClient.JSON.decodeFromString(serializer<ScanResponseDto>(), """{"result":"MAYBE","reason":"COSMIC_RAYS","extra":1}""")
        dto shouldBe ScanResponseDto()
        ScanMapper.toVerdict(dto) shouldBe Verdict.Denied(DenyReason.NOT_FOUND)
    }

    private fun String.shouldNotContainNull() = this shouldNotContain "null"
}

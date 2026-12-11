package com.passlify.gate.live

import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.dto.GateRedeemEventDto
import com.passlify.gate.api.dto.GateRedeemRequestDto
import com.passlify.gate.api.dto.GateRedeemResponseDto
import com.passlify.gate.api.dto.PageTicketScanResponseDto
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.api.dto.TicketScanResponseDto
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.session.RedeemException
import com.passlify.gate.testing.EVENT_ID
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** LiveGateAccess (redeem / close), ServerClock and LiveScanHistory. */
class LiveAdaptersTest {

    private val code = GateCode.parseOrNull("7HQZ-3K9M-2XR4-TB8V")!!
    private val body = slot<GateRedeemRequestDto>()
    private var redeemResult: ApiResult<GateRedeemResponseDto> = ApiResult.NetworkError(IOException())
    private var closeResult: ApiResult<Unit> = ApiResult.Ok(Unit)
    private val anonymous = mockk<GateApiClient> { coEvery { redeem(capture(body)) } answers { redeemResult } }
    private val authed = mockk<GateApiClient> { coEvery { close() } answers { closeResult } }
    private val clients = mockk<GateApiFactory> {
        every { anonymous() } returns anonymous
        every { withCredential(any()) } returns authed
    }
    private val identity = mockk<DeviceIdentity> {
        every { deviceId } returns "dev-1"
        every { deviceName } returns "Miloš telefon"
        every { appVersion } returns "0.4.0"
    }
    private val access = LiveGateAccess(clients, identity)

    private fun error(r: Result<*>) = r.exceptionOrNull().shouldBeInstanceOf<RedeemException>().error

    @Test
    fun `a redeem sends the code and this phone's real name, and returns the grant`() = runTest {
        redeemResult = ApiResult.Ok(
            GateRedeemResponseDto(
                deviceToken = "pgd_x", expiresAt = "2026-12-12T02:00:00Z", gateLabel = " Ulaz A ",
                event = GateRedeemEventDto(id = EVENT_ID, name = "Koncert"),
            ),
        )
        val grant = access.redeem(code).getOrThrow()
        grant.credential shouldBe GateCredential.DeviceToken("pgd_x")
        grant.gateLabel shouldBe "Ulaz A"
        grant.expiresAt shouldBe Instant.parse("2026-12-12T02:00:00Z")
        body.captured.code shouldBe "7HQZ3K9M2XR4TB8V"
        body.captured.deviceId shouldBe "dev-1"
        body.captured.deviceName shouldBe "Miloš telefon" // the body keeps diacritics; only headers are folded
        body.captured.platform shouldBe "android"
    }

    @Test
    fun `a 200 without a token or event is a malformed grant, not a session`() = runTest {
        redeemResult = ApiResult.Ok(GateRedeemResponseDto(deviceToken = "pgd_x"))
        error(access.redeem(code)) shouldBe RedeemError.Unexpected(200, "MALFORMED_GRANT")
        redeemResult = ApiResult.Ok(GateRedeemResponseDto(deviceToken = " ", event = GateRedeemEventDto(id = EVENT_ID)))
        error(access.redeem(code)) shouldBe RedeemError.Unexpected(200, "MALFORMED_GRANT")
    }

    @Test
    fun `each failure maps to its own operator message`() = runTest {
        redeemResult = ApiResult.HttpError(409, ProblemDto(code = "CODE_ALREADY_USED"))
        error(access.redeem(code)) shouldBe RedeemError.CodeAlreadyUsed
        redeemResult = ApiResult.HttpError(410, ProblemDto(code = "CODE_REVOKED"))
        error(access.redeem(code)) shouldBe RedeemError.CodeRevoked
        redeemResult = ApiResult.NetworkError(IOException("no route"))
        error(access.redeem(code)) shouldBe RedeemError.Offline
        redeemResult = ApiResult.DecodeError(IllegalStateException())
        error(access.redeem(code)) shouldBe RedeemError.Unexpected(200, "UNREADABLE")
    }

    @Test
    fun `close reaches the server with the device token, and a failure is not fatal`() = runTest {
        access.close(GateCredential.DeviceToken("pgd_x"))
        coVerify { authed.close() }
        closeResult = ApiResult.HttpError(401, null)
        access.close(GateCredential.DeviceToken("pgd_x"))
        closeResult = ApiResult.NetworkError(IOException())
        access.close(GateCredential.DeviceToken("pgd_x"))
        coVerify(exactly = 3) { authed.close() }
    }

    @Test
    fun `close with no device token makes no call`() = runTest {
        access.close(null)
        access.close(GateCredential.Demo)
        access.close(GateCredential.DebugJwt("eyJ"))
        coVerify(exactly = 0) { authed.close() }
    }

    // --- ServerClock ------------------------------------------------------------------------------

    @Test
    fun `the clock offset is device minus server, and sub-second noise is zero`() {
        val clock = ServerClock()
        clock.observe(null)
        clock.offsetMs shouldBe 0
        clock.observe(Instant.now().minusSeconds(300))
        (clock.offsetMs in 299_000..301_500) shouldBe true
        clock.observe(Instant.now().plusSeconds(60))
        (clock.offsetMs in -61_000..-59_000) shouldBe true
        clock.observe(Instant.now())
        clock.offsetMs shouldBe 0
    }

    // --- LiveScanHistory --------------------------------------------------------------------------

    @Test
    fun `history maps rows and turns every failure into a Result failure`() = runTest {
        var result: ApiResult<PageTicketScanResponseDto> = ApiResult.Ok(
            PageTicketScanResponseDto(content = listOf(TicketScanResponseDto(id = "r1", result = ScanResultDto.ALLOWED), TicketScanResponseDto())),
        )
        val api = mockk<GateApiClient> { coEvery { scans(EVENT_ID, any(), 100, any()) } answers { result } }
        val history = LiveScanHistory(api)

        history.load(EVENT_ID, null).getOrThrow().map { it.id } shouldBe listOf("r1")
        result = ApiResult.Ok(PageTicketScanResponseDto())
        history.load(EVENT_ID, null).getOrThrow().shouldBeEmpty()
        result = ApiResult.HttpError(403, ProblemDto(code = "FORBIDDEN"))
        history.load(EVENT_ID, null).exceptionOrNull()!!.message shouldBe "HTTP 403 FORBIDDEN"
        result = ApiResult.NetworkError(IOException("down"))
        history.load(EVENT_ID, null).exceptionOrNull()!!.message shouldBe "down"
        result = ApiResult.DecodeError(IllegalStateException())
        history.load(EVENT_ID, null).isFailure shouldBe true
    }
}

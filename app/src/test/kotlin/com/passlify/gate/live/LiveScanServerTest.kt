package com.passlify.gate.live

import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanRequestDto
import com.passlify.gate.api.dto.ScanResponseDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.QrTokenDecoder
import com.passlify.gate.domain.Verdict
import com.passlify.gate.scan.ServerAnswer
import com.passlify.gate.testing.EVENT_ID
import com.passlify.gate.testing.Tokens
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.junit.jupiter.api.Test

/** A denial is a verdict, not an error: HTTP 200 is the only verdict; every other outcome is "go offline". */
class LiveScanServerTest {

    private val token = QrTokenDecoder().decode(Tokens.token())!!
    private val request = slot<ScanRequestDto>()
    private var result: ApiResult<ScanResponseDto> = ApiResult.NetworkError(IOException())
    private val api = mockk<GateApiClient> { coEvery { scan(capture(request)) } answers { result } }
    private val clock = ServerClock()
    private val server = LiveScanServer(api, clock)

    @Test
    fun `200 DENIED is a refusal verdict`() = runTest {
        result = ApiResult.Ok(ScanResponseDto(result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.ALREADY_USED))
        server.scan(token, EVENT_ID, "Ulaz A").shouldBeInstanceOf<ServerAnswer.Answered>()
            .verdict shouldBe Verdict.Denied(DenyReason.ALREADY_USED)
        request.captured.qrToken shouldBe token.raw
        request.captured.eventId shouldBe EVENT_ID
        request.captured.gate shouldBe "Ulaz A"
    }

    @Test
    fun `200 ALLOWED is a confirmed admit, and its Date header sets the clock offset`() = runTest {
        result = ApiResult.Ok(ScanResponseDto(result = ScanResultDto.ALLOWED), serverDate = Instant.now().minusSeconds(120))
        server.scan(token, EVENT_ID, "G".repeat(200)).shouldBeInstanceOf<ServerAnswer.Answered>()
            .verdict.shouldBeInstanceOf<Verdict.Allowed>()
        request.captured.gate shouldBe "G".repeat(80)
        (clock.offsetMs in 119_000..121_500) shouldBe true
    }

    @ParameterizedTest
    @ValueSource(ints = [400, 403, 404, 409, 429, 500, 502, 503])
    fun `any non-200 except 401 is unreachable, never a refusal`(status: Int) = runTest {
        result = ApiResult.HttpError(status, ProblemDto(code = "WHATEVER"))
        server.scan(token, EVENT_ID, null) shouldBe ServerAnswer.Unreachable
    }

    @Test
    fun `a 401 means this device lost access`() = runTest {
        result = ApiResult.HttpError(401, ProblemDto(code = "GATE_TOKEN_REVOKED"))
        server.scan(token, EVENT_ID, null) shouldBe ServerAnswer.AccessLost
    }

    @Test
    fun `no route, a timeout or an unreadable 200 is unreachable`() = runTest {
        result = ApiResult.NetworkError(IOException("timeout"))
        server.scan(token, EVENT_ID, null) shouldBe ServerAnswer.Unreachable
        result = ApiResult.DecodeError(IllegalStateException("bad json"))
        server.scan(token, EVENT_ID, null) shouldBe ServerAnswer.Unreachable
    }
}

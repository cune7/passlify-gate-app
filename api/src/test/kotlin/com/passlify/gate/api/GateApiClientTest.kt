package com.passlify.gate.api

import com.passlify.gate.api.dto.GateRedeemRequestDto
import com.passlify.gate.api.dto.ScanBatchEntryDto
import com.passlify.gate.api.dto.ScanBatchRequestDto
import com.passlify.gate.api.dto.ScanRequestDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.GateCredential
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class GateApiClientTest {

    private val server = MockWebServer()
    private var credential: GateCredential? = GateCredential.DeviceToken("pgd_secret")
    private val lost = mutableListOf<AccessLoss>()

    private lateinit var client: GateApiClient

    @BeforeEach
    fun start() {
        server.start()
        client = GateApiClient(
            http = OkHttpClient(),
            baseUrl = { server.url("/").toString() },
            credential = { credential },
            userAgent = "PasslifyGate/test",
            onAccessLost = { lost += it },
        )
    }

    @AfterEach
    fun stop() = server.close()

    private fun respond(code: Int, body: String = "", vararg headers: Pair<String, String>) {
        val b = MockResponse.Builder().code(code).body(body)
        headers.forEach { (k, v) -> b.addHeader(k, v) }
        server.enqueue(b.build())
    }

    @Test
    fun `device calls carry the gate token header, never a bearer`() = runTest {
        respond(200, """{"result":"ALLOWED","ticket":{"id":"t"}}""")

        client.scan(ScanRequestDto(qrToken = "q", eventId = "e")).shouldBeInstanceOf<ApiResult.Ok<*>>()

        val req = server.takeRequest()
        req.headers[GateApiClient.GATE_TOKEN_HEADER] shouldBe "pgd_secret"
        req.headers["Authorization"] shouldBe null
        req.url.encodedPath shouldBe "/api/v1/scan"
    }

    @Test
    fun `the online scan gives up after the spec's 2_5 s and reports the network, so the door falls back`() = runTest {
        GateApiClient.SCAN_TIMEOUT shouldBe java.time.Duration.ofMillis(2_500)
        server.enqueue(
            MockResponse.Builder().code(200).body("""{"result":"ALLOWED","ticket":{"id":"t"}}""")
                .headersDelay(3_500, java.util.concurrent.TimeUnit.MILLISECONDS).build(),
        )
        val started = System.nanoTime()

        client.scan(ScanRequestDto(qrToken = "q", eventId = "e")).shouldBeInstanceOf<ApiResult.NetworkError>()

        val tookMs = (System.nanoTime() - started) / 1_000_000
        (tookMs in 2_400..3_400) shouldBe true
    }

    @Test
    fun `a slow but in-time answer (1_5 s) is still the authoritative verdict`() = runTest {
        server.enqueue(
            MockResponse.Builder().code(200).body("""{"result":"ALLOWED","ticket":{"id":"t"}}""")
                .headersDelay(1_500, java.util.concurrent.TimeUnit.MILLISECONDS).build(),
        )
        client.scan(ScanRequestDto(qrToken = "q", eventId = "e")).shouldBeInstanceOf<ApiResult.Ok<*>>()
    }

    @Test
    fun `the debug JWT goes out as a bearer token`() = runTest {
        credential = GateCredential.DebugJwt("eyJ.jwt")
        respond(200, """{"id":"e1","name":"X"}""")

        client.eventByCode("01M9JGMAH0VD7T1F0VP9GCGH14")

        val req = server.takeRequest()
        req.headers["Authorization"] shouldBe "Bearer eyJ.jwt"
        req.url.encodedPath shouldBe "/api/v1/events/by-code/01M9JGMAH0VD7T1F0VP9GCGH14"
    }

    @Test
    fun `redeem is unauthenticated and sends the device description`() = runTest {
        respond(200, """{"deviceToken":"pgd_new","event":{"id":"e1","name":"Neon"}}""")

        val r = client.redeem(GateRedeemRequestDto(code = "7HQZ3K9M2XR4TB8V", deviceId = "d-1", deviceName = "Pixel 8", appVersion = "0.2.0"))

        r.shouldBeInstanceOf<ApiResult.Ok<*>>()
        val req = server.takeRequest()
        req.headers[GateApiClient.GATE_TOKEN_HEADER] shouldBe null
        val body = req.body!!.utf8()
        body shouldContain "\"platform\":\"android\""
        body shouldContain "\"code\":\"7HQZ3K9M2XR4TB8V\""
    }

    @Test
    fun `a 401 with a gate code is returned AND reported as lost access`() = runTest {
        respond(401, """{"status":401,"code":"GATE_TOKEN_REVOKED","detail":"revoked"}""", "Content-Type" to "application/problem+json")

        val r = client.manifest("e1")

        r.shouldBeInstanceOf<ApiResult.HttpError>().problem?.code shouldBe "GATE_TOKEN_REVOKED"
        lost shouldBe listOf(AccessLoss.REVOKED)
    }

    @Test
    fun `a 401 on redeem is a redeem failure, not lost access`() = runTest {
        respond(401, "")
        client.redeem(GateRedeemRequestDto("c", "d", "n", "v")).shouldBeInstanceOf<ApiResult.HttpError>()
        lost shouldBe emptyList()
    }

    @Test
    fun `manifest delta sends since, and a 409 surfaces the server's current version`() = runTest {
        respond(409, """{"status":409,"code":"CONFLICT","currentVersion":6}""")

        val r = client.manifest("e1", since = 99)

        server.takeRequest().url.queryParameter("since") shouldBe "99"
        r.shouldBeInstanceOf<ApiResult.HttpError>().problem?.currentVersion shouldBe 6
    }

    @Test
    fun `batch omits null fields and reports the server Date for the clock offset`() = runTest {
        respond(200, """{"results":[],"accepted":0}""", "Date" to "Fri, 11 Dec 2026 12:50:18 GMT")

        val r = client.batch(
            ScanBatchRequestDto(
                eventId = "e1", deviceId = "d-1", clockOffsetMs = 0,
                scans = listOf(ScanBatchEntryDto("s1", "q", "2026-12-11T12:00:00Z", ScanResultDto.ALLOWED)),
            ),
        )

        r.shouldBeInstanceOf<ApiResult.Ok<*>>().serverDate shouldBe Instant.parse("2026-12-11T12:50:18Z")
        val body = server.takeRequest().body!!.utf8()
        body shouldContain "\"localVerdict\":\"ALLOWED\""
        body shouldNotContain "\"gate\":null"
    }

    @Test
    fun `no server at all is a network error, not an exception`() = runTest {
        server.close()
        client.scan(ScanRequestDto(qrToken = "q", eventId = "e")).shouldBeInstanceOf<ApiResult.NetworkError>()
    }

    @Test
    fun `a 200 we cannot read is a decode error`() = runTest {
        respond(200, "<html>captive portal</html>")
        client.scan(ScanRequestDto(qrToken = "q", eventId = "e")).shouldBeInstanceOf<ApiResult.DecodeError>()
    }
}

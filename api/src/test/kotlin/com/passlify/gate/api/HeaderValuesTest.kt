package com.passlify.gate.api

import com.passlify.gate.api.dto.GateRedeemRequestDto
import com.passlify.gate.domain.GateCredential
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.Test

/** SEC-G-02: a Serbian phone name must never reach OkHttp's header validation unfolded. */
class HeaderValuesTest {

    @Test
    fun `Serbian Latin is transliterated`() {
        HeaderValues.ascii("Miloš Đurđević telefon") shouldBe "Milos Djurdjevic telefon"
        HeaderValues.ascii("čćžšđ ČĆŽŠĐ") shouldBe "cczsdj CCZSDj"
    }

    @Test
    fun `Cyrillic, curly quotes, emoji and control characters fold to ASCII`() {
        HeaderValues.ascii("Милош телефон") shouldBe "Milos telefon"
        HeaderValues.ascii("Marko’s phone") shouldBe "Marko's phone"
        HeaderValues.ascii("Gate 📱\n1") shouldBe "Gate ??1"
    }

    @Test
    fun `the user agent is a header OkHttp accepts`() {
        val ua = HeaderValues.userAgent("0.4.0", "15", "Miloš Đurđević telefon")
        ua shouldBe "PasslifyGate/0.4.0 (Android 15; Milos Djurdjevic telefon)"
        // Throws IllegalArgumentException for any non-ASCII value — the original crash.
        Request.Builder().url("http://localhost/").header("User-Agent", ua).build()
    }

    @Test
    fun `a non-ASCII user agent still goes out, and the real name stays in the body`() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse.Builder().code(200).body("""{"deviceToken":"pgd_x","event":{"id":"e1","name":"N"}}""").build())
            val client = GateApiClient(
                http = OkHttpClient(),
                baseUrl = { server.url("/").toString() },
                credential = { GateCredential.DeviceToken("pgd_x") },
                // Deliberately unfolded: the client must fold it itself.
                userAgent = "PasslifyGate/0.4.0 (Android 15; Miloš Đurđević telefon)",
            )
            val r = client.redeem(GateRedeemRequestDto(code = "7HQZ3K9M2XR4TB8V", deviceId = "d", deviceName = "Miloš Đurđević telefon", appVersion = "0.4.0"))
            r.shouldBeInstanceOf<ApiResult.Ok<*>>()
            val req = server.takeRequest()
            req.headers["User-Agent"] shouldBe "PasslifyGate/0.4.0 (Android 15; Milos Djurdjevic telefon)"
            req.body!!.utf8() shouldContain "Miloš Đurđević telefon"
        } finally {
            server.close()
        }
    }

    @Test
    fun `a header OkHttp rejects is a transport failure, not a crash`() = runTest {
        val client = GateApiClient(
            http = OkHttpClient(),
            baseUrl = { "http://localhost:1/" },
            credential = { GateCredential.DeviceToken("pgd_ž") },
            userAgent = "x",
        )
        client.scans("e1").shouldBeInstanceOf<ApiResult.NetworkError>()
    }
}

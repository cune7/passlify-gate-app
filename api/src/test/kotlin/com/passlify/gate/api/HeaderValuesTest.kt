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
    fun `capital Cyrillic digraphs, decomposed accents and DEL fold sensibly`() {
        HeaderValues.ascii("Љубиша Њ Џ") shouldBe "Ljubisa Nj Dz"
        HeaderValues.ascii("Mil\u006F\u0161 vs Milos\u030C") shouldBe "Milos vs Milos" // precomposed and combining
        HeaderValues.ascii("a\u007Fb\u0000c\tz") shouldBe "a?b?c?z"
        HeaderValues.ascii("") shouldBe ""
    }

    @Test
    fun `every BMP character folds to printable ASCII OkHttp accepts`() {
        val all = buildString { for (c in 0..0xFFFF) if (c !in 0xD800..0xDFFF) append(c.toChar()) }
        val folded = HeaderValues.ascii(all)
        folded.all { it.code in 0x20..0x7E } shouldBe true
        // In chunks: one header value of 60k characters would test OkHttp's size limit, not its charset check.
        folded.chunked(1_000).forEach { Request.Builder().url("http://localhost/").header("X-Probe", it.trim()).build() }
        // Supplementary planes (emoji, CJK ext.) are one '?' per code point, never a split surrogate.
        HeaderValues.ascii("\uD83D\uDCF1\uD840\uDC00") shouldBe "??"
    }

    @Test
    fun `the device name in the user agent loses its parentheses and is bounded`() {
        val ua = HeaderValues.userAgent("0.4.0", "15", "Gate (VIP) " + "x".repeat(200))
        ua shouldBe "PasslifyGate/0.4.0 (Android 15; Gate VIP " + "x".repeat(60 - "Gate VIP ".length) + ")"
        HeaderValues.userAgent("0.4.0-ß", "16 β", "") shouldBe "PasslifyGate/0.4.0-ss (Android 16 ?; )"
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

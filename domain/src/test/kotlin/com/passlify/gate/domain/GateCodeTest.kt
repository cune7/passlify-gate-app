package com.passlify.gate.domain

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.junit.jupiter.api.Test

class GateCodeTest {

    private val canonical = "7HQZ3K9M2XR4TB8V"

    @ParameterizedTest
    @ValueSource(
        strings = [
            "7HQZ-3K9M-2XR4-TB8V",
            "7hqz-3k9m-2xr4-tb8v",
            "7HQZ 3K9M 2XR4 TB8V",
            "  7HQZ3K9M2XR4TB8V  ",
            "7hqz_3k9m_2xr4_tb8v",
            "7HQZ–3K9M–2XR4–TB8V", // en dashes from a word processor
            "https://passlify.com/gate/7HQZ-3K9M-2XR4-TB8V",
            "https://passlify.com/gate/7hqz3k9m2xr4tb8v/",
            "HTTPS://PASSLIFY.COM/gate/7HQZ-3K9M-2XR4-TB8V?src=sheet",
            "https://staging.passlify.com/gate/7HQZ-3K9M-2XR4-TB8V",
        ],
    )
    fun `every way a person types or scans the code resolves to it`(raw: String) {
        GateCode.parseOrNull(raw)?.value shouldBe canonical
    }

    @Test
    fun `the glyphs Crockford excluded fold into the ones it kept`() {
        GateCode.parseOrNull("O0OO-IIII-LLLL-1111")?.value shouldBe "0000111111111111"
    }

    @Test
    fun `U is not folded into anything — it means the code was misread`() {
        GateCode.validate("7HQZ-3K9M-2XR4-TB8U").shouldBeInstanceOf<GateCodeValidation.BadCharacters>()
            .characters shouldBe setOf('U')
    }

    @Test
    fun `length feedback while typing`() {
        GateCode.validate("") shouldBe GateCodeValidation.Empty
        GateCode.validate("7HQZ-3K") shouldBe GateCodeValidation.TooShort(10)
        GateCode.validate("7HQZ-3K9M-2XR4-TB8V-1") shouldBe GateCodeValidation.TooLong(1)
    }

    @Test
    fun `formats in groups of four`() {
        GateCode.parseOrNull(canonical)!!.formatted() shouldBe "7HQZ-3K9M-2XR4-TB8V"
    }

    @Test
    fun `the field formats as the operator types, and collapses a pasted URL`() {
        GateCode.formatPartial("7hqz3k") shouldBe "7HQZ-3K"
        GateCode.formatPartial("7HQZ-") shouldBe "7HQZ"
        GateCode.formatPartial("o1l") shouldBe "011"
        GateCode.formatPartial("https://passlify.com/gate/7hqz-3k9m-2xr4-tb8v") shouldBe "7HQZ-3K9M-2XR4-TB8V"
    }

    @Test
    fun `a 26-character event ULID is not a gate code`() {
        GateCode.parseOrNull("01M8Y4XFQ9B1QT9HCZ0YJJF9MY") shouldBe null
    }

    @Test
    fun `a ticket QR or another site's URL is not a gate code`() {
        GateCode.looksLikeGateCode("eyJ0aWQiOiIx.c2ln") shouldBe false
        GateCode.looksLikeGateCode("https://example.com/tickets/7HQZ-3K9M-2XR4-TB8V") shouldBe false
        GateCode.parseOrNull("https://example.com/tickets/7HQZ-3K9M-2XR4-TB8V") shouldBe null
        GateCode.looksLikeGateCode("https://passlify.com/gate/7HQZ-3K9M-2XR4-TB8V") shouldBe true
    }

    @Test
    fun `toString never prints the whole code`() {
        GateCode.parseOrNull(canonical).toString().contains(canonical) shouldBe false
    }
}

/** SEC-G-07: a gate-code QR is accepted only from Passlify's own hosts. */
class GateCodeHostTest {
    private val hosts = GateCode.DEFAULT_HOSTS + "staging.passlify.com"

    @Test
    fun `passlify hosts and the bare code are accepted`() {
        GateCode.classifyScan("https://passlify.com/gate/7HQZ-3K9M-2XR4-TB8V", hosts)
            .shouldBeInstanceOf<ScannedGateCode.Code>().code.value shouldBe "7HQZ3K9M2XR4TB8V"
        GateCode.classifyScan("HTTPS://WWW.PASSLIFY.COM/gate/7hqz3k9m2xr4tb8v/", hosts).shouldBeInstanceOf<ScannedGateCode.Code>()
        GateCode.classifyScan("https://staging.passlify.com:443/gate/7HQZ-3K9M-2XR4-TB8V", hosts).shouldBeInstanceOf<ScannedGateCode.Code>()
        GateCode.classifyScan("7HQZ-3K9M-2XR4-TB8V", hosts).shouldBeInstanceOf<ScannedGateCode.Code>()
    }

    @Test
    fun `another host is rejected and named`() {
        GateCode.classifyScan("https://evil.example/gate/7HQZ-3K9M-2XR4-TB8V", hosts) shouldBe ScannedGateCode.ForeignHost("evil.example")
        GateCode.classifyScan("https://passlify.com.evil.example/gate/7HQZ-3K9M-2XR4-TB8V", hosts) shouldBe
            ScannedGateCode.ForeignHost("passlify.com.evil.example")
        GateCode.classifyScan("https://passlify.com@evil.example/gate/7HQZ-3K9M-2XR4-TB8V", hosts) shouldBe ScannedGateCode.ForeignHost("evil.example")
    }

    @Test
    fun `an authority a browser would read differently never passes as a passlify host`() {
        val code = "7HQZ-3K9M-2XR4-TB8V"
        // WHATWG URL parsing treats a backslash as a path separator for http(s): the host is evil.example.
        GateCode.classifyScan("https://evil.example\\@passlify.com/gate/$code", hosts).shouldBeInstanceOf<ScannedGateCode.ForeignHost>()
        GateCode.classifyScan("https://evil.example%40passlify.com/gate/$code", hosts).shouldBeInstanceOf<ScannedGateCode.ForeignHost>()
        GateCode.classifyScan("https://evil.example#@passlify.com/gate/$code", hosts) shouldBe ScannedGateCode.ForeignHost("evil.example")
        GateCode.classifyScan("https://evil.example?@passlify.com/gate/$code", hosts) shouldBe ScannedGateCode.ForeignHost("evil.example")
        GateCode.classifyScan("https://user:pw@passlify.com:443@evil.example/gate/$code", hosts) shouldBe ScannedGateCode.ForeignHost("evil.example")
        // Homoglyph host (Cyrillic а): not the same host.
        GateCode.classifyScan("https://p\u0430sslify.com/gate/$code", hosts).shouldBeInstanceOf<ScannedGateCode.ForeignHost>()
    }

    @Test
    fun `an allowed host still accepts the usual spellings`() {
        val code = "7HQZ-3K9M-2XR4-TB8V"
        GateCode.classifyScan("https://passlify.com./gate/$code", hosts).shouldBeInstanceOf<ScannedGateCode.Code>()
        GateCode.classifyScan("https://passlify.com/gate/$code?utm=poster#x", hosts).shouldBeInstanceOf<ScannedGateCode.Code>()
        GateCode.classifyScan("  https://passlify.com/gate/$code  ", hosts).shouldBeInstanceOf<ScannedGateCode.Code>()
        GateCode.classifyScan("https://passlify.com/gate/$code", setOf(" PASSLIFY.COM ")).shouldBeInstanceOf<ScannedGateCode.Code>()
        // A real host with a malformed code is not a code.
        GateCode.classifyScan("https://passlify.com/gate/NOPE", hosts) shouldBe ScannedGateCode.NotACode
        GateCode.classifyScan("ftp://passlify.com/gate/$code", hosts, allowHttp = true).shouldBeInstanceOf<ScannedGateCode.ForeignHost>()
    }

    @Test
    fun `plain http only when allowed`() {
        GateCode.classifyScan("http://passlify.com/gate/7HQZ-3K9M-2XR4-TB8V", hosts).shouldBeInstanceOf<ScannedGateCode.ForeignHost>()
        GateCode.classifyScan("http://passlify.com/gate/7HQZ-3K9M-2XR4-TB8V", hosts, allowHttp = true).shouldBeInstanceOf<ScannedGateCode.Code>()
    }

    @Test
    fun `a ticket or another URL is not a code`() {
        GateCode.classifyScan("https://passlify.com/tickets/7HQZ-3K9M-2XR4-TB8V", hosts) shouldBe ScannedGateCode.NotACode
        GateCode.classifyScan("eyJ0aWQiOiJ4In0.c2ln", hosts) shouldBe ScannedGateCode.NotACode
        GateCode.classifyScan(null, hosts) shouldBe ScannedGateCode.NotACode
    }
}

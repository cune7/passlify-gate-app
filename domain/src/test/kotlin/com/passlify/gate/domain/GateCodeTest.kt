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

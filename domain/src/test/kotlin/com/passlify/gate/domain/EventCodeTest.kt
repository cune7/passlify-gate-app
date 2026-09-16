package com.passlify.gate.domain

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

/**
 * These cases are not hypothetical. An operator reads a 26-character code off a printed
 * sheet at a loading dock, one-handed, in bad light, and types it into a phone. Every
 * "wrong" input here is one a real person will produce, and rejecting it would mean a
 * closed door for a reason the operator can't see.
 */
class EventCodeTest {

    private val real = "7HQZ3K9M2XR4TB8VNW6PDJ0YAC" // 26 chars, Crockford base32

    @Test
    fun `a clean code parses`() {
        EventCode.parseOrNull(real)?.value shouldBe real
    }

    @Test
    fun `lowercase is accepted — nobody holds shift for 26 characters`() {
        EventCode.parseOrNull(real.lowercase())?.value shouldBe real
    }

    @Test
    fun `dashes and spaces are stripped — people paste what they were sent`() {
        EventCode.parseOrNull("7HQZ3K9M2X-R4TB8VNW6P-DJ0YAC")?.value shouldBe real
        EventCode.parseOrNull("  7HQZ 3K9M 2XR4 TB8V NW6P DJ0Y AC ")?.value shouldBe real
    }

    @Test
    fun `O is read as zero — Crockford leaves O out precisely because they look alike`() {
        EventCode.parseOrNull("7HQZ3K9M2XR4TB8VNW6PDJOYAC")?.value shouldBe real
    }

    @Test
    fun `I and L are read as one`() {
        val withOnes = "1HQZ3K9M2XR4TB8VNW6PDJ0YAC"
        EventCode.parseOrNull("IHQZ3K9M2XR4TB8VNW6PDJ0YAC")?.value shouldBe withOnes
        EventCode.parseOrNull("lHQZ3K9M2XR4TB8VNW6PDJ0YAC")?.value shouldBe withOnes
    }

    @Test
    fun `U is not remapped — it means a genuine misread, and guessing would open the wrong event`() {
        EventCode.parseOrNull("7HQZ3K9M2XR4TB8VNW6PDJUYAC").shouldBeNull()
    }

    @Test
    fun `too short, too long, empty and null are all refused`() {
        EventCode.parseOrNull(real.dropLast(1)).shouldBeNull()
        EventCode.parseOrNull(real + "X").shouldBeNull()
        EventCode.parseOrNull("").shouldBeNull()
        EventCode.parseOrNull(null).shouldBeNull()
    }

    @Test
    fun `a URL is not an event code`() {
        EventCode.parseOrNull("https://app.passlify.rs/events/$real").shouldBeNull()
    }

    @Test
    fun `validate reports how many characters are still missing while typing`() {
        EventCode.validate("7HQZ3K9M").shouldBeInstanceOf<CodeValidation.TooShort>().missing shouldBe 18
        EventCode.validate("").shouldBeInstanceOf<CodeValidation.Empty>()
        EventCode.validate(real + "XY").shouldBeInstanceOf<CodeValidation.TooLong>().extra shouldBe 2
    }

    @Test
    fun `validate names the offending characters rather than saying 'invalid'`() {
        EventCode.validate("7HQZ3K9M2XR4TB8VNW6PDJUYA!")
            .shouldBeInstanceOf<CodeValidation.BadCharacters>()
            .characters shouldBe setOf('U', '!')
    }

    @Test
    fun `validate accepts a code that only needed normalising`() {
        EventCode.validate("7hqz3k9m2x-r4tb8vnw6p-djoyac")
            .shouldBeInstanceOf<CodeValidation.Valid>()
            .code.value shouldBe real
    }

    @Test
    fun `formatted groups the code so it can be read back over a phone`() {
        EventCode.parseOrNull(real)?.formatted() shouldBe "7HQZ3K9M2X-R4TB8VNW6P-DJ0YAC"
    }
}

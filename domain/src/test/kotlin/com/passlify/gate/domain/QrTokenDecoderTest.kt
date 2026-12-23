package com.passlify.gate.domain

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class QrTokenDecoderTest {

    private val decoder = QrTokenDecoder()

    @Nested
    @DisplayName("a real token")
    inner class Valid {

        @Test
        fun `decodes tid, ev and sn`() {
            val token = decoder.decode(TokenFixtures.token())

            token.shouldBe(
                QrToken(
                    ticketId = TokenFixtures.TICKET_ID,
                    eventId = TokenFixtures.EVENT_ID,
                    serialNumber = TokenFixtures.SERIAL,
                    raw = TokenFixtures.token(),
                ),
            )
        }

        @Test
        fun `tolerates a missing serial — sn is optional on the wire`() {
            val token = decoder.decode(TokenFixtures.token(serial = null))

            token?.serialNumber.shouldBe("")
            token?.ticketId.shouldBe(TokenFixtures.TICKET_ID)
        }

        @Test
        fun `ignores unknown payload keys so a future backend field can't break the door`() {
            val raw = TokenFixtures.payload(
                """{"tid":"${TokenFixtures.TICKET_ID}","ev":"${TokenFixtures.EVENT_ID}","sn":"S","zz":1}""",
            )

            decoder.decode(raw)?.ticketId.shouldBe(TokenFixtures.TICKET_ID)
        }

        @Test
        fun `trims surrounding whitespace from manual entry`() {
            decoder.decode("  ${TokenFixtures.token()}  ")?.eventId.shouldBe(TokenFixtures.EVENT_ID)
        }

        @Test
        fun `keeps the raw string verbatim so it can be posted unchanged`() {
            val raw = TokenFixtures.token()

            decoder.decode(raw)?.raw.shouldBe(raw)
        }

        @Test
        fun `exposes the last four serial characters for the overlay`() {
            decoder.decode(TokenFixtures.token())?.serialSuffix.shouldBe("0042")
        }
    }

    @Nested
    @DisplayName("anything that isn't a Passlify token")
    inner class Invalid {

        @Test
        fun `null`() = decoder.decode(null).shouldBeNull()

        @Test
        fun `blank`() = decoder.decode("   ").shouldBeNull()

        @Test
        fun `no separator — e g a wifi QR or a supermarket barcode`() =
            decoder.decode("WIFI:S:GuestNet;T:WPA;P:hunter2;;").shouldBeNull()

        @Test
        fun `separator at the start`() = decoder.decode(".${TokenFixtures.encodeUrl("sig")}").shouldBeNull()

        @Test
        fun `separator at the end`() = decoder.decode("${TokenFixtures.encodeUrl("{}")}.").shouldBeNull()

        @Test
        fun `more than one separator`() {
            decoder.decode("${TokenFixtures.token()}.extra").shouldBeNull()
        }

        @Test
        fun `payload half is not base64`() = decoder.decode("!!!!.${TokenFixtures.encodeUrl("sig")}").shouldBeNull()

        @Test
        fun `payload decodes but is not JSON`() =
            decoder.decode(TokenFixtures.payload("hello there")).shouldBeNull()

        @Test
        fun `payload is JSON but has no ticket id`() =
            decoder.decode(TokenFixtures.payload("""{"ev":"${TokenFixtures.EVENT_ID}"}""")).shouldBeNull()

        @Test
        fun `payload is JSON but has no event id`() =
            decoder.decode(TokenFixtures.payload("""{"tid":"${TokenFixtures.TICKET_ID}"}""")).shouldBeNull()

        @Test
        fun `ticket id is blank`() =
            decoder.decode(TokenFixtures.payload("""{"tid":"  ","ev":"${TokenFixtures.EVENT_ID}"}""")).shouldBeNull()

        @Test
        fun `absurdly long input is rejected before any parsing`() {
            decoder.decode("a".repeat(10_000) + "." + "b".repeat(10_000)).shouldBeNull()
        }
    }

    @Test
    fun `RV2-F24 CR-87 the serial suffix is the serial's last segment, the same on every verdict path`() {
        QrToken(ticketId = "t", eventId = "e", serialNumber = "PASS-A1B2C3-002", raw = "r").serialSuffix shouldBe "002"
        QrToken(ticketId = "t", eventId = "e", serialNumber = "PASS-A1B2C3-0042", raw = "r").serialSuffix shouldBe "0042"
        QrToken(ticketId = "t", eventId = "e", serialNumber = "ABCDEFGH", raw = "r").serialSuffix shouldBe "EFGH"
    }
}

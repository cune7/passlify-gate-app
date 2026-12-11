package com.passlify.gate.domain

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Instant
import org.junit.jupiter.api.Test

/** SEC-G-01: offline, only the ticket's current genuine QR is admitted. */
class TokenHashVerificationTest {

    private val salt = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8" // bytes 00..1f, unpadded base64url
    private val now: Instant = Instant.parse("2026-12-11T19:00:00Z")
    private val genuine = TokenFixtures.token(signature = "the-real-hmac")

    private fun manifest(entry: ManifestEntry) = object : TicketManifest {
        override fun lookup(ticketId: String) = entry.takeIf { ticketId == TokenFixtures.TICKET_ID }
        override fun all() = listOf(entry)
        override fun tokenHash(rawQr: String) = TokenHasher.hash(salt, rawQr)
    }

    private fun resolve(entry: ManifestEntry, scanned: String) =
        LocalVerdictResolver(QrTokenDecoder(), manifest(entry)).resolve(scanned, TokenFixtures.EVENT_ID, now)
            .shouldBeInstanceOf<LocalDecision.Decided>().verdict

    @Test
    fun `the hash is lowercase hex SHA-256 of salt colon token`() {
        // python3 -c "import hashlib;print(hashlib.sha256(b'salt:a.b').hexdigest())"
        TokenHasher.hash("salt", "a.b") shouldBe "82dfdc47a70f7819d68144ce1bb69bb9addcc3442233aafa5e939c18beffd879"
    }

    @Test
    fun `the backend's pinned test vector (GATE_APP_INTEGRATION, As implemented)`() {
        TokenHasher.hash(
            "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8",
            "eyJ0aWQiOiIwZjhjMmE0ZS0xYjNkLTRjNWUtOGY2MC03MTgyOTNhNGI1YzYiLCJldiI6IjExMTExMTExLTIyMjItMzMzMy00NDQ0LTU1NTU1NTU1NTU1NSIsInNuIjoiUEFTUy1BMUIyQzMtMDAxIn0.c2lnbmF0dXJlLXRlc3QtdmVjdG9y",
        ) shouldBe "d415c5f860b45da23a61591e8f9e9aaf73be50587497361bc06eeac367bb3059"
        TokenHasher.matches(TokenHasher.hash("s", "t").uppercase(), TokenHasher.hash("s", "t")) shouldBe true
    }

    @Test
    fun `the genuine current token is admitted, verified`() {
        val v = resolve(manifestEntry(tokenHash = TokenHasher.hash(salt, genuine)), genuine)
        v.shouldBeInstanceOf<Verdict.AllowedProvisional>().verified shouldBe true
    }

    @Test
    fun `a real ticket id with a forged signature is refused`() {
        val forged = TokenFixtures.token(signature = "forged")
        val v = resolve(manifestEntry(tokenHash = TokenHasher.hash(salt, genuine)), forged)
        v.shouldBeInstanceOf<Verdict.Denied>().reason shouldBe DenyReason.NOT_CURRENT_QR
        // No attendee name on a forgery's screen.
        v.ticket?.attendeeName shouldBe null
    }

    @Test
    fun `an old token after a transfer is refused`() {
        val old = TokenFixtures.token(serial = "PASS-OLD-0001", signature = "old-hmac")
        val v = resolve(manifestEntry(tokenHash = TokenHasher.hash(salt, genuine)), old)
        v.shouldBeInstanceOf<Verdict.Denied>().reason shouldBe DenyReason.NOT_CURRENT_QR
    }

    @Test
    fun `a forged void ticket is reported as not-current rather than void`() {
        val v = resolve(manifestEntry(status = TicketStatus.VOID, tokenHash = TokenHasher.hash(salt, genuine)), TokenFixtures.token(signature = "x"))
        v.shouldBeInstanceOf<Verdict.Denied>().reason shouldBe DenyReason.NOT_CURRENT_QR
    }

    @Test
    fun `without a tokenHash the old behaviour stands, flagged unverified`() {
        val v = resolve(manifestEntry(tokenHash = null), TokenFixtures.token(signature = "anything"))
        v.shouldBeInstanceOf<Verdict.AllowedProvisional>().verified shouldBe false
    }

    @Test
    fun `a manifest that cannot hash refuses rather than admits when a tokenHash is present`() {
        val entry = manifestEntry(tokenHash = TokenHasher.hash(salt, genuine))
        val noSalt = object : TicketManifest {
            override fun lookup(ticketId: String) = entry
            override fun all() = listOf(entry)
        }
        LocalVerdictResolver(QrTokenDecoder(), noSalt).resolve(genuine, TokenFixtures.EVENT_ID, now)
            .shouldBeInstanceOf<LocalDecision.Decided>().verdict.shouldBeInstanceOf<Verdict.Denied>()
    }

    @Test
    fun `client-only reasons are not server reasons`() {
        DenyReason.NOT_CURRENT_QR.isServerReason shouldBe false
    }
}

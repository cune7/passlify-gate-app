package com.passlify.gate.api

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.time.LocalDate
import org.junit.jupiter.api.Test

class ApiPinningTest {

    private val today = LocalDate.parse("2026-12-11")

    @Test
    fun `pins the API host with every configured root`() {
        val p = ApiPinning.pinner("https://api.passlify.com", ApiPinning.DEFAULT_PINS, LocalDate.parse("2027-12-31"), today)
        p shouldNotBe null
        p!!.pins shouldHaveSize 6
        p.pins.all { it.pattern == "api.passlify.com" } shouldBe true
    }

    @Test
    fun `a release built for another host (-PgateApiUrl) pins that host, with the same CA roots`() {
        // The pins are root CAs (Caddy's ACME issuers), not the host's own key: valid for any host
        // production serves, so overriding the host never needs new pins unless the CA changes.
        val p = ApiPinning.pinner("https://api.staging.example.com", ApiPinning.DEFAULT_PINS, LocalDate.parse("2027-12-31"), today)
        p!!.pins.map { it.pattern }.toSet() shouldBe setOf("api.staging.example.com")
        p.pins shouldHaveSize 6
    }

    @Test
    fun `switches itself off after the expiry date, so an old app degrades to normal TLS`() {
        ApiPinning.pinner("https://api.passlify.com", ApiPinning.DEFAULT_PINS, LocalDate.parse("2026-12-10"), today) shouldBe null
    }

    @Test
    fun `no pins, plain http or a bad URL means no pinning`() {
        ApiPinning.pinner("https://api.passlify.com", emptyList(), null, today) shouldBe null
        ApiPinning.pinner("http://192.168.1.5:8081", ApiPinning.DEFAULT_PINS, null, today) shouldBe null
        ApiPinning.pinner("not a url", ApiPinning.DEFAULT_PINS, null, today) shouldBe null
    }

    @Test
    fun `csv parsing and the sha256 prefix`() {
        val p = ApiPinning.pinner("https://x.example", ApiPinning.parsePins(" C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M= ,"), null, today)
        p!!.pins.single().hashAlgorithm shouldBe "sha256"
        p.pins.single().hash.base64() shouldBe "C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M="
        ApiPinning.parseDate("2027-12-31") shouldBe LocalDate.parse("2027-12-31")
        ApiPinning.parseDate("") shouldBe null
    }

    @Test
    fun `CR-77 the Let's Encrypt Gen Y roots are pinned, so a chain the phone ends at Root YE or YR still matches`() {
        // SHA-256 of the SubjectPublicKeyInfo of ISRG "Root YE" / "Root YR", computed from
        // https://letsencrypt.org/certs/gen-y/root-ye.der and root-yr.der and cross-checked against crt.sh
        // (SHA-256(SubjectPublicKeyInfo) b0292ae5… and 7e4e8838…). A cross-signed copy carries the same key.
        ApiPinning.DEFAULT_PINS.contains("sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=") shouldBe true // Root YE
        ApiPinning.DEFAULT_PINS.contains("sha256/fk6IOKit1ild5647BH06ujSIq5XbCgqlbYl6ANhhi88=") shouldBe true // Root YR
    }
}

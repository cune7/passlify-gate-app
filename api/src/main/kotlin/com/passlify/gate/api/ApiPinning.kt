package com.passlify.gate.api

import java.time.LocalDate
import okhttp3.CertificatePinner
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Certificate pinning for the release API host (SEC-G-05), built so a certificate rotation can never
 * lock a door phone out:
 *
 * - **Root-CA pins, not leaf or intermediate.** The API sits behind Caddy, whose ACME issuers are
 *   Let's Encrypt (ISRG Root X1 / X2, and the Gen Y roots YE / YR) with ZeroSSL (Sectigo USERTrust RSA / ECC) as the fallback.
 *   Leaf keys rotate every renewal and Let's Encrypt rotates its intermediates (R10/R11/E5/E6 → …)
 *   on its own schedule; the roots are valid to 2035–2040. Pinning the roots of both issuers stops a
 *   certificate mis-issued by any *other* CA in the device's store, survives every routine renewal and
 *   an issuer fail-over, and needs a change only if production moves to a third CA.
 * - **An expiry date.** After [expires] pinning switches itself off (plain system-CA validation,
 *   which release builds already restrict to system CAs). An app nobody updated for a year degrades
 *   to normal TLS instead of failing closed at a door. Each release moves the date forward.
 * - **Configurable** per build (`-PgateApiPins=…`, `-PgateApiPinsExpire=…`); empty pins = off.
 *   Debug builds pin nothing (their server is a laptop on the LAN).
 */
object ApiPinning {

    /** Root SPKI SHA-256 (base64) of the CAs Caddy can obtain production certificates from. */
    val DEFAULT_PINS: List<String> = listOf(
        "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=", // ISRG Root X1 (Let's Encrypt, RSA)
        "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=", // ISRG Root X2 (Let's Encrypt, ECDSA)
        "sha256/x4QzPSC810K5/cMjb05Qm4k3Bw5zBn4lTdO/nEW/Td4=", // USERTrust RSA (ZeroSSL / Sectigo)
        "sha256/ICGRfpgmOUXIWcQ/HXPLQTkFPEFPoDyjvH7ohhQpjzs=", // USERTrust ECC (ZeroSSL / Sectigo)
        // Let's Encrypt Gen Y (generated 2025-09-03; intermediates YE1/YE2/YR1/YR2 are listed as active).
        // Today those chains are cross-signed up to X1/X2, so the pins above match; once a phone's root store
        // trusts YE/YR itself, OkHttp's cleaned chain ends there and only these pins match (CR-77). Computed
        // from letsencrypt.org/certs/gen-y/root-{ye,yr}.der and checked against crt.sh.
        "sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=", // ISRG Root YE (Let's Encrypt, ECDSA)
        "sha256/fk6IOKit1ild5647BH06ujSIq5XbCgqlbYl6ANhhi88=", // ISRG Root YR (Let's Encrypt, RSA)
    )

    /**
     * The pinner for [baseUrl]'s host, or `null` (no pinning) when there are no pins, the URL is not
     * https, or [today] is past [expires]. Pins without the `sha256/` prefix get it added.
     */
    fun pinner(baseUrl: String, pins: List<String>, expires: LocalDate?, today: LocalDate = LocalDate.now()): CertificatePinner? {
        val url = baseUrl.toHttpUrlOrNull() ?: return null
        if (!url.isHttps) return null
        val clean = pins.map { it.trim() }.filter { it.isNotEmpty() }.map { if (it.startsWith("sha256/")) it else "sha256/$it" }
        if (clean.isEmpty()) return null
        if (expires != null && today.isAfter(expires)) return null
        return CertificatePinner.Builder().apply { clean.forEach { add(url.host, it) } }.build()
    }

    /** `"a,b"` → list; `""` → empty. For the BuildConfig string. */
    fun parsePins(csv: String): List<String> = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    fun parseDate(iso: String): LocalDate? = runCatching { LocalDate.parse(iso.trim()) }.getOrNull()
}

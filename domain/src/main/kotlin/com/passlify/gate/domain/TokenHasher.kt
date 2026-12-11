package com.passlify.gate.domain

import java.security.MessageDigest

/**
 * SEC-G-01: proves offline that the scanned QR is the ticket's **current, genuine** token — without
 * the signing key ever reaching the device.
 *
 * The manifest carries, per entry, `tokenHash = lowercase_hex( SHA-256( salt + ":" + qrToken ) )`,
 * where `salt` is the manifest's `salt` exactly as sent (unpadded base64url text, the same per-event
 * salt as the entry key) and `qrToken` the full QR string (`payload.signature`) as `/scan` receives
 * it. Pinned by the backend in `GATE_APP_INTEGRATION.md` ("As implemented").
 *
 * A forged token (real ticket id, invented signature) or an old one (the ticket was transferred or
 * re-issued, so a new token exists) hashes differently from the entry's and is refused.
 */
object TokenHasher {

    fun hash(saltWire: String, qrToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$saltWire:$qrToken".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Constant-time compare of two hex hashes; case-insensitive so an uppercase wire value still matches. */
    fun matches(expected: String, actual: String): Boolean =
        MessageDigest.isEqual(expected.lowercase().toByteArray(Charsets.US_ASCII), actual.lowercase().toByteArray(Charsets.US_ASCII))
}

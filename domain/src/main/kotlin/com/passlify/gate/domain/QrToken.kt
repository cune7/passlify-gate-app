package com.passlify.gate.domain

/**
 * A decoded Passlify ticket QR token.
 *
 * Wire format (backend `QrTokenService`):
 * ```
 * base64url({"tid":…,"ev":…,"sn":…}) "." base64url(HMAC-SHA256)
 * └──────────── readable by any client ────────────┘   └── server secret ──┘
 * ```
 *
 * The payload is plain base64url JSON, so a client can read it with no secret at all.
 * The signature it carries is **deliberately not verified here** — HMAC is symmetric, so
 * a device able to verify would also be able to forge. Authenticity comes from membership
 * in the downloaded manifest instead (`GATE_APP_SPEC.md` §5.3).
 */
data class QrToken(
    val ticketId: String,
    val eventId: String,
    val serialNumber: String,
    /** The full scanned string, kept verbatim so it can be posted to `/scan` unchanged. */
    val raw: String,
) {
    /**
     * Last few characters of the serial, for on-screen dispute resolution
     * ("…-0042"). Never show the whole serial — it's long and nobody reads it.
     */
    val serialSuffix: String
        // The same rule as the manifest's `sn` and the server's answers, so one ticket shows one suffix
        // whichever path decided it (CR-87).
        get() = serialSuffixOf(serialNumber).orEmpty()

    companion object {
        const val SERIAL_SUFFIX_LENGTH = 4
    }
}

/**
 * The part of a serial shown for disputes: its last `-` segment (`PASS-A1B2C3-0042` → `0042`), or the
 * last [QrToken.SERIAL_SUFFIX_LENGTH] characters when it has none. `null` for a blank serial.
 */
fun serialSuffixOf(serial: String): String? {
    val s = serial.trim().takeIf { it.isNotEmpty() } ?: return null
    return s.substringAfterLast('-').takeIf { it.isNotEmpty() && it.length < s.length } ?: s.takeLast(QrToken.SERIAL_SUFFIX_LENGTH)
}

package com.passlify.gate.domain

import java.util.Base64

/**
 * Builds QR tokens the way the backend's `QrTokenService.sign` does, so the decoder is
 * tested against the real wire shape rather than a guess at it.
 *
 * The signature half is junk on purpose: the client never verifies it, and a test that
 * produced a *valid* HMAC would be quietly asserting the opposite of the design.
 */
object TokenFixtures {

    const val EVENT_ID = "22222222-2222-2222-2222-222222222222"
    const val TICKET_ID = "11111111-1111-1111-1111-111111111111"
    const val SERIAL = "PASS-A1B2C3-0042"

    private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()

    fun token(
        ticketId: String = TICKET_ID,
        eventId: String = EVENT_ID,
        serial: String? = SERIAL,
        signature: String = "not-a-real-signature",
    ): String {
        val fields = buildList {
            add(jsonField("tid", ticketId))
            add(jsonField("ev", eventId))
            if (serial != null) add(jsonField("sn", serial))
        }
        return payload(fields.joinToString(prefix = "{", postfix = "}"), signature)
    }

    fun payload(json: String, signature: String = "sig"): String =
        encodeUrl(json) + "." + encodeUrl(signature)

    fun encodeUrl(value: String): String = encoder.encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun jsonField(key: String, value: String): String = "\"$key\":\"$value\""
}

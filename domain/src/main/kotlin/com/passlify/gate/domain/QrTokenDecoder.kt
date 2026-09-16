package com.passlify.gate.domain

import java.util.Base64
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Turns a scanned QR string into a [QrToken], or `null` if it isn't a Passlify token.
 *
 * Runs on every frame that decodes a barcode, including in ONLINE mode — rejecting a
 * supermarket barcode or last month's festival ticket locally saves a network round-trip
 * on the commonest operator error.
 *
 * **This never throws.** A scanner that crashes on a malformed QR code is a scanner that
 * stops the door; every failure path returns `null`.
 */
class QrTokenDecoder(
    private val json: Json = DEFAULT_JSON,
) {

    fun decode(scanned: String?): QrToken? {
        val raw = scanned?.trim().orEmpty()
        if (raw.isEmpty() || raw.length > MAX_TOKEN_LENGTH) return null

        // payload "." signature — both halves must be present and non-empty.
        val dot = raw.indexOf('.')
        if (dot <= 0 || dot == raw.length - 1) return null
        if (raw.indexOf('.', dot + 1) != -1) return null // exactly one separator

        val payloadJson = decodeBase64Url(raw.substring(0, dot)) ?: return null

        val payload = try {
            json.decodeFromString<Payload>(payloadJson)
        } catch (e: Exception) {
            return null
        }

        if (payload.ticketId.isBlank() || payload.eventId.isBlank()) return null

        return QrToken(
            ticketId = payload.ticketId,
            eventId = payload.eventId,
            serialNumber = payload.serialNumber.orEmpty(),
            raw = raw,
        )
    }

    private fun decodeBase64Url(value: String): String? = try {
        String(BASE64_URL.decode(value), Charsets.UTF_8)
    } catch (e: IllegalArgumentException) {
        null
    }

    /** Wire payload. Short keys keep the QR small — see backend `QrTokenService.Payload`. */
    @Serializable
    private data class Payload(
        @SerialName("tid") val ticketId: String,
        @SerialName("ev") val eventId: String,
        @SerialName("sn") val serialNumber: String? = null,
    )

    companion object {
        /** A sane ceiling — a real token is a few hundred bytes. Guards against a pathological QR. */
        private const val MAX_TOKEN_LENGTH = 4096

        private val BASE64_URL: Base64.Decoder = Base64.getUrlDecoder()

        private val DEFAULT_JSON = Json {
            ignoreUnknownKeys = true
            isLenient = false
        }
    }
}

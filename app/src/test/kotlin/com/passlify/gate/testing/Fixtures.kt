package com.passlify.gate.testing

import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.session.Connectivity
import java.time.Instant
import java.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow

const val EVENT_ID = "22222222-2222-2222-2222-222222222222"
const val OTHER_EVENT_ID = "33333333-3333-3333-3333-333333333333"
const val TICKET_ID = "11111111-1111-1111-1111-111111111111"

/** A 32-byte salt as the manifest sends it: unpadded base64url. */
val SALT: String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32) { it.toByte() })
val OTHER_SALT: String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32) { (it + 100).toByte() })

val EVENT = GateEvent(id = EVENT_ID, name = "Koncert")

fun grant(
    event: GateEvent = EVENT,
    expiresAt: Instant? = null,
    label: String? = "Ulaz A",
    credential: GateCredential = GateCredential.DeviceToken("pgd_test"),
) = GateGrant(event = event, gateLabel = label, expiresAt = expiresAt, credential = credential)

class FakeConnectivity(online: Boolean = true) : Connectivity {
    override val online = MutableStateFlow(online)
}

/** QR tokens shaped like the backend's `QrTokenService.sign` output; the signature is junk on purpose. */
object Tokens {
    private val enc = Base64.getUrlEncoder().withoutPadding()

    fun token(ticketId: String = TICKET_ID, eventId: String = EVENT_ID, serial: String = "PASS-A1B2C3-0042", sig: String = "sig"): String {
        val json = """{"tid":"$ticketId","ev":"$eventId","sn":"$serial"}"""
        return enc.encodeToString(json.toByteArray()) + "." + enc.encodeToString(sig.toByteArray())
    }
}

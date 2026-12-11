package com.passlify.gate.demo

import com.passlify.gate.domain.GateCode
import com.passlify.gate.domain.GateCredential
import com.passlify.gate.domain.GateEvent
import com.passlify.gate.domain.GateGrant
import com.passlify.gate.domain.RedeemError
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.RedeemException
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/**
 * ⚠️ **DEMO ONLY — the live build redeems against `POST /gate/redeem`.**
 *
 * Recognises one gate code for the showcase night, and a family of codes that answer with each of
 * the contract's errors, so every error state can be walked (and screenshotted) with no backend:
 *
 * | code                    | answer               |
 * |-------------------------|----------------------|
 * | `NE0N-2026-GATE-0001`   | redeems (Glavni ulaz A) |
 * | `NE0N-2026-GATE-0409`   | `CODE_ALREADY_USED`  |
 * | `NE0N-2026-GATE-0410`   | `CODE_REVOKED`       |
 * | `NE0N-2026-GATE-0411`   | `GATE_CLOSED`        |
 * | `NE0N-2026-GATE-0412`   | `GATE_NOT_OPEN_YET` (opens in 2h) |
 * | `NE0N-2026-GATE-0413`   | `EVENT_NOT_ACTIVE`   |
 * | `NE0N-2026-GATE-0429`   | rate limited         |
 * | `NE0N-2026-GATE-0000`   | no connection        |
 * | anything else           | `CODE_INVALID`       |
 */
@Singleton
class DemoGateAccess @Inject constructor(
    private val world: DemoWorld,
) : GateAccess {

    override suspend fun redeem(code: GateCode): Result<GateGrant> {
        delay(450) // makes the loading state real — the only way to catch a double-fire
        if (!code.value.startsWith(PREFIX)) return fail(RedeemError.CodeInvalid)
        return when (code.value.removePrefix(PREFIX)) {
            "0001" -> Result.success(grant())
            "0409" -> fail(RedeemError.CodeAlreadyUsed)
            "0410" -> fail(RedeemError.CodeRevoked)
            "0411" -> fail(RedeemError.GateClosed)
            "0412" -> fail(RedeemError.GateNotOpenYet(Instant.now().plus(Duration.ofHours(2))))
            "0413" -> fail(RedeemError.EventNotActive)
            "0429" -> fail(RedeemError.RateLimited)
            "0000" -> fail(RedeemError.Offline)
            else -> fail(RedeemError.CodeInvalid)
        }
    }

    override suspend fun close(credential: GateCredential?) = Unit

    private fun fail(e: RedeemError): Result<GateGrant> = Result.failure(RedeemException(e))

    fun grant(): GateGrant = GateGrant(
        event = event(),
        gateLabel = DemoDataset.HOME_GATE,
        expiresAt = null,
        credential = GateCredential.Demo,
        codeId = "demo-code-0001",
    )

    fun event(): GateEvent {
        val d = world.data
        return GateEvent(
            id = DemoDataset.EVENT_ID,
            publicId = SHOWCASE_PUBLIC_ID,
            name = DemoDataset.EVENT_NAME,
            startsAt = d.startsAt,
            endsAt = d.endsAt,
            venueName = DemoDataset.VENUE,
            city = DemoDataset.CITY,
            ticketsIssued = d.entries.size,
            status = "PUBLISHED",
            capacity = 1_500,
            gates = DemoDataset.GATES,
        )
    }

    companion object {
        private const val PREFIX = "NE0N2026GATE"
        const val DEMO_CODE = "NE0N-2026-GATE-0001"

        /** "Neon noć — Mira Vale live" — the showcase event's `publicId` in the local database. */
        const val SHOWCASE_PUBLIC_ID = "01M8Y4XFQ9B1QT9HCZ0YJJF9MY"
    }
}

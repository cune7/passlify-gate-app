package com.passlify.gate.domain

import java.time.Clock
import java.time.Instant
import java.util.UUID

/**
 * One scan, start to finish: admission control → local resolution → durable record → verdict.
 *
 * This lives in `:domain` rather than in the ViewModel on purpose. It encodes two rules that
 * decide whether a person gets through a door, and a rule that can't be tested is a rule
 * that will eventually be broken by a well-meaning refactor:
 *
 * 1. **Record before you return an admit** (constitution, Principle III). An admission that
 *    exists only in a UI animation is an admission that never happened. If the record fails,
 *    the scan fails — it does **not** quietly show green.
 * 2. **Always release the gate.** Any path that doesn't is a door that stops working, with no
 *    error and no obvious cause.
 *
 * Not thread-safe — [ScanGate] isn't either, deliberately. Drive one pipeline from one scan
 * loop; two verdicts racing is worse than a slow queue.
 */
class ScanPipeline(
    private val gate: ScanGate,
    private val resolver: LocalVerdictResolver,
    private val recorder: ScanRecorder,
    private val clock: Clock = Clock.systemUTC(),
    /** Mints the `clientScanId` for an offline admission. Injected so tests can pin it. */
    private val newScanId: () -> String = { UUID.randomUUID().toString() },
) {

    fun submit(
        scanned: String?,
        eventId: String,
        gateLabel: String? = null,
        eventValidFrom: Instant? = null,
        eventValidUntil: Instant? = null,
        /**
         * The device believes it can reach the server. Then only the token-only checks
         * (not a ticket, wrong event) are answered here and everything else comes back as
         * [ScanOutcome.NeedsServer] — **online wins**. Nothing is recorded on that path; if the
         * server turns out to be unreachable the caller falls back with [decideOffline].
         */
        online: Boolean = false,
    ): ScanOutcome {
        val admission = gate.offer(scanned)
        if (admission !is ScanGate.Admission.Accepted) return ScanOutcome.Ignored(admission)

        return try {
            if (online) {
                when (val decision = resolver.preCheck(scanned, eventId)) {
                    is LocalDecision.Decided -> ScanOutcome.Decided(decision.verdict)
                    is LocalDecision.NeedsServer -> ScanOutcome.NeedsServer(decision.token)
                }
            } else {
                resolve(scanned, eventId, gateLabel, eventValidFrom, eventValidUntil)
            }
        } catch (e: Exception) {
            // Never surface a half-finished scan as a verdict — in either direction.
            ScanOutcome.Failed(e)
        } finally {
            gate.release()
        }
    }

    /**
     * The server could not be reached for a scan [submit] handed to it: decide it from the
     * manifest after all. The same record-before-green rule applies — an offline admit is
     * recorded before it is returned, and a failed record is [ScanOutcome.Failed], never green.
     *
     * Takes no [ScanGate] slot: the scan was already admitted by the [submit] that produced
     * the token. A token the manifest doesn't know still comes back as
     * [ScanOutcome.NeedsServer] — "can't verify" — rather than as an invented answer.
     */
    fun decideOffline(
        token: QrToken,
        eventId: String,
        gateLabel: String? = null,
        eventValidFrom: Instant? = null,
        eventValidUntil: Instant? = null,
    ): ScanOutcome = try {
        resolve(token.raw, eventId, gateLabel, eventValidFrom, eventValidUntil)
    } catch (e: Exception) {
        ScanOutcome.Failed(e)
    }

    /**
     * The verdict for a [ScanOutcome.NeedsServer] scan is on screen now (server answer, offline
     * fallback, can't verify or failed). Its badge's dedup window and the cooldown restart here — the
     * gate slot was released before the server was asked (CR-66).
     */
    fun settled(token: QrToken) = gate.settle(token.raw)

    /** A held verdict was dismissed; [scanned] may still be in frame (RV2-F15). */
    fun resumed(scanned: String) = gate.touch(scanned)

    private fun resolve(
        scanned: String?,
        eventId: String,
        gateLabel: String?,
        eventValidFrom: Instant?,
        eventValidUntil: Instant?,
    ): ScanOutcome {
        val now = clock.instant()

        return when (val decision = resolver.resolve(scanned, eventId, now, eventValidFrom, eventValidUntil)) {
            is LocalDecision.NeedsServer -> ScanOutcome.NeedsServer(decision.token)

            is LocalDecision.Decided -> {
                val verdict = decision.verdict

                // The ordering that matters. If this throws, the exception propagates to
                // submit() and becomes Failed — the operator is NOT shown green for an
                // admission nothing recorded.
                if (verdict is Verdict.AllowedProvisional) {
                    val ticketId = verdict.ticket.ticketId
                        ?: error("AllowedProvisional without a ticket id — cannot be recorded")
                    val scanId = newScanId()
                    recorder.recordAdmission(
                        Admission(scanId = scanId, ticketId = ticketId, qrToken = scanned.orEmpty().trim(), gate = gateLabel, at = now),
                    )
                    return ScanOutcome.Decided(verdict, scanId)
                }

                ScanOutcome.Decided(verdict)
            }
        }
    }
}

/** What a single [ScanPipeline.submit] produced. */
sealed interface ScanOutcome {

    /**
     * A verdict to show the operator. [scanId] is set when the verdict was durably queued (an
     * offline admit): the scan log must reuse it, so the log row and the queue row are one.
     */
    data class Decided(val verdict: Verdict, val scanId: String? = null) : ScanOutcome

    /**
     * Well-formed and for this event, but nothing local can confirm it. The caller goes to
     * the server; if that is also unreachable, it says so rather than inventing an answer.
     */
    data class NeedsServer(val token: QrToken) : ScanOutcome

    /**
     * Not treated as a scan at all — a repeat of a badge still in frame, a scan during the
     * verdict cooldown, or empty manual input. Show nothing and make no sound: beeping at a
     * badge that simply hasn't moved trains operators to ignore beeps.
     */
    data class Ignored(val admission: ScanGate.Admission) : ScanOutcome

    /**
     * Something broke mid-scan — most importantly, the durable record. **Never render this as
     * a refusal or an admission.** It means "try again", and the operator must be told that.
     */
    data class Failed(val cause: Throwable) : ScanOutcome
}
